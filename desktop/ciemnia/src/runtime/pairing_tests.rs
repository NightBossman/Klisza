use super::*;
use crate::client::Client;
use ciemnia_core::{
    discovery::NoDiscovery,
    protocol::{JSON_CONTENT_TYPE, PairingRequest, PairingResponse},
};
use std::{
    net::{Ipv4Addr, SocketAddrV4},
    time::{Duration, Instant},
};

struct Fixture {
    runtime: Option<Runtime>,
    root: PathBuf,
}
impl Fixture {
    fn new() -> Self {
        let root = std::env::temp_dir().join(format!(
            "ciemnia-pairing-{}-{}",
            std::process::id(),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap()
                .as_nanos()
        ));
        fs::create_dir_all(&root).unwrap();
        let paths = AppPaths {
            install_root: root.join("install"),
            data_root: root.join("data"),
            pictures_root: root.join("pictures"),
            one_drive_roots: vec![],
        };
        let runtime = Runtime::with_discovery(paths, Box::new(NoDiscovery), Some(0)).unwrap();
        Self {
            runtime: Some(runtime),
            root,
        }
    }
    fn runtime(&mut self) -> &mut Runtime {
        self.runtime.as_mut().unwrap()
    }
    fn open(&mut self, confirmed: bool) -> (Client, String) {
        let runtime = self.runtime();
        let session = runtime.server().begin_pairing(confirmed).unwrap();
        let token = session.code.token.clone();
        let client = Client::connect(
            SocketAddrV4::new(Ipv4Addr::LOCALHOST, session.address.port()),
            &runtime.server().qr_fingerprint,
            "",
            "",
        )
        .unwrap();
        runtime.open_pairing(session).unwrap();
        assert!(runtime.pairing_open());
        (client, token)
    }
    fn wait_for(&mut self, expected: bool) {
        let end = Instant::now() + Duration::from_secs(5);
        loop {
            let runtime = self.runtime();
            runtime.refresh().unwrap();
            if runtime.pairing_open() == expected && !runtime.busy() {
                break;
            }
            assert!(
                Instant::now() < end,
                "pairing window did not reach open={expected}"
            );
            std::thread::sleep(Duration::from_millis(2));
        }
    }
}
impl Drop for Fixture {
    fn drop(&mut self) {
        self.runtime.take();
        fs::remove_dir_all(&self.root).unwrap();
    }
}

#[test]
#[ignore = "requires the reference phone on the same Wi-Fi network"]
fn receive_reference_batch() {
    let root = PathBuf::from(
        std::env::var_os("KLISZA_T7_RECEIVER_DIR").expect("Set an unused absolute directory"),
    );
    assert!(root.is_absolute());
    fs::create_dir(&root).expect("Use a new directory for the reference transfer");
    let paths = AppPaths {
        install_root: root.join("install"),
        data_root: root.join("data"),
        pictures_root: root.join("pictures"),
        one_drive_roots: vec![],
    };
    let mut runtime = Runtime::new(paths).unwrap();
    let session = runtime.server().begin_pairing(false).unwrap();
    let addresses = local_addresses().unwrap();
    assert!(!addresses.is_empty(), "Ciemnia needs a local IPv4 address");
    let uri = pairing_uri(
        &server_config().unwrap().name,
        &addresses,
        session.address.port(),
        &session.code.token,
        &runtime.server().qr_fingerprint,
    );
    let uri_path = root.join("pairing-uri.txt");
    fs::write(&uri_path, uri).unwrap();
    let deadline = Instant::now() + Duration::from_secs(300);
    let stop = root.join("done");
    while !stop.exists() && Instant::now() < deadline {
        runtime.process().unwrap();
        std::thread::sleep(Duration::from_millis(100));
    }
    fs::remove_file(uri_path).unwrap();
    assert!(stop.exists(), "Timed out waiting for the reference batch");
    assert!(
        fs::metadata(root.join("data/receipts.jsonl"))
            .is_ok_and(|receipt_log| receipt_log.len() > 0),
        "The reference transfer did not record a receipt"
    );
}

fn request(token: String) -> PairingRequest {
    PairingRequest {
        pairing_token: token,
        device_id: "00000000-0000-4000-8000-000000000001".into(),
        device_name: "Demo phone".into(),
        klisza_version: env!("CARGO_PKG_VERSION").into(),
    }
}

#[test]
fn https_pairing_batch_receipts_and_preflight_rejections_reach_notification_mailbox() {
    use crate::test_media as media;
    use ciemnia_core::protocol::*;
    let mut fixture = Fixture::new();
    let (mut pairing, token) = fixture.open(false);
    let paired: PairingResponse = pairing
        .json("POST", "/v1/pairing", &request(token), 200)
        .unwrap();
    let notifications = fixture.runtime().events.take().notifications;
    assert_eq!(
        notifications.front().unwrap().text,
        "Sparowano z Demo phone"
    );
    let snapshot = fixture.runtime().server().snapshot().unwrap();
    let address = SocketAddrV4::new(Ipv4Addr::LOCALHOST, snapshot.address.unwrap().port());
    let pin = fixture.runtime().server().qr_fingerprint.clone();
    let connect = || {
        Client::connect(
            address,
            &pin,
            "00000000-0000-4000-8000-000000000001",
            &paired.device_token,
        )
        .unwrap()
    };
    let mut client = connect();
    let batch = OpenBatchRequest {
        batch_id: "10000000-0000-4000-8000-000000000000".into(),
        item_count: 4,
        total_bytes: 512,
        video_count: Some(0),
        device_name: Some("POCO X3 Pro".into()),
    };
    let retry = OpenBatchRequest {
        video_count: None,
        device_name: None,
        ..batch.clone()
    };
    for attempt in [&batch, &retry] {
        assert_eq!(
            client
                .raw(
                    "POST",
                    "/v1/batches",
                    JSON_CONTENT_TYPE,
                    &serde_json::to_vec(attempt).unwrap()
                )
                .unwrap()
                .0,
            201
        );
    }
    assert_eq!(
        fixture.runtime().server().snapshot().unwrap().device_name,
        Some("POCO X3 Pro".into())
    );
    let bytes = media::jpeg_payload(128);
    let first = DeclareFileRequest {
        file_id: "20000000-0000-4000-8000-000000000000".into(),
        batch_id: batch.batch_id.clone(),
        sha256: ring::digest::digest(&ring::digest::SHA256, &bytes)
            .as_ref()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect(),
        size: bytes.len() as u64,
        file_name: "demo.jpg".into(),
        mime_type: "image/jpeg".into(),
        mtime_ms: 1700000000000,
        taken_local_date: "2026-10-11".into(),
        album: Album {
            album_id: "30000000-0000-4000-8000-000000000000".into(),
            name: "Demo".into(),
        },
    };
    let response: DeclareFileResponse = client.json("POST", "/v1/files", &first, 200).unwrap();
    assert!(matches!(response, DeclareFileResponse::Upload { .. }));
    assert_eq!(
        client
            .raw(
                "PUT",
                &format!("/v1/files/{}/content?offset=0", first.file_id),
                FILE_CONTENT_TYPE,
                &bytes
            )
            .unwrap()
            .0,
        200
    );
    let _: CommitFileResponse = client
        .json(
            "POST",
            &format!("/v1/files/{}/commit", first.file_id),
            &(),
            200,
        )
        .unwrap();
    let mut duplicate = first.clone();
    duplicate.file_id = "40000000-0000-4000-8000-000000000000".into();
    let response: DeclareFileResponse = client.json("POST", "/v1/files", &duplicate, 200).unwrap();
    assert!(matches!(
        response,
        DeclareFileResponse::AlreadyReceived { .. }
    ));
    for (id, code) in [
        ("50000000-0000-4000-8000-000000000000", ErrorCode::F3),
        ("60000000-0000-4000-8000-000000000000", ErrorCode::F4),
    ] {
        let mut rejected = first.clone();
        rejected.file_id = id.into();
        if code == ErrorCode::F3 {
            rejected.file_name = "demo.exe".into();
        } else {
            rejected.size = fixture.runtime().config.max_file_bytes + 1;
        }
        for _ in 0..2 {
            let mut client = connect();
            let (status, body) = client
                .raw(
                    "POST",
                    "/v1/files",
                    JSON_CONTENT_TYPE,
                    &serde_json::to_vec(&rejected).unwrap(),
                )
                .unwrap();
            assert!(status >= 400);
            let error: ErrorResponse = serde_json::from_slice(&body).unwrap();
            assert_eq!(error.error.code, code);
        }
    }
    let result: FinishBatchResponse = client
        .json(
            "POST",
            &format!("/v1/batches/{}/finish", batch.batch_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!((result.received, result.deduplicated), (1, 1));
    let notifications = fixture.runtime().events.take().notifications;
    assert_eq!(notifications.len(), 1);
    assert_eq!(
        notifications[0].text,
        "Odebrano 1 obraz (128 B)\n1 duplikat pominięto · 1 plik odrzucono (F3) · 1 plik odrzucono (F4)"
    );
    assert!(
        matches!(&notifications[0].action, NotificationAction::Folder(folder) if folder.is_dir())
    );
    let log = fs::read_to_string(fixture.root.join("data/logs/ciemnia.log")).unwrap();
    for required in [
        "size=128",
        "demo.jpg",
        "via=UPLOAD",
        "via=DEDUP",
        "code=E-F3",
        "code=E-F4",
        "device renamed",
        &first.batch_id,
        &first.file_id,
    ] {
        assert!(log.contains(required), "missing {required}");
    }
    assert!(!log.contains(&paired.device_token));
    assert!(!log.contains("ciemnia://"));
    assert!(!log.contains("PRIVATE KEY"));
}

#[test]
fn successful_https_pairing_closes_qr_and_replacement_requires_confirmation() {
    let mut fixture = Fixture::new();
    let (mut client, token) = fixture.open(false);
    let _: PairingResponse = client
        .json("POST", "/v1/pairing", &request(token), 200)
        .unwrap();
    fixture.wait_for(false);
    assert!(fixture.runtime().server().begin_pairing(false).is_err());
    assert!(!fixture.runtime().pairing_open());
    let (_client, _token) = fixture.open(true);
    fixture.runtime().cancel_pairing();
    fixture.wait_for(false);
    let state = fixture.runtime().server().snapshot().unwrap();
    assert!(!state.pairing_open);
    assert_eq!(state.device_name.as_deref(), Some("Demo phone"));
}

#[test]
fn fifth_wrong_https_token_closes_qr_and_listener() {
    let mut fixture = Fixture::new();
    let (client, _) = fixture.open(false);
    drop(client);
    let snapshot = fixture.runtime().server().snapshot().unwrap();
    let address = SocketAddrV4::new(Ipv4Addr::LOCALHOST, snapshot.address.unwrap().port());
    for attempt in 1..=5 {
        let mut client =
            Client::connect(address, &fixture.runtime().server().qr_fingerprint, "", "").unwrap();
        let (status, _) = client.raw("POST", "/v1/pairing", JSON_CONTENT_TYPE,
            br#"{"pairingToken":"wrong","deviceId":"00000000-0000-4000-8000-000000000001","deviceName":"Demo","kliszaVersion":"0.2.0"}"#).unwrap();
        assert_eq!(status, 401);
        fixture.runtime().refresh().unwrap();
        if attempt < 5 {
            assert!(fixture.runtime().pairing_open());
        }
    }
    fixture.wait_for(false);
    let state = fixture.runtime().server().snapshot().unwrap();
    assert!(!state.pairing_open);
    assert!(state.address.is_none());
}

#[test]
fn cancel_reopen_and_debug_logging_follow_the_window_lifetime() {
    let mut fixture = Fixture::new();
    fixture.runtime().action(MenuAction::Pair).unwrap();
    fixture.wait_for(true);
    fixture.runtime().action(MenuAction::Pair).unwrap();
    assert!(!fixture.runtime().busy());
    fixture.runtime().cancel_pairing();
    fixture.wait_for(false);
    assert!(!fixture.runtime().server().snapshot().unwrap().pairing_open);
    let log = fixture.root.join("data/logs/ciemnia.log");
    assert!(!fs::read_to_string(&log).unwrap().contains("ciemnia://"));
    let runtime = fixture.runtime();
    runtime.debug_pairing_uri = true;
    // The cancel reply can arrive before the UI drains its close event.
    runtime.events.emit(ServerEvent::PairingClosed);
    runtime.action(MenuAction::Pair).unwrap();
    assert!(runtime.server().snapshot().unwrap().pairing_open);
    fixture.wait_for(true);
    assert_eq!(
        fs::read_to_string(fixture.root.join("data/pairing-debug.txt"))
            .unwrap_or_default()
            .contains("ciemnia://"),
        cfg!(debug_assertions)
    );
    assert!(!fs::read_to_string(log).unwrap().contains("ciemnia://"));
    assert!(!debug_pairing_requested(std::iter::empty()));
    assert_eq!(
        debug_pairing_requested(["--debug-pairing-uri".into()].into_iter()),
        cfg!(debug_assertions)
    );
}
