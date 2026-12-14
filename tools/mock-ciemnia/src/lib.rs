pub mod cli;
pub mod secrets;
pub mod storage;

use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ciemnia_core::server::*;
use std::{io, path::PathBuf, sync::Arc};

pub const MEMORY_LIMIT: u64 = 64 * 1024 * 1024;

struct Events(PathBuf);
impl EventSink for Events {
    fn emit(&self, event: ServerEvent) {
        if let ServerEvent::FileNameWithMultipleExtensions { file_id, rejected } = &event {
            eprintln!("multiple-extensions fileId={file_id} rejected={rejected}");
        }
        if matches!(
            event,
            ServerEvent::Paired { .. } | ServerEvent::PairingClosed | ServerEvent::DeviceForgotten
        ) {
            let _ = std::fs::remove_file(&self.0);
        }
    }
}

pub struct MockServer {
    pub server: ServerHandle,
    pub options: cli::Options,
}

impl MockServer {
    pub fn start(options: cli::Options) -> io::Result<Self> {
        let storage = Box::new(
            storage::MemoryStorage::new(options.free_bytes, options.wrong_hash)
                .with_save_root(&options.save_root),
        );
        Self::start_with_storage(options, storage)
    }
    pub fn start_with_storage(
        options: cli::Options,
        storage: Box<dyn Storage>,
    ) -> io::Result<Self> {
        std::fs::create_dir_all(&options.directory)?;
        let server = ServerHandle::spawn(
            ServerConfig {
                name: options.name.clone(),
                bind_address: options.bind,
                preferred_port: options.port,
                max_file_bytes: MEMORY_LIMIT,
                test_faults: options.faults.clone(),
                ..Default::default()
            },
            Box::new(secrets::LocalSecrets::open(
                options.directory.join("secrets.json"),
            )?),
            storage,
            Arc::new(Events(options.directory.join("pairing.json"))),
        )?;
        let mock = Self { server, options };
        mock.pair()?;
        Ok(mock)
    }
    pub fn pair(&self) -> io::Result<()> {
        let session = self
            .server
            .begin_pairing(true)
            .map_err(|code| io::Error::other(code.to_string()))?;
        let pin = URL_SAFE_NO_PAD.encode(self.server.fingerprint);
        let mut uri = pairing_uri(
            &self.options.name,
            &[self.options.advertise],
            session.address.port(),
            &session.code.token,
            &pin,
        );
        if self.options.advertise.is_loopback() {
            uri = uri.replace("h=&", &format!("h={}&", self.options.advertise));
        }
        secrets::save_json(
            &self.options.directory.join("pairing.json"),
            &serde_json::json!({"uri": uri}),
        )
    }
    pub fn status(&self) -> io::Result<serde_json::Value> {
        let snapshot = self
            .server
            .snapshot()
            .map_err(|code| io::Error::other(code.to_string()))?;
        Ok(serde_json::json!({
            "address": snapshot.address.map(|a| format!("{}:{}", self.options.advertise, a.port())),
            "fingerprint": URL_SAFE_NO_PAD.encode(self.server.fingerprint),
            "protocolVersion": ciemnia_core::protocol::PROTOCOL_VERSION,
            "pairingOpen": snapshot.pairing_open,
            "receiving": snapshot.receiving,
            "storage": "simulated",
        }))
    }
}
