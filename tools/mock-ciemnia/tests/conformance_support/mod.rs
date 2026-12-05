use super::{app, cli, client, state, transfer};
mod android;
use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ciemnia_core::{protocol::*, server::*, storage::*};
use mock_ciemnia::{MockServer, cli::Options};
use rustls::{ClientConfig, ClientConnection, RootCertStore, StreamOwned, pki_types::*};
use serde_json::Value;
use std::{
    fs,
    io::Write,
    net::{SocketAddr, TcpStream},
    path::PathBuf,
    sync::{
        Arc,
        atomic::{AtomicU64, Ordering},
    },
    time::{Duration, Instant},
};

pub use storage_support::media;

#[path = "../../../demo-media/fixtures/executable_payload.rs"]
pub mod executable;

#[allow(dead_code)]
#[path = "../../../../desktop/ciemnia-core/tests/storage_support/mod.rs"]
mod storage_support;

struct FixtureDisk {
    root: PathBuf,
    free_bytes: u64,
}

fn used_bytes(path: &std::path::Path) -> std::io::Result<u64> {
    let mut used = 0;
    for entry in fs::read_dir(path)? {
        let entry = entry?;
        if entry.file_type()?.is_dir() {
            used += used_bytes(&entry.path())?;
        } else if entry
            .path()
            .extension()
            .is_none_or(|extension| extension != "json")
        {
            used += fs::File::open(entry.path())?.metadata()?.len();
        }
    }
    Ok(used)
}

impl DiskOps for FixtureDisk {
    fn free_bytes(&self, _: &std::path::Path) -> std::io::Result<u64> {
        Ok(self.free_bytes.saturating_sub(used_bytes(&self.root)?))
    }
    fn hide_directory(&self, path: &std::path::Path) -> std::io::Result<()> {
        storage_support::TestDisk::default().hide_directory(path)
    }
    fn move_file(
        &self,
        source: &std::path::Path,
        target: &std::path::Path,
        replace: bool,
    ) -> std::io::Result<()> {
        storage_support::TestDisk::default().move_file(source, target, replace)
    }
    fn copy_file(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        storage_support::TestDisk::default().copy_file(source, target)
    }
    fn hard_link(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        storage_support::TestDisk::default().hard_link(source, target)
    }
    fn set_times(&self, path: &std::path::Path, ms: i64) -> std::io::Result<()> {
        storage_support::TestDisk::default().set_times(path, ms)
    }
}

fn start(options: Options) -> MockServer {
    let root = options.directory.join("received");
    fs::create_dir_all(&root).unwrap();
    let disk = DiskStorage::open(
        &root,
        &options.directory.join("storage"),
        Box::new(FixtureDisk {
            root: root.clone(),
            free_bytes: options.free_bytes,
        }),
        Arc::new(storage_support::Events::default()),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        mock_ciemnia::MEMORY_LIMIT,
    )
    .unwrap();
    MockServer::start_with_storage(options, Box::new(disk)).unwrap()
}

static NEXT: AtomicU64 = AtomicU64::new(0);

pub struct Fixture {
    pub mock: Option<MockServer>,
    pub directory: PathBuf,
}

impl Fixture {
    pub fn new(args: &[&str]) -> Self {
        let directory = std::env::temp_dir().join(format!(
            "ciemnia-conformance-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&directory).unwrap();
        let mut values = vec![
            "--state-dir".into(),
            directory.to_str().unwrap().into(),
            "--port".into(),
            "0".into(),
        ];
        values.extend(args.iter().map(|arg| arg.to_string()));
        let options = mock_ciemnia::cli::parse(values).unwrap().unwrap();
        Self {
            mock: Some(start(options)),
            directory,
        }
    }
    pub fn server(&self) -> &ServerHandle {
        &self.mock.as_ref().unwrap().server
    }
    pub fn state_path(&self) -> PathBuf {
        self.directory.join("phone.json")
    }
    pub fn state(&self) -> state::State {
        state::State::load(&self.state_path()).unwrap()
    }
    pub fn run(&self, args: &[&str]) -> super::Result<app::Outcome> {
        let mut values = vec!["--state".into(), self.state_path().to_str().unwrap().into()];
        values.extend(args.iter().map(|arg| arg.to_string()));
        app::execute(cli::parse(values)?)
    }
    pub fn ok(&self, args: &[&str]) -> Value {
        match self.run(args).unwrap() {
            app::Outcome::Json(value) => value,
            app::Outcome::Interrupted => panic!("unexpected interruption"),
        }
    }
    pub fn pair(&self) {
        let value: Value =
            serde_json::from_slice(&fs::read(self.directory.join("pairing.json")).unwrap())
                .unwrap();
        self.ok(&["pair", value["uri"].as_str().unwrap()]);
    }
    pub fn client(&self) -> client::Client {
        client::Client::paired(&self.state()).unwrap()
    }
    pub fn wire(&self) -> Wire {
        Wire::new(self.server())
    }
    pub fn query(&self, hash: &str) -> Value {
        self.ok(&["query", hash])
    }
    pub fn media(&self, name: &str, size: usize) -> PathBuf {
        let path = self.directory.join(name);
        fs::write(&path, media::jpeg_payload(size)).unwrap();
        path
    }
    pub fn plan(&self) -> transfer::BatchPlan {
        transfer::load_plan(&transfer::manifest_path(&self.state_path())).unwrap()
    }
    pub fn declare(&self, payload: &[u8]) -> DeclareFileRequest {
        let request = self.request(payload);
        self.open(&request);
        let response: DeclareFileResponse = self
            .client()
            .json("POST", "/v1/files", &request, 200)
            .unwrap();
        assert_eq!(response, DeclareFileResponse::Upload { offset: 0 });
        request
    }
    pub fn request(&self, payload: &[u8]) -> DeclareFileRequest {
        DeclareFileRequest {
            file_id: state::uuid().unwrap(),
            batch_id: state::uuid().unwrap(),
            album: Album {
                album_id: state::uuid().unwrap(),
                name: "Test".into(),
            },
            sha256: state::hash(payload),
            size: payload.len() as u64,
            file_name: "test.jpg".into(),
            mime_type: "image/jpeg".into(),
            mtime_ms: 0,
            taken_local_date: "2026-10-09".into(),
        }
    }
    pub fn open(&self, request: &DeclareFileRequest) {
        let _: Value = self
            .client()
            .json(
                "POST",
                "/v1/batches",
                &OpenBatchRequest {
                    batch_id: request.batch_id.clone(),
                    item_count: 1,
                    total_bytes: request.size,
                    video_count: None,
                    device_name: None,
                },
                201,
            )
            .unwrap();
    }
    pub fn offset(&self, request: &DeclareFileRequest) -> u64 {
        match self
            .client()
            .json("POST", "/v1/files", request, 200)
            .unwrap()
        {
            DeclareFileResponse::Upload { offset } => offset,
            _ => panic!("receipt issued before commit"),
        }
    }
    pub fn wait_prefix(&self, expected: u64) {
        let deadline = Instant::now() + Duration::from_secs(3);
        loop {
            let status: StatusResponse = self.client().json("GET", "/v1/status", &(), 200).unwrap();
            let actual = self.mock.as_ref().unwrap().options.free_bytes - status.free_bytes;
            if actual == expected {
                return;
            }
            assert!(
                actual < expected && Instant::now() < deadline,
                "expected prefix was not stored"
            );
            std::thread::sleep(Duration::from_millis(5));
        }
    }
    pub fn restart(&mut self, options: impl FnOnce(&mut Options)) {
        self.restart_server(options);
        self.refresh_address();
    }
    fn restart_server(&mut self, options: impl FnOnce(&mut Options)) {
        drop(self.mock.take());
        let mut config = Options {
            directory: self.directory.clone(),
            port: 0,
            ..Default::default()
        };
        options(&mut config);
        self.mock = Some(start(config));
    }
    pub fn refresh_address(&self) {
        let mut saved = self.state();
        let SocketAddr::V4(address) = self.server().snapshot().unwrap().address.unwrap() else {
            panic!()
        };
        saved.address = address;
        saved.save(&self.state_path()).unwrap();
    }
    pub fn pairing_uri(&self, token: &str) -> String {
        let address = self.server().snapshot().unwrap().address.unwrap();
        let pin = URL_SAFE_NO_PAD.encode(self.server().fingerprint);
        format!(
            "ciemnia://pair?v=1&h={}&p={}&t={token}&f={pin}&n=Test",
            address.ip(),
            address.port()
        )
    }
}

impl Drop for Fixture {
    fn drop(&mut self) {
        drop(self.mock.take());
        let _ = fs::remove_dir_all(&self.directory);
    }
}

pub struct Wire(StreamOwned<ClientConnection, TcpStream>);
impl Wire {
    fn new(server: &ServerHandle) -> Self {
        let mut roots = RootCertStore::empty();
        roots
            .add(CertificateDer::from(server.certificate_der.clone()))
            .unwrap();
        let config =
            ClientConfig::builder_with_provider(Arc::new(rustls::crypto::ring::default_provider()))
                .with_protocol_versions(&[&rustls::version::TLS13])
                .unwrap()
                .with_root_certificates(roots)
                .with_no_client_auth();
        let connection = ClientConnection::new(
            Arc::new(config),
            ServerName::try_from("ciemnia.local").unwrap(),
        )
        .unwrap();
        let socket = TcpStream::connect_timeout(
            &server.snapshot().unwrap().address.unwrap(),
            Duration::from_secs(3),
        )
        .unwrap();
        socket
            .set_read_timeout(Some(Duration::from_secs(2)))
            .unwrap();
        socket
            .set_write_timeout(Some(Duration::from_secs(2)))
            .unwrap();
        Self(StreamOwned::new(connection, socket))
    }
    pub fn send(&mut self, bytes: &[u8]) {
        self.0.write_all(bytes).unwrap();
        self.0.flush().unwrap();
    }
    pub fn begin_upload(
        &mut self,
        saved: &state::State,
        request: &DeclareFileRequest,
        prefix: &[u8],
    ) {
        self.send(format!("PUT /v1/files/{}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\nAuthorization: Bearer {}\r\nKlisza-Device: {}\r\nContent-Type: application/octet-stream\r\nContent-Length: {}\r\n\r\n", request.file_id, saved.device_token, saved.device_id, request.size).as_bytes());
        self.send(prefix);
    }
    pub fn response(&mut self) -> (u16, Vec<u8>) {
        client::read_response(&mut self.0).unwrap()
    }
}

pub fn expect_error((status, bytes): (u16, Vec<u8>), code: ErrorCode) {
    assert_eq!(status, code.info().http_status.unwrap());
    let error: ErrorResponse = serde_json::from_slice(&bytes).unwrap();
    assert_eq!(error.error.code, code);
    assert_eq!(error.error.class, code.info().class);
}
