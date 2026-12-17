use crate::support::MemorySecrets;
use ciemnia_core::{protocol::*, server::*};
use rustls::{
    ClientConfig, ClientConnection, RootCertStore, StreamOwned,
    pki_types::{CertificateDer, ServerName},
};
use serde_json::{Value, json};
use std::{
    collections::HashMap,
    io::{Read, Write},
    net::{Ipv4Addr, SocketAddr, TcpStream},
    sync::{Arc, Mutex, mpsc},
    time::Duration,
};

pub const DEVICE: &str = "93f04688-509c-4d9b-bf0a-6ebc8281ba17";
pub const FILE: &str = "06d10361-d2fc-484f-897b-bc1839da51fa";
pub const FILE2: &str = "99d10361-d2fc-484f-897b-bc1839da51fa";
pub const FILE3: &str = "88d10361-d2fc-484f-897b-bc1839da51fa";
pub const HASH: &str = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";

#[derive(Default)]
pub struct Probe {
    pub calls: Vec<String>,
    pub offsets: HashMap<String, u64>,
    pub write_sizes: Vec<usize>,
    pub threads: Vec<std::thread::ThreadId>,
    pub failure: Option<ErrorCode>,
    pub notices: Option<mpsc::Sender<String>>,
    pub session_notices: Option<mpsc::Sender<String>>,
}

#[derive(Clone, Default)]
pub struct TestStorage(pub Arc<Mutex<Probe>>);

impl TestStorage {
    fn call(&self, name: &str) -> StorageResult<()> {
        let mut probe = self.0.lock().unwrap();
        probe.calls.push(name.into());
        if let Some(sender) = &probe.notices {
            let _ = sender.send(name.into());
        }
        probe.threads.push(std::thread::current().id());
        if let Some(code) = probe.failure {
            Err(code.into())
        } else {
            Ok(())
        }
    }
}

impl Storage for TestStorage {
    fn end_chunk(&mut self, file_id: &str) -> StorageResult<()> {
        if let Some(sender) = &self.0.lock().unwrap().session_notices {
            let _ = sender.send(format!("barrier:{file_id}"));
        }
        Ok(())
    }
    fn close_session(&mut self, file_id: &str) -> StorageResult<()> {
        if let Some(sender) = &self.0.lock().unwrap().session_notices {
            let _ = sender.send(format!("close:{file_id}"));
        }
        Ok(())
    }
    fn close_sessions(&mut self) -> StorageResult<()> {
        if let Some(sender) = &self.0.lock().unwrap().session_notices {
            let _ = sender.send("close-all".into());
        }
        Ok(())
    }
    fn status(&mut self) -> StorageResult<StorageStatus> {
        self.call("status")?;
        Ok(StorageStatus {
            save_root_display: "Test storage".into(),
            free_bytes: 10_000_000_000,
            subfolder_layout: SubfolderLayout::ByAlbum,
        })
    }
    fn open_batch(&mut self, _: OpenBatchRequest) -> StorageResult<()> {
        self.call("open")
    }
    fn finish_batch(&mut self, _: &str) -> StorageResult<FinishBatchResponse> {
        self.call("finish")?;
        Ok(FinishBatchResponse {
            received: 0,
            deduplicated: 0,
            failed: vec![],
        })
    }
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        self.call("declare")?;
        let offset = *self
            .0
            .lock()
            .unwrap()
            .offsets
            .entry(request.file_id)
            .or_default();
        Ok(DeclareFileResponse::Upload { offset })
    }
    fn begin_chunk(&mut self, file_id: &str, offset: u64) -> StorageResult<()> {
        self.call("begin")?;
        let actual = *self
            .0
            .lock()
            .unwrap()
            .offsets
            .entry(file_id.into())
            .or_default();
        if actual != offset {
            Err(StorageError::Offset(actual))
        } else {
            Ok(())
        }
    }
    fn write_chunk(&mut self, file_id: &str, bytes: &[u8]) -> StorageResult<u64> {
        self.call("write")?;
        let mut probe = self.0.lock().unwrap();
        probe.write_sizes.push(bytes.len());
        let offset = probe.offsets.get_mut(file_id).unwrap();
        *offset += bytes.len() as u64;
        Ok(*offset)
    }
    fn commit_file(&mut self, file_id: &str) -> StorageResult<CommitFileResponse> {
        self.call("commit")?;
        Ok(CommitFileResponse {
            receipt: Receipt {
                file_id: file_id.into(),
                sha256: HASH.into(),
                relative_path: "Test/test.jpg".into(),
                received_at: "2026-10-09T12:00:00.000Z".into(),
                via: ReceiptVia::Upload,
            },
        })
    }
    fn cancel_file(&mut self, _: &str) -> StorageResult<()> {
        self.call("cancel")
    }
    fn query_receipts(&mut self, _: QueryReceiptsRequest) -> StorageResult<QueryReceiptsResponse> {
        self.call("query")?;
        Ok(QueryReceiptsResponse { items: vec![] })
    }
    fn rename_album(
        &mut self,
        _: &str,
        _: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        self.call("rename")?;
        Ok(RenameAlbumResponse::NotMapped)
    }
}

pub struct Fixture {
    pub server: ServerHandle,
    pub events: mpsc::Receiver<ServerEvent>,
    pub storage: TestStorage,
    pub secrets: MemorySecrets,
}

impl Fixture {
    pub fn new() -> Self {
        let config = ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            ..Default::default()
        };
        Self::with_discovery(
            config,
            MemorySecrets::default(),
            Box::new(ciemnia_core::discovery::NoDiscovery),
        )
    }
    pub fn with_discovery(
        config: ServerConfig,
        secrets: MemorySecrets,
        discovery: Box<dyn ciemnia_core::discovery::Discovery>,
    ) -> Self {
        let (sender, events) = mpsc::channel();
        let storage = TestStorage::default();
        let server = ServerHandle::spawn_with_discovery(
            config,
            Box::new(secrets.clone()),
            Box::new(storage.clone()),
            Arc::new(ChannelEvents::new(sender, || {})),
            discovery,
        )
        .unwrap();
        Self {
            server,
            events,
            storage,
            secrets,
        }
    }
    pub fn pair(&self) -> (SocketAddr, String) {
        let session = self.server.begin_pairing(false).unwrap();
        let mut client = self.client(session.address);
        let (status, reply) = client.request(
            "POST",
            "/v1/pairing",
            "",
            Some(json!({ "pairingToken": session.code.token,
            "deviceId": DEVICE, "deviceName": "Test phone", "kliszaVersion": "0.1.0" })),
        );
        assert_eq!(status, 200);
        (
            session.address,
            reply["deviceToken"].as_str().unwrap().into(),
        )
    }
    pub fn client(&self, address: SocketAddr) -> Client {
        Client::new(
            address,
            &self.server.certificate_der,
            &[&rustls::version::TLS13],
        )
    }
}

pub struct Client(pub StreamOwned<ClientConnection, TcpStream>);

impl Client {
    pub fn new(
        address: SocketAddr,
        certificate: &[u8],
        versions: &[&'static rustls::SupportedProtocolVersion],
    ) -> Self {
        let mut roots = RootCertStore::empty();
        roots
            .add(CertificateDer::from(certificate.to_vec()))
            .unwrap();
        let config =
            ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
                .with_protocol_versions(versions)
                .unwrap()
                .with_root_certificates(roots)
                .with_no_client_auth();
        let connection = ClientConnection::new(
            Arc::new(config),
            ServerName::try_from("ciemnia.local").unwrap(),
        )
        .unwrap();
        let stream = TcpStream::connect_timeout(&address, Duration::from_secs(3)).unwrap();
        stream
            .set_read_timeout(Some(Duration::from_secs(3)))
            .unwrap();
        stream
            .set_write_timeout(Some(Duration::from_secs(3)))
            .unwrap();
        Self(StreamOwned::new(connection, stream))
    }
    pub fn auth(token: &str) -> String {
        format!("Authorization: Bearer {token}\r\nKlisza-Device: {DEVICE}\r\n")
    }
    pub fn send(&mut self, bytes: &[u8]) {
        self.0.write_all(bytes).unwrap();
        self.0.flush().unwrap();
    }
    pub fn request(
        &mut self,
        method: &str,
        path: &str,
        token: &str,
        body: Option<Value>,
    ) -> (u16, Value) {
        let auth = if token.is_empty() {
            String::new()
        } else {
            Self::auth(token)
        };
        let body = body.map(|body| body.to_string()).unwrap_or_default();
        self.send(format!("{method} {path} HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{auth}Content-Type: application/json\r\nContent-Length: {}\r\n\r\n{body}", body.len()).as_bytes());
        self.response()
    }
    pub fn response(&mut self) -> (u16, Value) {
        let mut headers = Vec::new();
        while !headers.ends_with(b"\r\n\r\n") {
            let mut byte = [0];
            self.0.read_exact(&mut byte).unwrap();
            headers.push(byte[0]);
            assert!(headers.len() < 8192);
        }
        let headers = String::from_utf8(headers).unwrap();
        let status: u16 = headers.split_whitespace().nth(1).unwrap().parse().unwrap();
        assert!(
            headers
                .to_ascii_lowercase()
                .contains("ciemnia-protocol: 1\r\n"),
            "{headers}"
        );
        let length: usize = headers
            .lines()
            .find_map(|line| {
                line.to_ascii_lowercase()
                    .strip_prefix("content-length: ")
                    .map(str::to_owned)
            })
            .map(|length| length.parse().unwrap())
            .unwrap_or(0);
        let mut body = vec![0; length];
        self.0.read_exact(&mut body).unwrap();
        (
            status,
            if length == 0 {
                Value::Null
            } else {
                serde_json::from_slice(&body).unwrap()
            },
        )
    }
}

pub fn declaration() -> Value {
    json!({"fileId": FILE, "batchId": DEVICE, "sha256": HASH, "size": 100,
        "fileName": "test.jpg", "mimeType": "image/jpeg", "mtimeMs": 0, "takenLocalDate": "2026-10-09",
        "album": {"albumId": DEVICE, "name": "Test"}})
}
