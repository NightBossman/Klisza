use crate::{
    Result, invalid,
    state::{State, fingerprint},
};
use ciemnia_core::protocol::*;
use ring::digest;
use rustls::{
    ClientConfig, ClientConnection, DigitallySignedStruct, SignatureScheme, StreamOwned,
    client::danger::{HandshakeSignatureValid, ServerCertVerified, ServerCertVerifier},
    pki_types::{CertificateDer, ServerName, UnixTime},
};
use serde::{Serialize, de::DeserializeOwned};
use std::{
    io::{Read, Write},
    net::{Shutdown, SocketAddrV4, TcpStream},
    sync::Arc,
    time::Duration,
};

#[derive(Debug)]
struct Pin([u8; 32]);

impl ServerCertVerifier for Pin {
    fn verify_server_cert(
        &self,
        cert: &CertificateDer<'_>,
        _: &[CertificateDer<'_>],
        _: &ServerName<'_>,
        _: &[u8],
        _: UnixTime,
    ) -> std::result::Result<ServerCertVerified, rustls::Error> {
        if digest::digest(&digest::SHA256, cert.as_ref()).as_ref() != self.0 {
            return Err(rustls::Error::General(
                "E-S1: certificate fingerprint mismatch".into(),
            ));
        }
        Ok(ServerCertVerified::assertion())
    }
    fn verify_tls12_signature(
        &self,
        _: &[u8],
        _: &CertificateDer<'_>,
        _: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        Err(rustls::Error::General("TLS 1.2 disabled".into()))
    }
    fn verify_tls13_signature(
        &self,
        message: &[u8],
        cert: &CertificateDer<'_>,
        signature: &DigitallySignedStruct,
    ) -> std::result::Result<HandshakeSignatureValid, rustls::Error> {
        rustls::crypto::verify_tls13_signature(
            message,
            cert,
            signature,
            &rustls::crypto::ring::default_provider().signature_verification_algorithms,
        )
    }
    fn supported_verify_schemes(&self) -> Vec<SignatureScheme> {
        rustls::crypto::ring::default_provider()
            .signature_verification_algorithms
            .supported_schemes()
    }
}

pub struct Client {
    stream: StreamOwned<ClientConnection, TcpStream>,
    device_id: String,
    device_token: String,
    pub hello: HelloResponse,
}

impl Client {
    pub fn connect(
        address: SocketAddrV4,
        pin: &str,
        device_id: &str,
        device_token: &str,
    ) -> Result<Self> {
        if !(address.ip().is_private()
            || address.ip().is_loopback()
            || address.ip().is_link_local())
        {
            return Err(invalid("non-private address"));
        }
        let mut config =
            ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
                .with_protocol_versions(&[&rustls::version::TLS13])?
                .dangerous()
                .with_custom_certificate_verifier(Arc::new(Pin(fingerprint(pin)?)))
                .with_no_client_auth();
        config.alpn_protocols = vec![b"http/1.1".to_vec()];
        let socket = TcpStream::connect_timeout(&address.into(), Duration::from_secs(3))?;
        ciemnia_core::server::configure_client_tcp(&socket)?;
        socket.set_read_timeout(Some(Duration::from_secs(30)))?;
        socket.set_write_timeout(Some(Duration::from_secs(30)))?;
        let connection = ClientConnection::new(
            Arc::new(config),
            ServerName::try_from("mock-phone.invalid")?,
        )?;
        let mut client = Self {
            stream: StreamOwned::new(connection, socket),
            device_id: device_id.into(),
            device_token: device_token.into(),
            hello: HelloResponse {
                protocol_version: 0,
                ciemnia_id: String::new(),
                name: String::new(),
                app_version: String::new(),
                pairing_open: false,
            },
        };
        client.hello = client.json("GET", "/v1/hello", &(), 200)?;
        if client.hello.protocol_version != PROTOCOL_VERSION {
            return Err(invalid("E-S3: incompatible protocol"));
        }
        let expected: String = fingerprint(pin)?[..8]
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect();
        if client.hello.ciemnia_id != expected {
            return Err(invalid("E-S1: hello identity mismatch"));
        }
        Ok(client)
    }

    pub fn paired(state: &State) -> Result<Self> {
        Self::connect(
            state.address,
            &state.fingerprint,
            &state.device_id,
            &state.device_token,
        )
    }

    fn headers(&mut self, method: &str, path: &str, content_type: &str, length: u64) -> Result<()> {
        if [
            method,
            path,
            content_type,
            &self.device_id,
            &self.device_token,
        ]
        .iter()
        .any(|v| v.contains(['\r', '\n']))
        {
            return Err(invalid("invalid HTTP header value"));
        }
        let auth = if path != "/v1/hello" && path != "/v1/pairing" || method == "DELETE" {
            format!(
                "Authorization: Bearer {}\r\nKlisza-Device: {}\r\n",
                self.device_token, self.device_id
            )
        } else {
            String::new()
        };
        let headers = format!(
            "{method} {path} HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: {PROTOCOL_VERSION}\r\n{auth}Content-Type: {content_type}\r\nContent-Length: {length}\r\n\r\n"
        );
        self.stream.write_all(headers.as_bytes())?;
        Ok(())
    }

    pub fn raw(
        &mut self,
        method: &str,
        path: &str,
        content_type: &str,
        bytes: &[u8],
    ) -> Result<(u16, Vec<u8>)> {
        self.headers(method, path, content_type, bytes.len() as u64)?;
        self.stream.write_all(bytes)?;
        self.stream.flush()?;
        read_response(&mut self.stream)
    }

    pub fn json<T: DeserializeOwned>(
        &mut self,
        method: &str,
        path: &str,
        body: &impl Serialize,
        expected: u16,
    ) -> Result<T> {
        let mut bytes = if method == "GET" {
            Vec::new()
        } else {
            serde_json::to_vec(body)?
        };
        if bytes == b"null" {
            bytes.clear();
        }
        if bytes.len() > MAX_JSON_BYTES {
            return Err(invalid("JSON exceeds 1 MiB"));
        }
        let (status, bytes) = self.raw(method, path, JSON_CONTENT_TYPE, &bytes)?;
        check_status(status, expected, &bytes)?;
        serde_json::from_slice(if bytes.is_empty() { b"null" } else { &bytes })
            .map_err(|_| invalid("invalid JSON response"))
    }

    pub fn interrupt(&mut self, path: &str, bytes: &[u8], declared_length: u64) -> Result<()> {
        if bytes.len() as u64 >= declared_length {
            return Err(invalid("interruption needs an incomplete body"));
        }
        self.headers("PUT", path, FILE_CONTENT_TYPE, declared_length)?;
        self.stream.write_all(bytes)?;
        self.stream.flush()?;
        self.stream.sock.shutdown(Shutdown::Both)?;
        Ok(())
    }
    #[cfg(test)]
    pub fn suspend_content(
        &mut self,
        path: &str,
        bytes: &[u8],
        declared_length: u64,
    ) -> Result<()> {
        self.headers("PUT", path, FILE_CONTENT_TYPE, declared_length)?;
        self.stream.write_all(bytes)?;
        self.stream.flush()?;
        Ok(())
    }
}

pub fn check_status(actual: u16, expected: u16, bytes: &[u8]) -> Result<()> {
    if actual == expected {
        return Ok(());
    }
    let code = serde_json::from_slice::<serde_json::Value>(bytes)
        .ok()
        .and_then(|v| serde_json::from_value::<ErrorCode>(v["error"]["code"].clone()).ok())
        .map(|code| code.as_str().to_owned())
        .unwrap_or_else(|| "invalid error response".into());
    Err(invalid(&format!("HTTP {actual}: {code}")))
}

pub fn read_response(stream: &mut impl Read) -> Result<(u16, Vec<u8>)> {
    let headers = read_until(stream, b"\r\n\r\n", 16384)?;
    let mut slots = [httparse::EMPTY_HEADER; 64];
    let mut response = httparse::Response::new(&mut slots);
    if !response.parse(&headers)?.is_complete() || response.version != Some(1) {
        return Err(invalid("invalid HTTP/1.1 response"));
    }
    let get = |name: &str| -> Result<Option<&[u8]>> {
        let mut values = response
            .headers
            .iter()
            .filter(|h| h.name.eq_ignore_ascii_case(name));
        let first = values.next().map(|h| h.value);
        if values.next().is_some() {
            return Err(invalid("duplicate response header"));
        }
        Ok(first)
    };
    if get(PROTOCOL_HEADER)? != Some(b"1") {
        return Err(invalid("E-S3: invalid response protocol"));
    }
    let length = get("content-length")?;
    let encoding = get("transfer-encoding")?;
    if length.is_some() && encoding.is_some() {
        return Err(invalid("ambiguous response framing"));
    }
    let status = response
        .code
        .ok_or_else(|| invalid("missing response status"))?;
    let body = if let Some(length) = length {
        let length: usize = std::str::from_utf8(length)?.parse()?;
        if length > MAX_JSON_BYTES {
            return Err(invalid("response exceeds 1 MiB"));
        }
        let mut bytes = vec![0; length];
        stream.read_exact(&mut bytes)?;
        bytes
    } else if encoding.is_some_and(|v| v.eq_ignore_ascii_case(b"chunked")) {
        let mut body = Vec::new();
        loop {
            let line = read_until(stream, b"\r\n", 1024)?;
            let line = std::str::from_utf8(&line[..line.len() - 2])?;
            let size = usize::from_str_radix(line.split(';').next().unwrap_or(""), 16)?;
            if size == 0 {
                let mut trailer_bytes = 0;
                loop {
                    let trailer = read_until(stream, b"\r\n", 16384)?;
                    trailer_bytes += trailer.len();
                    if trailer_bytes > 16384 {
                        return Err(invalid("trailers exceed limit"));
                    }
                    if trailer == b"\r\n" {
                        break;
                    }
                }
                break;
            }
            if size > MAX_JSON_BYTES - body.len() {
                return Err(invalid("response exceeds 1 MiB"));
            }
            let start = body.len();
            body.resize(start + size, 0);
            stream.read_exact(&mut body[start..])?;
            let mut end = [0; 2];
            stream.read_exact(&mut end)?;
            if end != *b"\r\n" {
                return Err(invalid("invalid chunk terminator"));
            }
        }
        body
    } else if status == 204 && encoding.is_none() {
        Vec::new()
    } else {
        return Err(invalid("unsupported response framing"));
    };
    Ok((status, body))
}

fn read_until(stream: &mut impl Read, ending: &[u8], limit: usize) -> Result<Vec<u8>> {
    let mut bytes = Vec::new();
    while !bytes.ends_with(ending) {
        if bytes.len() >= limit {
            return Err(invalid("HTTP header exceeds limit"));
        }
        let mut byte = [0];
        stream.read_exact(&mut byte)?;
        bytes.push(byte[0]);
    }
    Ok(bytes)
}
