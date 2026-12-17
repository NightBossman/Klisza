use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ciemnia_core::{protocol::*, server::*};
use mock_phone::{
    client::Client,
    state::{State, hash, uuid},
    transfer::{load_plan, manifest_path},
};
use serde_json::Value;
use std::{
    collections::HashMap,
    fs,
    net::{Ipv4Addr, SocketAddr},
    path::PathBuf,
    process::{Command, Output},
    sync::{Arc, Mutex},
    time::{Duration, Instant},
};

#[path = "../../demo-media/fixtures/protocol_payload.rs"]
mod media;
#[path = "../../../desktop/ciemnia-core/tests/support/mod.rs"]
mod secrets;

#[derive(Default)]
struct Probe {
    batches: HashMap<String, OpenBatchRequest>,
    files: HashMap<String, (DeclareFileRequest, Vec<u8>)>,
    receipts: Vec<Receipt>,
    starts: Vec<u64>,
    writes: Vec<usize>,
    conflict: bool,
    failure: Option<ErrorCode>,
    wrong_receipt: bool,
    finished: usize,
}

#[derive(Clone, Default)]
struct TestStorage(Arc<Mutex<Probe>>);

impl Storage for TestStorage {
    fn status(&mut self) -> StorageResult<StorageStatus> {
        Ok(StorageStatus {
            save_root_display: "Synthetic storage".into(),
            free_bytes: 100_000_000_000,
            subfolder_layout: SubfolderLayout::ByAlbum,
        })
    }
    fn open_batch(&mut self, request: OpenBatchRequest) -> StorageResult<()> {
        self.0
            .lock()
            .unwrap()
            .batches
            .insert(request.batch_id.clone(), request);
        Ok(())
    }
    fn finish_batch(&mut self, _: &str) -> StorageResult<FinishBatchResponse> {
        let mut probe = self.0.lock().unwrap();
        probe.finished += 1;
        Ok(FinishBatchResponse {
            received: probe.receipts.len() as u64,
            deduplicated: 0,
            failed: vec![],
        })
    }
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        let mut probe = self.0.lock().unwrap();
        if let Some(code) = probe.failure {
            return Err(code.into());
        }
        if let Some(receipt) = probe.receipts.iter().find(|r| r.sha256 == request.sha256) {
            let mut receipt = receipt.clone();
            receipt.file_id = request.file_id;
            receipt.via = ReceiptVia::Dedup;
            return Ok(DeclareFileResponse::AlreadyReceived { receipt });
        }
        let (_, bytes) = probe
            .files
            .entry(request.file_id.clone())
            .or_insert((request, Vec::new()));
        Ok(DeclareFileResponse::Upload {
            offset: bytes.len() as u64,
        })
    }
    fn begin_chunk(&mut self, id: &str, offset: u64) -> StorageResult<()> {
        let mut probe = self.0.lock().unwrap();
        let conflict = probe.conflict;
        probe.conflict = false;
        let (request, bytes) = probe.files.get_mut(id).unwrap();
        if conflict {
            bytes.extend_from_slice(&media::jpeg_payload(request.size as usize)[..3]);
        }
        let actual = bytes.len() as u64;
        if offset != actual {
            return Err(StorageError::Offset(actual));
        }
        probe.starts.push(offset);
        Ok(())
    }
    fn write_chunk(&mut self, id: &str, bytes: &[u8]) -> StorageResult<u64> {
        let mut probe = self.0.lock().unwrap();
        probe.writes.push(bytes.len());
        let (request, data) = probe.files.get_mut(id).unwrap();
        if data.len() as u64 + bytes.len() as u64 > request.size {
            return Err(ErrorCode::F4.into());
        }
        data.extend_from_slice(bytes);
        Ok(data.len() as u64)
    }
    fn commit_file(&mut self, id: &str) -> StorageResult<CommitFileResponse> {
        let mut probe = self.0.lock().unwrap();
        let (request, bytes) = &probe.files[id];
        if bytes.len() as u64 != request.size || hash(bytes) != request.sha256 {
            return Err(ErrorCode::F2.into());
        }
        let receipt = Receipt {
            file_id: id.into(),
            sha256: if probe.wrong_receipt {
                "0".repeat(64)
            } else {
                request.sha256.clone()
            },
            relative_path: format!("{}/{}", request.album.name, request.file_name),
            received_at: "2026-10-09T12:00:00.000Z".into(),
            via: ReceiptVia::Upload,
        };
        probe.receipts.push(receipt.clone());
        Ok(CommitFileResponse { receipt })
    }
    fn cancel_file(&mut self, id: &str) -> StorageResult<()> {
        self.0.lock().unwrap().files.remove(id);
        Ok(())
    }
    fn query_receipts(
        &mut self,
        request: QueryReceiptsRequest,
    ) -> StorageResult<QueryReceiptsResponse> {
        let probe = self.0.lock().unwrap();
        Ok(QueryReceiptsResponse {
            items: request
                .sha256
                .into_iter()
                .map(|sha256| {
                    let paths = probe
                        .receipts
                        .iter()
                        .filter(|r| r.sha256 == sha256)
                        .map(|r| r.relative_path.clone())
                        .collect::<Vec<_>>();
                    ReceiptPresence {
                        sha256,
                        known: !paths.is_empty(),
                        present: !paths.is_empty(),
                        relative_paths: paths,
                    }
                })
                .collect(),
        })
    }
    fn rename_album(
        &mut self,
        _: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        if request.new_name == "Conflict" {
            return Err(ErrorCode::C5.into());
        }
        Ok(RenameAlbumResponse::Renamed {
            relative_folder: request.new_name,
        })
    }
}

struct Fixture {
    server: Option<ServerHandle>,
    storage: TestStorage,
    secrets: secrets::MemorySecrets,
    directory: PathBuf,
    state_path: PathBuf,
}

impl Fixture {
    fn new() -> Self {
        let directory = std::env::temp_dir().join(format!("mock-phone-test-{}", uuid().unwrap()));
        fs::create_dir(&directory).unwrap();
        let mut value = Self {
            server: None,
            storage: TestStorage::default(),
            secrets: secrets::MemorySecrets::default(),
            state_path: directory.join("state.json"),
            directory,
        };
        value.restart();
        value
    }
    fn restart(&mut self) {
        drop(self.server.take());
        self.server = Some(
            ServerHandle::spawn(
                ServerConfig {
                    bind_address: Ipv4Addr::LOCALHOST,
                    preferred_port: 0,
                    ..Default::default()
                },
                Box::new(self.secrets.clone()),
                Box::new(self.storage.clone()),
                Arc::new(ChannelEvents::new(std::sync::mpsc::channel().0, || {})),
            )
            .unwrap(),
        );
    }
    fn cli(&self, args: &[&str]) -> Output {
        Command::new(env!("CARGO_BIN_EXE_mock-phone"))
            .arg("--state")
            .arg(&self.state_path)
            .args(args)
            .output()
            .unwrap()
    }
    fn ok(&self, args: &[&str]) -> Value {
        let output = self.cli(args);
        assert!(
            output.status.success(),
            "{}",
            String::from_utf8_lossy(&output.stderr)
        );
        serde_json::from_slice(&output.stdout).unwrap()
    }
    fn pair(&self) -> String {
        let server = self.server.as_ref().unwrap();
        let pairing = server.begin_pairing(false).unwrap();
        let pin = URL_SAFE_NO_PAD.encode(ring::digest::digest(
            &ring::digest::SHA256,
            &server.certificate_der,
        ));
        let uri = format!(
            "ciemnia://pair?v=1&h={}&p={}&t={}&f={pin}&n=Test",
            Ipv4Addr::LOCALHOST,
            pairing.address.port(),
            pairing.code.token
        );
        let output = self.cli(&["pair", &uri]);
        assert!(
            output.status.success(),
            "{}",
            String::from_utf8_lossy(&output.stderr)
        );
        let state = State::load(&self.state_path).unwrap();
        let all = format!(
            "{}{}",
            String::from_utf8_lossy(&output.stdout),
            String::from_utf8_lossy(&output.stderr)
        );
        assert!(!all.contains(&state.device_token));
        assert!(!all.contains(&pairing.code.token));
        pin
    }
    fn media(&self, name: &str, size: usize) -> PathBuf {
        let path = self.directory.join(name);
        fs::write(&path, media::jpeg_payload(size)).unwrap();
        path
    }
    fn partial_bytes(&self) -> usize {
        self.storage
            .0
            .lock()
            .unwrap()
            .files
            .values()
            .map(|(_, b)| b.len())
            .sum()
    }
    fn wait_partial(&self, expected: usize) -> usize {
        let deadline = Instant::now() + Duration::from_secs(3);
        loop {
            let bytes = self.partial_bytes();
            if bytes == expected {
                return bytes;
            }
            assert!(
                bytes < expected && Instant::now() < deadline,
                "complete prefix did not reach storage"
            );
            std::thread::sleep(Duration::from_millis(10));
        }
    }
}

impl Drop for Fixture {
    fn drop(&mut self) {
        drop(self.server.take());
        let _ = fs::remove_dir_all(&self.directory);
    }
}

#[test]
fn cli_pairs_sends_multiple_chunks_queries_renames_and_measures_throughput() {
    let fixture = Fixture::new();
    fixture.pair();
    assert_eq!(fixture.ok(&["hello"])["protocolVersion"], 1);
    let first = fixture.media("żółć.jpg", 8 * 1024 * 1024 + 256);
    let second = fixture.media("small.jpg", 128);
    let result = fixture.ok(&[
        "send",
        first.to_str().unwrap(),
        second.to_str().unwrap(),
        "--album",
        "Żółć",
    ]);
    assert_eq!(result["receipts"].as_array().unwrap().len(), 2);
    assert!(
        result["receipts"][0]["relativePath"]
            .as_str()
            .unwrap()
            .contains("Żółć")
    );
    let plan = load_plan(&manifest_path(&fixture.state_path)).unwrap();
    assert!(plan.finished);
    let id = &plan.files[0].request.album.album_id;
    let hash = &plan.files[0].request.sha256;
    assert_eq!(fixture.ok(&["query", hash])["items"][0]["present"], true);
    assert_eq!(
        fixture.ok(&["rename-album", id, "Nowy"])["relativeFolder"],
        "Nowy"
    );
    assert_eq!(fixture.ok(&["throughput"])["bytes"], 1024 * 1024);
    let probe = fixture.storage.0.lock().unwrap();
    assert!(probe.starts.contains(&(8 * 1024 * 1024)));
    assert!(probe.writes.iter().all(|size| *size <= 8 * 1024 * 1024));
    assert_eq!(probe.finished, 1);
}

#[test]
fn cli_drop_and_resume_keep_ids_and_use_server_offset() {
    let fixture = Fixture::new();
    fixture.pair();
    let file = fixture.media("resume.jpg", 256 * 1024);
    let output = fixture.cli(&["send", file.to_str().unwrap(), "--drop-after", "65536"]);
    assert_eq!(
        output.status.code(),
        Some(3),
        "{}",
        String::from_utf8_lossy(&output.stderr)
    );
    let partial = fixture.wait_partial(65536);
    assert_eq!(partial, 65536);
    let before = load_plan(&manifest_path(&fixture.state_path)).unwrap();
    assert!(!before.finished && before.files[0].receipt.is_none());
    assert_eq!(fixture.storage.0.lock().unwrap().finished, 0);
    fixture.ok(&["send", "--resume"]);
    let after = load_plan(&manifest_path(&fixture.state_path)).unwrap();
    assert_eq!(before.batch.batch_id, after.batch.batch_id);
    assert_eq!(before.files[0].request, after.files[0].request);
    assert!(after.finished);
    let probe = fixture.storage.0.lock().unwrap();
    assert!(probe.starts.contains(&(partial as u64)));
    assert_eq!(
        probe.files.values().next().unwrap().1,
        media::jpeg_payload(256 * 1024)
    );
}

#[test]
fn cli_resumes_after_server_restart_and_address_change() {
    let mut fixture = Fixture::new();
    let pin = fixture.pair();
    let file = fixture.media("restart.jpg", 131072);
    assert_eq!(
        fixture
            .cli(&["send", file.to_str().unwrap(), "--drop-after", "4096"])
            .status
            .code(),
        Some(3)
    );
    fixture.wait_partial(4096);
    let state = State::load(&fixture.state_path).unwrap();
    fixture.restart();
    let SocketAddr::V4(address) = fixture
        .server
        .as_ref()
        .unwrap()
        .snapshot()
        .unwrap()
        .address
        .unwrap()
    else {
        panic!()
    };
    fixture.ok(&[
        "--address",
        &address.to_string(),
        "--fingerprint",
        &pin,
        "send",
        "--resume",
    ]);
    assert_eq!(
        State::load(&fixture.state_path).unwrap().device_id,
        state.device_id
    );
    assert!(
        load_plan(&manifest_path(&fixture.state_path))
            .unwrap()
            .finished
    );
}

#[test]
fn pin_mismatch_aborts_without_authentication_and_unpaired_hello_works() {
    let fixture = Fixture::new();
    let pin = fixture.pair();
    let state = State::load(&fixture.state_path).unwrap();
    let hello = fixture.ok(&[
        "--address",
        &state.address.to_string(),
        "--fingerprint",
        &pin,
        "hello",
    ]);
    assert_eq!(hello["protocolVersion"], 1);
    let wrong = URL_SAFE_NO_PAD.encode([0; 32]);
    let error = Client::connect(state.address, &wrong, &state.device_id, &state.device_token)
        .err()
        .unwrap()
        .to_string();
    assert!(error.contains("E-S1"), "{error}");
    let output = fixture.cli(&[
        "--address",
        &state.address.to_string(),
        "--fingerprint",
        &wrong,
        "query",
        &"a".repeat(64),
    ]);
    assert_eq!(output.status.code(), Some(1));
    assert!(String::from_utf8_lossy(&output.stderr).contains("E-S1"));
    assert!(fixture.storage.0.lock().unwrap().files.is_empty());
}

#[test]
fn invalid_pairing_and_forgotten_device_preserve_safe_output() {
    let fixture = Fixture::new();
    fixture.pair();
    fixture.server.as_ref().unwrap().forget_device().unwrap();
    let output = fixture.cli(&["throughput"]);
    assert_eq!(output.status.code(), Some(1));
    let state = State::load(&fixture.state_path).unwrap();
    assert!(!String::from_utf8_lossy(&output.stderr).contains(&state.device_token));
}

#[test]
fn server_errors_and_bad_receipts_never_finish_or_mark_received() {
    for wrong_receipt in [false, true] {
        let fixture = Fixture::new();
        fixture.pair();
        {
            let mut probe = fixture.storage.0.lock().unwrap();
            probe.wrong_receipt = wrong_receipt;
            if !wrong_receipt {
                probe.failure = Some(ErrorCode::C2);
            }
        }
        let file = fixture.media("failure.jpg", 128);
        let output = fixture.cli(&["send", file.to_str().unwrap()]);
        assert_eq!(output.status.code(), Some(1));
        let code = if wrong_receipt { "E-F2" } else { "E-C2" };
        assert!(String::from_utf8_lossy(&output.stderr).contains(code));
        let plan = load_plan(&manifest_path(&fixture.state_path)).unwrap();
        assert!(!plan.finished && plan.files[0].receipt.is_none());
        assert_eq!(fixture.storage.0.lock().unwrap().finished, 0);
    }
}

#[test]
fn offset_conflict_recovers_and_deduplication_skips_content() {
    let fixture = Fixture::new();
    fixture.pair();
    fixture.storage.0.lock().unwrap().conflict = true;
    let file = fixture.media("conflict.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap()]);
    let count = fixture.storage.0.lock().unwrap().writes.len();
    let result = fixture.ok(&["send", file.to_str().unwrap()]);
    assert_eq!(result["receipts"][0]["via"], "DEDUP");
    assert_eq!(fixture.storage.0.lock().unwrap().writes.len(), count);
    let state = State::load(&fixture.state_path).unwrap();
    let id = state.albums.values().next().unwrap();
    let output = fixture.cli(&["rename-album", id, "Conflict"]);
    assert_eq!(output.status.code(), Some(1));
    assert!(String::from_utf8_lossy(&output.stderr).contains("E-C5"));
}

#[test]
fn changed_source_and_new_send_cannot_overwrite_pending_manifest() {
    let fixture = Fixture::new();
    fixture.pair();
    let file = fixture.media("changed.jpg", 4096);
    assert_eq!(
        fixture
            .cli(&["send", file.to_str().unwrap(), "--drop-after", "1024"])
            .status
            .code(),
        Some(3)
    );
    fixture.wait_partial(1024);
    let manifest = manifest_path(&fixture.state_path);
    let before = fs::read(&manifest).unwrap();
    assert_eq!(
        fixture.cli(&["send", file.to_str().unwrap()]).status.code(),
        Some(1)
    );
    assert_eq!(fs::read(&manifest).unwrap(), before);
    fs::write(&file, media::jpeg_payload(4097)).unwrap();
    let output = fixture.cli(&["send", "--resume"]);
    assert_eq!(output.status.code(), Some(1));
    assert!(String::from_utf8_lossy(&output.stderr).contains("source file changed"));
    assert_eq!(fixture.storage.0.lock().unwrap().finished, 0);
}

#[test]
fn state_updates_are_atomic_and_corruption_is_not_replaced() {
    let fixture = Fixture::new();
    fixture.pair();
    let mut state = State::load(&fixture.state_path).unwrap();
    state.albums.insert("Test".into(), uuid().unwrap());
    state.save(&fixture.state_path).unwrap();
    assert_eq!(
        State::load(&fixture.state_path).unwrap().albums,
        state.albums
    );
    fs::write(&fixture.state_path, b"broken").unwrap();
    assert_eq!(fixture.cli(&["hello"]).status.code(), Some(1));
    assert_eq!(fs::read(&fixture.state_path).unwrap(), b"broken");
}

#[test]
fn cli_help_and_invalid_arguments_have_distinct_exit_codes() {
    assert!(
        Command::new(env!("CARGO_BIN_EXE_mock-phone"))
            .arg("--help")
            .output()
            .unwrap()
            .status
            .success()
    );
    assert_eq!(
        Command::new(env!("CARGO_BIN_EXE_mock-phone"))
            .args(["send", "--drop-after", "x"])
            .output()
            .unwrap()
            .status
            .code(),
        Some(2)
    );
}

#[test]
fn receipt_validation_rejects_traversal_even_with_matching_hash() {
    let fixture = Fixture::new();
    fixture.pair();
    let file = fixture.media("receipt.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap()]);
    let plan = load_plan(&manifest_path(&fixture.state_path)).unwrap();
    let request = &plan.files[0].request;
    let mut receipt = plan.files[0].receipt.clone().unwrap();
    for path in [
        "../escape.jpg",
        "/absolute.jpg",
        "folder\\escape.jpg",
        "C:escape.jpg",
    ] {
        receipt.relative_path = path.into();
        assert!(mock_phone::transfer::validate_receipt(&receipt, request).is_err());
    }
}

#[test]
fn rejected_pairing_token_keeps_existing_local_pairing_and_is_not_logged() {
    let fixture = Fixture::new();
    fixture.pair();
    let before = fs::read(&fixture.state_path).unwrap();
    let server = fixture.server.as_ref().unwrap();
    let session = server.begin_pairing(true).unwrap();
    let pin = URL_SAFE_NO_PAD.encode(ring::digest::digest(
        &ring::digest::SHA256,
        &server.certificate_der,
    ));
    let wrong_token = URL_SAFE_NO_PAD.encode([0; 16]);
    let uri = format!(
        "ciemnia://pair?v=1&h={}&p={}&t={wrong_token}&f={pin}&n=Test",
        Ipv4Addr::LOCALHOST,
        session.address.port()
    );
    let output = fixture.cli(&["pair", &uri]);
    assert_eq!(output.status.code(), Some(1));
    assert!(String::from_utf8_lossy(&output.stderr).contains("E-S4"));
    assert!(!String::from_utf8_lossy(&output.stderr).contains(&wrong_token));
    assert_eq!(fs::read(&fixture.state_path).unwrap(), before);
}

#[test]
fn saved_device_is_unauthorized_after_server_forgets_it() {
    let fixture = Fixture::new();
    fixture.pair();
    let server = fixture.server.as_ref().unwrap();
    server.forget_device().unwrap();
    let session = server.begin_pairing(false).unwrap();
    let mut state = State::load(&fixture.state_path).unwrap();
    let SocketAddr::V4(address) = session.address else {
        panic!()
    };
    state.address = address;
    state.save(&fixture.state_path).unwrap();
    let output = fixture.cli(&["query", &"a".repeat(64)]);
    assert_eq!(output.status.code(), Some(1));
    assert!(
        String::from_utf8_lossy(&output.stderr).contains("E-S2"),
        "{}",
        String::from_utf8_lossy(&output.stderr).replace(&state.device_token, "[redacted]")
    );
    assert!(!String::from_utf8_lossy(&output.stderr).contains(&state.device_token));
}

#[test]
fn impossible_drop_threshold_is_rejected_before_any_batch_or_content() {
    let fixture = Fixture::new();
    fixture.pair();
    let file = fixture.media("threshold.jpg", 128);
    let output = fixture.cli(&["send", file.to_str().unwrap(), "--drop-after", "128"]);
    assert_eq!(output.status.code(), Some(1));
    let probe = fixture.storage.0.lock().unwrap();
    assert!(probe.batches.is_empty() && probe.files.is_empty() && probe.receipts.is_empty());
}
