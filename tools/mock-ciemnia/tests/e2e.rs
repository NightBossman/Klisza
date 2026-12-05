#[allow(dead_code)]
#[path = "../../mock-phone/src/lib.rs"]
mod phone;
pub use phone::{Result, app, cli, client, invalid, state, transfer};
#[path = "../../demo-media/fixtures/protocol_payload.rs"]
mod media;

use ciemnia_core::{protocol::*, server::Storage};
use mock_ciemnia::{MockServer, storage::MemoryStorage};
use serde_json::Value;
use std::{
    fs,
    io::Write,
    path::PathBuf,
    process::{Command, Stdio},
    sync::atomic::{AtomicU64, Ordering},
    time::{Duration, Instant},
};

static NEXT: AtomicU64 = AtomicU64::new(0);
struct Directory(PathBuf);
impl Directory {
    fn new() -> Self {
        let path = std::env::temp_dir().join(format!(
            "mock-ciemnia-test-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&path).unwrap();
        Self(path)
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

struct Fixture {
    mock: Option<MockServer>,
    directory: Directory,
}
impl Fixture {
    fn new(args: &[&str]) -> Self {
        let directory = Directory::new();
        let mock = start(&directory, args);
        Self {
            mock: Some(mock),
            directory,
        }
    }
    fn run(&self, args: &[&str]) -> Result<app::Outcome> {
        let mut values = vec![
            "--state".into(),
            self.directory.0.join("phone.json").to_str().unwrap().into(),
        ];
        values.extend(args.iter().map(|s| s.to_string()));
        app::execute(cli::parse(values)?)
    }
    fn ok(&self, args: &[&str]) -> Value {
        match self.run(args).unwrap() {
            app::Outcome::Json(value) => value,
            _ => panic!("unexpected interruption"),
        }
    }
    fn pair(&self) {
        let value: Value =
            serde_json::from_slice(&fs::read(self.directory.0.join("pairing.json")).unwrap())
                .unwrap();
        self.ok(&["pair", value["uri"].as_str().unwrap()]);
        assert!(!self.directory.0.join("pairing.json").exists());
    }
    fn client(&self) -> client::Client {
        client::Client::paired(&state::State::load(&self.directory.0.join("phone.json")).unwrap())
            .unwrap()
    }
    fn media(&self, name: &str, size: usize) -> PathBuf {
        let path = self.directory.0.join(name);
        fs::write(&path, media::jpeg_payload(size)).unwrap();
        path
    }
}
impl Drop for Fixture {
    fn drop(&mut self) {
        drop(self.mock.take());
    }
}
fn start(directory: &Directory, args: &[&str]) -> MockServer {
    let mut values = vec![
        "--state-dir".into(),
        directory.0.to_str().unwrap().into(),
        "--port".into(),
        "0".into(),
    ];
    values.extend(args.iter().map(|s| s.to_string()));
    MockServer::start(mock_ciemnia::cli::parse(values).unwrap().unwrap()).unwrap()
}
fn declaration(size: u64, hash: String) -> DeclareFileRequest {
    DeclareFileRequest {
        file_id: "06d10361-d2fc-484f-897b-bc1839da51fa".into(),
        batch_id: "93f04688-509c-4d9b-bf0a-6ebc8281ba17".into(),
        album: Album {
            album_id: "99d10361-d2fc-484f-897b-bc1839da51fa".into(),
            name: "Test".into(),
        },
        sha256: hash,
        size,
        file_name: "test.jpg".into(),
        mime_type: "image/jpeg".into(),
        mtime_ms: 0,
        taken_local_date: "2026-10-09".into(),
    }
}
fn open(client: &mut client::Client, request: &DeclareFileRequest) {
    let _: Value = client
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
fn expect_error(status: u16, bytes: Vec<u8>, code: ErrorCode) {
    assert_eq!(status, code.info().http_status.unwrap());
    let value: ErrorResponse = serde_json::from_slice(&bytes).unwrap();
    assert_eq!(value.error.code, code);
    assert_eq!(value.error.class, code.info().class);
}

#[test]
fn headless_binary_handles_commands_without_exposing_pairing_secrets() {
    let directory = Directory::new();
    let mut child = Command::new(env!("CARGO_BIN_EXE_mock-ciemnia"))
        .args(["--state-dir", directory.0.to_str().unwrap(), "--port", "0"])
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped())
        .spawn()
        .unwrap();
    child
        .stdin
        .take()
        .unwrap()
        .write_all(b"status\noff\non\nforget\npair\nquit\n")
        .unwrap();
    let output = child.wait_with_output().unwrap();
    assert!(output.status.success());
    assert!(output.stderr.is_empty());
    let text = String::from_utf8(output.stdout).unwrap();
    let values: Vec<Value> = text
        .lines()
        .map(|line| serde_json::from_str(line).unwrap())
        .collect();
    assert_eq!(values.len(), 6);
    assert_eq!(values[2]["receiving"], false);
    assert!(values[2]["address"].is_null());
    assert_eq!(values[5]["pairingOpen"], true);
    let pairing: Value =
        serde_json::from_slice(&fs::read(directory.0.join("pairing.json")).unwrap()).unwrap();
    let uri = cli::PairUri::parse(pairing["uri"].as_str().unwrap()).unwrap();
    assert!(!text.contains(&uri.token));
    assert!(!text.contains("deviceToken"));
}

#[test]
fn every_injectable_error_uses_its_http_status_and_class_over_tls() {
    for entry in ERROR_CATALOG.iter().filter(|e| e.http_status.is_some()) {
        let fixture = Fixture::new(&["--fail", entry.code.as_str()]);
        if entry.code == ErrorCode::S3 {
            let pairing: Value = serde_json::from_slice(
                &fs::read(fixture.directory.0.join("pairing.json")).unwrap(),
            )
            .unwrap();
            let uri = cli::PairUri::parse(pairing["uri"].as_str().unwrap()).unwrap();
            assert!(
                client::Client::connect(uri.addresses[0], &uri.fingerprint, "", "")
                    .err()
                    .unwrap()
                    .to_string()
                    .contains("E-S3")
            );
        } else if entry.code == ErrorCode::S4 {
            let pairing: Value = serde_json::from_slice(
                &fs::read(fixture.directory.0.join("pairing.json")).unwrap(),
            )
            .unwrap();
            let uri = cli::PairUri::parse(pairing["uri"].as_str().unwrap()).unwrap();
            let (status, bytes) =
                client::Client::connect(uri.addresses[0], &uri.fingerprint, "", "")
                    .unwrap()
                    .raw(
                        "POST",
                        "/v1/pairing",
                        JSON_CONTENT_TYPE,
                        &serde_json::to_vec(&PairingRequest {
                            pairing_token: uri.token,
                            device_id: state::uuid().unwrap(),
                            device_name: "Test".into(),
                            klisza_version: "0.1.0".into(),
                        })
                        .unwrap(),
                    )
                    .unwrap();
            expect_error(status, bytes, entry.code);
        } else {
            fixture.pair();
            let (status, bytes) = fixture
                .client()
                .raw("GET", "/v1/status", JSON_CONTENT_TYPE, b"")
                .unwrap();
            expect_error(status, bytes, entry.code);
        }
    }
}

#[test]
fn forced_errors_preserve_authentication() {
    let fixture = Fixture::new(&["--fail", "E-C4"]);
    fixture.pair();
    let saved = state::State::load(&fixture.directory.0.join("phone.json")).unwrap();
    let (status, bytes) = client::Client::connect(
        saved.address,
        &saved.fingerprint,
        &saved.device_id,
        "invalid",
    )
    .unwrap()
    .raw("GET", "/v1/status", JSON_CONTENT_TYPE, b"")
    .unwrap();
    expect_error(status, bytes, ErrorCode::S2);
}

#[test]
fn mock_phone_sends_queries_deduplicates_copies_and_renames() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("żółć.jpg", 8 * 1024 * 1024 + 128);
    let result = fixture.ok(&["send", file.to_str().unwrap(), "--album", "Żółć"]);
    let hash = result["receipts"][0]["sha256"].as_str().unwrap();
    assert_eq!(result["receipts"][0]["via"], "UPLOAD");
    assert_eq!(fixture.ok(&["query", hash])["items"][0]["present"], true);
    let dedup = fixture.ok(&["send", file.to_str().unwrap(), "--album", "Żółć"]);
    assert_eq!(dedup["receipts"][0]["via"], "DEDUP");
    let copied = fixture.ok(&["send", file.to_str().unwrap(), "--album", "Drugi"]);
    assert_eq!(copied["receipts"][0]["via"], "COPY");
    let saved = state::State::load(&fixture.directory.0.join("phone.json")).unwrap();
    let id = &saved.albums["Żółć"];
    assert_eq!(
        fixture.ok(&["rename-album", id, "Nowy"])["relativeFolder"],
        "Nowy"
    );
    let result = fixture.ok(&["query", hash]);
    assert!(
        result["items"][0]["relativePaths"]
            .as_array()
            .unwrap()
            .iter()
            .any(|p| p.as_str().unwrap().starts_with("Nowy/"))
    );
    assert_eq!(fixture.ok(&["throughput"])["bytes"], 1024 * 1024);
}

#[test]
fn dropped_tls_preserves_exact_prefix_across_files_and_resumes_once() {
    let fixture = Fixture::new(&["--drop-after", "131"]);
    fixture.pair();
    let first = fixture.media("first.jpg", 64);
    let second = fixture.media("second.jpg", 100_000);
    assert!(
        fixture
            .run(&["send", first.to_str().unwrap(), second.to_str().unwrap()])
            .is_err()
    );
    let plan = transfer::load_plan(&transfer::manifest_path(
        &fixture.directory.0.join("phone.json"),
    ))
    .unwrap();
    let request = &plan.files[1].request;
    let value: DeclareFileResponse = fixture
        .client()
        .json("POST", "/v1/files", request, 200)
        .unwrap();
    assert_eq!(value, DeclareFileResponse::Upload { offset: 67 });
    let receipts = fixture.ok(&["send", "--resume"]);
    assert_eq!(receipts["receipts"].as_array().unwrap().len(), 2);
}

#[test]
fn dropping_before_first_byte_also_allows_resume() {
    let fixture = Fixture::new(&["--drop-after", "0"]);
    fixture.pair();
    let file = fixture.media("test.jpg", 128);
    assert!(fixture.run(&["send", file.to_str().unwrap()]).is_err());
    assert_eq!(
        fixture.ok(&["send", "--resume"])["receipts"]
            .as_array()
            .unwrap()
            .len(),
        1
    );
}

#[test]
fn wrong_hash_rejects_commit_without_receipt_and_reports_batch_failure() {
    let fixture = Fixture::new(&["--wrong-hash"]);
    fixture.pair();
    let file = fixture.media("test.jpg", 128);
    assert!(
        fixture
            .run(&["send", file.to_str().unwrap()])
            .err()
            .unwrap()
            .to_string()
            .contains("E-F2")
    );
    let plan = transfer::load_plan(&transfer::manifest_path(
        &fixture.directory.0.join("phone.json"),
    ))
    .unwrap();
    let hash = &plan.files[0].request.sha256;
    assert_eq!(fixture.ok(&["query", hash])["items"][0]["known"], false);
    let result: FinishBatchResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/batches/{}/finish", plan.batch.batch_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!(result.received, 0);
    assert_eq!(result.failed[0].code, ErrorCode::F2);
}

#[test]
fn free_bytes_affects_status_and_declaration_with_one_gib_reserve() {
    for free in [1024 * 1024 * 1024 + 127, 1024 * 1024 * 1024 + 128] {
        let fixture = Fixture::new(&["--free-bytes", &free.to_string()]);
        fixture.pair();
        let mut client = fixture.client();
        let status: StatusResponse = client.json("GET", "/v1/status", &(), 200).unwrap();
        assert_eq!(status.free_bytes, free);
        let payload = media::jpeg_payload(128);
        let request = declaration(128, state::hash(&payload));
        open(&mut client, &request);
        let (status, bytes) = client
            .raw(
                "POST",
                "/v1/files",
                JSON_CONTENT_TYPE,
                &serde_json::to_vec(&request).unwrap(),
            )
            .unwrap();
        if free % 1024 == 127 {
            expect_error(status, bytes, ErrorCode::C2);
        } else {
            assert_eq!(status, 200);
            client
                .raw(
                    "PUT",
                    &format!("/v1/files/{}/content?offset=0", request.file_id),
                    FILE_CONTENT_TYPE,
                    &payload,
                )
                .unwrap();
            let status: StatusResponse = client.json("GET", "/v1/status", &(), 200).unwrap();
            assert_eq!(status.free_bytes, free - 128);
        }
    }
}

#[test]
fn slow_delays_responses_without_blocking_server_commands() {
    let fixture = Fixture::new(&["--slow", "250"]);
    fixture.pair();
    let saved = state::State::load(&fixture.directory.0.join("phone.json")).unwrap();
    let (send, receive) = std::sync::mpsc::channel();
    let worker = std::thread::spawn(move || {
        let mut client = client::Client::paired(&saved).unwrap();
        send.send(()).unwrap();
        let now = Instant::now();
        let result = client
            .raw("GET", "/v1/ping", JSON_CONTENT_TYPE, b"")
            .unwrap();
        assert!(now.elapsed() >= Duration::from_millis(250));
        expect_error(result.0, result.1, ErrorCode::C1);
    });
    receive.recv().unwrap();
    let now = Instant::now();
    fixture
        .mock
        .as_ref()
        .unwrap()
        .server
        .set_receiving(false)
        .unwrap();
    assert!(now.elapsed() < Duration::from_millis(200));
    worker.join().unwrap();
}

#[test]
fn restarting_keeps_certificate_and_device_but_clears_simulated_data() {
    let mut fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("test.jpg", 128);
    let result = fixture.ok(&["send", file.to_str().unwrap()]);
    let hash = result["receipts"][0]["sha256"].as_str().unwrap();
    let pin = fixture.mock.as_ref().unwrap().server.fingerprint;
    drop(fixture.mock.take());
    fixture.mock = Some(start(&fixture.directory, &[]));
    assert_eq!(pin, fixture.mock.as_ref().unwrap().server.fingerprint);
    let saved = state::State::load(&fixture.directory.0.join("phone.json")).unwrap();
    let port = fixture
        .mock
        .as_ref()
        .unwrap()
        .server
        .snapshot()
        .unwrap()
        .address
        .unwrap()
        .port();
    let result = fixture.ok(&[
        "--address",
        &format!("{}:{port}", saved.address.ip()),
        "--fingerprint",
        &saved.fingerprint,
        "query",
        hash,
    ]);
    assert_eq!(result["items"][0]["known"], false);
}

#[test]
fn received_data_stays_immutable_and_invalid_offsets_return_actual_length() {
    let mut storage = MemoryStorage::new(u64::MAX, false);
    let payload = media::jpeg_payload(128);
    let request = declaration(128, state::hash(&payload));
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 1,
            total_bytes: 128,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    storage.declare_file(request.clone()).unwrap();
    storage
        .write_chunk(&request.file_id, &payload[..64])
        .unwrap();
    assert_eq!(
        storage.begin_chunk(&request.file_id, 0),
        Err(ciemnia_core::server::StorageError::Offset(64))
    );
    assert_eq!(
        storage.declare_file(request.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 64 }
    );
    let mut changed = request.clone();
    changed.size = 129;
    assert!(storage.declare_file(changed).is_err());
    storage
        .write_chunk(&request.file_id, &payload[64..])
        .unwrap();
    let receipt = storage.commit_file(&request.file_id).unwrap();
    assert_eq!(receipt.receipt.received_at.len(), 24);
    assert!(storage.write_chunk(&request.file_id, b"x").is_err());
    storage.cancel_file(&request.file_id).unwrap();
    assert_eq!(storage.commit_file(&request.file_id).unwrap(), receipt);
}

#[test]
fn storage_limits_reservations_and_cancellation_releases_capacity() {
    let mut storage = MemoryStorage::new(u64::MAX, false);
    let request = declaration(mock_ciemnia::MEMORY_LIMIT, "0".repeat(64));
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 2,
            total_bytes: request.size + 1,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    storage.declare_file(request.clone()).unwrap();
    let mut second = request.clone();
    second.file_id = state::uuid().unwrap();
    second.size = 1;
    assert_eq!(
        storage.declare_file(second.clone()),
        Err(ErrorCode::F4.into())
    );
    storage.cancel_file(&request.file_id).unwrap();
    assert!(storage.declare_file(second).is_ok());
}

#[test]
fn failed_hash_verification_never_creates_receipt() {
    let mut storage = MemoryStorage::new(u64::MAX, false);
    let request = declaration(64, "0".repeat(64));
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 1,
            total_bytes: 64,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    storage.declare_file(request.clone()).unwrap();
    storage
        .write_chunk(&request.file_id, &media::jpeg_payload(64))
        .unwrap();
    assert_eq!(
        storage.commit_file(&request.file_id),
        Err(ErrorCode::F2.into())
    );
    assert!(
        !storage
            .query_receipts(QueryReceiptsRequest {
                sha256: vec![request.sha256],
                check_presence: true
            })
            .unwrap()
            .items[0]
            .known
    );
}

#[test]
fn headless_binary_rejects_corrupt_state_without_printing_it() {
    let directory = Directory::new();
    fs::write(directory.0.join("secrets.json"), b"PRIVATE_TEST_MARKER").unwrap();
    let output = Command::new(env!("CARGO_BIN_EXE_mock-ciemnia"))
        .args(["--state-dir", directory.0.to_str().unwrap()])
        .output()
        .unwrap();
    assert_eq!(output.status.code(), Some(1));
    assert!(output.stdout.is_empty());
    assert!(
        !String::from_utf8(output.stderr)
            .unwrap()
            .contains("PRIVATE_TEST_MARKER")
    );
}

#[test]
fn declaration_over_limit_and_rename_conflict_return_protocol_errors() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let mut client = fixture.client();
    let request = declaration(mock_ciemnia::MEMORY_LIMIT + 1, "0".repeat(64));
    open(&mut client, &request);
    let (status, bytes) = client
        .raw(
            "POST",
            "/v1/files",
            JSON_CONTENT_TYPE,
            &serde_json::to_vec(&request).unwrap(),
        )
        .unwrap();
    expect_error(status, bytes, ErrorCode::F4);
    let file = fixture.media("test.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap(), "--album", "First"]);
    fixture.ok(&["send", file.to_str().unwrap(), "--album", "Second"]);
    let saved = state::State::load(&fixture.directory.0.join("phone.json")).unwrap();
    let (status, bytes) = fixture
        .client()
        .raw(
            "POST",
            &format!("/v1/albums/{}/rename", saved.albums["First"]),
            JSON_CONTENT_TYPE,
            b"{\"newName\":\"Second\"}",
        )
        .unwrap();
    expect_error(status, bytes, ErrorCode::C5);
}

#[test]
fn redeclaring_a_deduplicated_file_is_idempotent() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("test.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap()]);
    fixture.ok(&["send", file.to_str().unwrap()]);
    let plan = transfer::load_plan(&transfer::manifest_path(
        &fixture.directory.0.join("phone.json"),
    ))
    .unwrap();
    let response: DeclareFileResponse = fixture
        .client()
        .json("POST", "/v1/files", &plan.files[0].request, 200)
        .unwrap();
    assert!(
        matches!(response,DeclareFileResponse::AlreadyReceived{receipt} if receipt.via==ReceiptVia::Dedup)
    );
    let result: FinishBatchResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/batches/{}/finish", plan.batch.batch_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!(result.received, 0);
    assert_eq!(result.deduplicated, 1);
}

#[test]
fn metadata_limits_also_bound_zero_byte_declarations() {
    let mut storage = MemoryStorage::new(u64::MAX, false);
    let request = declaration(0, state::hash(b""));
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 4096,
            total_bytes: 0,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    for _ in 0..4096 {
        let mut request = request.clone();
        request.file_id = state::uuid().unwrap();
        storage.declare_file(request).unwrap();
    }
    assert_eq!(storage.declare_file(request), Err(ErrorCode::X1.into()));
    for _ in 1..256 {
        storage
            .open_batch(OpenBatchRequest {
                batch_id: state::uuid().unwrap(),
                item_count: 0,
                total_bytes: 0,
                video_count: None,
                device_name: None,
            })
            .unwrap();
    }
    assert_eq!(
        storage.open_batch(OpenBatchRequest {
            batch_id: state::uuid().unwrap(),
            item_count: 0,
            total_bytes: 0,
            video_count: None,
            device_name: None,
        }),
        Err(ErrorCode::X1.into())
    );
}
