use std::{io, sync::Arc};

use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use rcgen::{CertificateParams, DistinguishedName, DnType, KeyPair, PKCS_ECDSA_P256_SHA256};
use ring::{
    digest,
    rand::{SecureRandom, SystemRandom},
};
use rustls::{
    ServerConfig,
    pki_types::{CertificateDer, PrivateKeyDer, PrivatePkcs8KeyDer},
};
use time::{Date, OffsetDateTime};

use super::PairedDevice;

pub struct IdentityData {
    pub certificate_der: Vec<u8>,
    pub private_key: PrivatePkcs8KeyDer<'static>,
}

pub trait SecretStore: Send {
    fn load_identity(&mut self) -> io::Result<Option<IdentityData>>;
    fn save_identity(&mut self, identity: &IdentityData) -> io::Result<()>;
    fn load_device(&mut self) -> io::Result<Option<PairedDevice>>;
    fn save_device(&mut self, device: Option<&PairedDevice>) -> io::Result<()>;
}

pub struct ServerIdentity {
    pub tls: Arc<ServerConfig>,
    pub certificate_der: Vec<u8>,
    pub fingerprint: [u8; 32],
    pub ciemnia_id: String,
}

impl ServerIdentity {
    pub fn load_or_create(store: &mut dyn SecretStore) -> io::Result<Self> {
        let (data, created) = match store.load_identity()? {
            Some(data) => (data, false),
            None => (generate_identity(OffsetDateTime::now_utc())?, true),
        };
        let config =
            ServerConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
                .with_protocol_versions(&[&rustls::version::TLS13])
                .map_err(io::Error::other)?
                .with_no_client_auth()
                .with_single_cert(
                    vec![CertificateDer::from(data.certificate_der.clone())],
                    PrivateKeyDer::Pkcs8(data.private_key.clone_key()),
                )
                .map_err(io::Error::other)?;
        if created {
            store.save_identity(&data)?;
        }
        let fingerprint = sha256(&data.certificate_der);
        let ciemnia_id = fingerprint[..8]
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect();
        let mut config = config;
        config.alpn_protocols = vec![b"http/1.1".to_vec()];
        Ok(Self {
            tls: Arc::new(config),
            certificate_der: data.certificate_der,
            fingerprint,
            ciemnia_id,
        })
    }

    pub fn qr_fingerprint(&self) -> String {
        URL_SAFE_NO_PAD.encode(self.fingerprint)
    }
}

fn generate_identity(now: OffsetDateTime) -> io::Result<IdentityData> {
    let key = KeyPair::generate_for(&PKCS_ECDSA_P256_SHA256).map_err(io::Error::other)?;
    let mut params =
        CertificateParams::new(vec!["ciemnia.local".into()]).map_err(io::Error::other)?;
    params.distinguished_name = DistinguishedName::new();
    params
        .distinguished_name
        .push(DnType::CommonName, "Ciemnia");
    params.not_before = now;
    let expiry = Date::from_calendar_date(now.year() + 20, now.month(), now.day())
        .or_else(|_| Date::from_calendar_date(now.year() + 20, now.month(), 28))
        .map_err(io::Error::other)?;
    params.not_after = now.replace_date(expiry);
    let certificate = params.self_signed(&key).map_err(io::Error::other)?;
    Ok(IdentityData {
        certificate_der: certificate.der().to_vec(),
        private_key: key.serialize_der().into(),
    })
}

pub(crate) fn sha256(bytes: &[u8]) -> [u8; 32] {
    digest::digest(&digest::SHA256, bytes)
        .as_ref()
        .try_into()
        .expect("SHA-256 has 32 bytes")
}

pub(crate) fn random_token<const N: usize>() -> io::Result<String> {
    let mut bytes = [0; N];
    SystemRandom::new()
        .fill(&mut bytes)
        .map_err(|_| io::Error::other("secure random unavailable"))?;
    Ok(URL_SAFE_NO_PAD.encode(bytes))
}

pub(crate) fn timestamp() -> String {
    let now = OffsetDateTime::now_utc();
    format!(
        "{:04}-{:02}-{:02}T{:02}:{:02}:{:02}.{:03}Z",
        now.year(),
        u8::from(now.month()),
        now.day(),
        now.hour(),
        now.minute(),
        now.second(),
        now.millisecond()
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generated_certificate_uses_p256_and_twenty_calendar_years() {
        let start = Date::from_calendar_date(2080, time::Month::February, 29)
            .unwrap()
            .with_hms(12, 34, 56)
            .unwrap()
            .assume_utc();
        let identity = generate_identity(start).unwrap();
        for marker in [
            b"20800229123456Z".as_slice(),
            b"21000228123456Z".as_slice(),
            &[0x06, 0x08, 0x2a, 0x86, 0x48, 0xce, 0x3d, 0x03, 0x01, 0x07],
        ] {
            assert!(
                identity
                    .certificate_der
                    .windows(marker.len())
                    .any(|window| window == marker)
            );
        }
    }
}
