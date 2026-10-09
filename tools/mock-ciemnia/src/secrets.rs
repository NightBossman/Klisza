use ciemnia_core::server::{IdentityData, PairedDevice, SecretStore};
use serde::{Deserialize, Serialize};
use std::{
    fs,
    io::{self, Read, Write},
    path::{Path, PathBuf},
};

#[derive(Default, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct Data {
    identity: Option<StoredIdentity>,
    device: Option<PairedDevice>,
}

#[derive(Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
struct StoredIdentity {
    certificate: Vec<u8>,
    key: Vec<u8>,
}

pub struct LocalSecrets {
    path: PathBuf,
    data: Data,
}

impl LocalSecrets {
    pub fn open(path: PathBuf) -> io::Result<Self> {
        let data = match fs::File::open(&path) {
            Ok(file) => {
                let mut bytes = Vec::new();
                file.take(1024 * 1024 + 1).read_to_end(&mut bytes)?;
                if bytes.len() > 1024 * 1024 {
                    return Err(io::Error::other("test state exceeds limit"));
                }
                let data: Data = serde_json::from_slice(&bytes)
                    .map_err(|_| io::Error::other("invalid test state"))?;
                if data.identity.as_ref().is_none_or(|identity| {
                    identity.key.is_empty() || identity.certificate.is_empty()
                }) {
                    return Err(io::Error::other("invalid test identity"));
                }
                data
            }
            Err(e) if e.kind() == io::ErrorKind::NotFound => Data::default(),
            Err(e) => return Err(e),
        };
        Ok(Self { path, data })
    }
}

pub fn save_json(path: &Path, value: &impl Serialize) -> io::Result<()> {
    let bytes = serde_json::to_vec(value).map_err(io::Error::other)?;
    if let Some(parent) = path.parent() {
        fs::create_dir_all(parent)?;
    }
    let temporary = path.with_extension("tmp");
    let mut file = fs::File::create(&temporary)?;
    file.write_all(&bytes)?;
    file.sync_all()?;
    drop(file);
    fs::rename(temporary, path)
}

impl SecretStore for LocalSecrets {
    fn load_identity(&mut self) -> io::Result<Option<IdentityData>> {
        Ok(self.data.identity.as_ref().map(|identity| IdentityData {
            certificate_der: identity.certificate.clone(),
            private_key: identity.key.clone().into(),
        }))
    }
    fn save_identity(&mut self, identity: &IdentityData) -> io::Result<()> {
        self.data.identity = Some(StoredIdentity {
            certificate: identity.certificate_der.clone(),
            key: identity.private_key.secret_pkcs8_der().to_vec(),
        });
        save_json(&self.path, &self.data)
    }
    fn load_device(&mut self) -> io::Result<Option<PairedDevice>> {
        Ok(self.data.device.clone())
    }
    fn save_device(&mut self, device: Option<&PairedDevice>) -> io::Result<()> {
        let old = self.data.device.clone();
        self.data.device = device.cloned();
        if let Err(error) = save_json(&self.path, &self.data) {
            self.data.device = old;
            return Err(error);
        }
        Ok(())
    }
}
