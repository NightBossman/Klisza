use crate::{Result, invalid};
use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ring::{
    digest,
    rand::{SecureRandom, SystemRandom},
};
use serde::{Deserialize, Serialize};
use std::{collections::BTreeMap, fs, io::Read, net::SocketAddrV4, path::Path};

#[derive(Clone, Serialize, Deserialize)]
pub struct State {
    pub address: SocketAddrV4,
    pub fingerprint: String,
    pub device_id: String,
    pub device_token: String,
    pub albums: BTreeMap<String, String>,
}

impl State {
    pub fn load(path: &Path) -> Result<Self> {
        let file = fs::File::open(path)?;
        let mut bytes = Vec::new();
        file.take(1024 * 1024 + 1).read_to_end(&mut bytes)?;
        if bytes.len() > 1024 * 1024 {
            return Err(invalid("state exceeds 1 MiB"));
        }
        let state: Self =
            serde_json::from_slice(&bytes).map_err(|_| invalid("invalid state JSON"))?;
        if !crate::cli::uuid_valid(&state.device_id)
            || state.albums.values().any(|id| !crate::cli::uuid_valid(id))
        {
            return Err(invalid("invalid state identifier"));
        }
        if URL_SAFE_NO_PAD
            .decode(&state.device_token)
            .map_err(|_| invalid("invalid state token"))?
            .len()
            != 32
        {
            return Err(invalid("invalid state token"));
        }
        fingerprint(&state.fingerprint)?;
        Ok(state)
    }

    pub fn save(&self, path: &Path) -> Result<()> {
        save_json(path, self)
    }
}

pub fn save_json(path: &Path, value: &impl Serialize) -> Result<()> {
    let bytes = serde_json::to_vec_pretty(value)?;
    if bytes.len() > ciemnia_core::protocol::MAX_JSON_BYTES {
        return Err(invalid("state or manifest exceeds 1 MiB"));
    }
    if let Some(parent) = path.parent().filter(|p| !p.as_os_str().is_empty()) {
        fs::create_dir_all(parent)?;
    }
    let temporary = path.with_extension(format!("{}.tmp", uuid()?));
    let result = (|| -> Result<()> {
        let mut file = fs::OpenOptions::new()
            .write(true)
            .create_new(true)
            .open(&temporary)?;
        use std::io::Write;
        file.write_all(&bytes)?;
        file.sync_all()?;
        drop(file);
        fs::rename(&temporary, path)?;
        Ok(())
    })();
    if result.is_err() {
        let _ = fs::remove_file(&temporary);
    }
    result
}

pub fn uuid() -> Result<String> {
    let mut bytes = [0; 16];
    SystemRandom::new()
        .fill(&mut bytes)
        .map_err(|_| invalid("random unavailable"))?;
    bytes[6] = (bytes[6] & 15) | 64;
    bytes[8] = (bytes[8] & 63) | 128;
    let hex: String = bytes.iter().map(|byte| format!("{byte:02x}")).collect();
    Ok(format!(
        "{}-{}-{}-{}-{}",
        &hex[..8],
        &hex[8..12],
        &hex[12..16],
        &hex[16..20],
        &hex[20..]
    ))
}

pub fn fingerprint(value: &str) -> Result<[u8; 32]> {
    URL_SAFE_NO_PAD
        .decode(value)?
        .try_into()
        .map_err(|_| invalid("fingerprint must contain 32 bytes"))
}

pub fn hash(bytes: &[u8]) -> String {
    digest::digest(&digest::SHA256, bytes)
        .as_ref()
        .iter()
        .map(|byte| format!("{byte:02x}"))
        .collect()
}
