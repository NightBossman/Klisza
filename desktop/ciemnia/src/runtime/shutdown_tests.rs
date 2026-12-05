use super::*;
use crate::{client::Client, platform::wide, test_media::jpeg_payload};
use ciemnia_core::{discovery::NoDiscovery, protocol::*};
use std::{
    ffi::c_void,
    net::{Ipv4Addr, SocketAddrV4, TcpListener},
    time::{Duration, Instant},
};

fn run_scenario(session_shutdown: bool) {
    let root = std::env::temp_dir().join(format!(
        "ciemnia-shutdown-{}-{session_shutdown}",
        std::process::id()
    ));
    let paths = AppPaths {
        install_root: root.join("install"),
        data_root: root.join("data"),
        pictures_root: root.join("pictures"),
        one_drive_roots: vec![],
    };
    let mut runtime =
        Runtime::with_discovery(paths.clone(), Box::new(NoDiscovery), Some(0)).unwrap();
    let lifecycle_name = format!(
        "CiemniaShutdownTest.{}.{session_shutdown}",
        std::process::id()
    );
    runtime.attach_system_lifecycle(&lifecycle_name).unwrap();
    let session = runtime.server().begin_pairing(false).unwrap();
    let pairing_token = session.code.token.clone();
    let address = SocketAddrV4::new(Ipv4Addr::LOCALHOST, session.address.port());
    let pin = runtime.server().qr_fingerprint.clone();
    let mut client = Client::connect(address, &pin, "", "").unwrap();
    let paired: PairingResponse = client
        .json(
            "POST",
            "/v1/pairing",
            &PairingRequest {
                pairing_token: pairing_token.clone(),
                device_id: "00000000-0000-4000-8000-000000000001".into(),
                device_name: "Demo phone".into(),
                klisza_version: env!("CARGO_PKG_VERSION").into(),
            },
            200,
        )
        .unwrap();
    drop(client);
    let connect = |address| {
        Client::connect(
            address,
            &pin,
            "00000000-0000-4000-8000-000000000001",
            &paired.device_token,
        )
        .unwrap()
    };
    let mut client = connect(address);
    let bytes = jpeg_payload(128 * 1024);
    let batch = OpenBatchRequest {
        batch_id: "10000000-0000-4000-8000-000000000000".into(),
        item_count: 14,
        total_bytes: bytes.len() as u64,
        video_count: None,
        device_name: None,
    };
    let _: () = client.json("POST", "/v1/batches", &batch, 201).unwrap();
    let file = DeclareFileRequest {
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
    let _: DeclareFileResponse = client.json("POST", "/v1/files", &file, 200).unwrap();
    let prefix = 64 * 1024;
    client
        .suspend_content(
            &format!("/v1/files/{}/content?offset=0", file.file_id),
            &bytes[..prefix],
            bytes.len() as u64,
        )
        .unwrap();
    let save_root = runtime.config.save_root.clone();
    let part = save_root.join(format!(".ciemnia/tmp/{}.part", file.file_id));
    let end = Instant::now() + Duration::from_secs(5);
    while fs::metadata(&part).map_or(0, |meta| meta.len()) != prefix as u64 {
        assert!(Instant::now() < end);
        std::thread::sleep(Duration::from_millis(2));
    }
    runtime.refresh().unwrap();
    assert_eq!(runtime.progress.unwrap().total, 14);
    let before = fs::read(paths.data_root.join("config.toml")).unwrap();
    if session_shutdown {
        let window = unsafe {
            FindWindowW(
                wide("CiemniaLifecycleWindow").as_ptr(),
                wide(&lifecycle_name).as_ptr(),
            )
        };
        assert!(!window.is_null());
        assert_eq!(unsafe { SendMessageW(window, 0x11, 0, 0) }, 1);
        unsafe { SendMessageW(window, 0x16, 0, 0) };
        assert!(runtime.running);
        assert!(runtime.server().snapshot().unwrap().address.is_some());
        unsafe { SendMessageW(window, 0x16, 1, 0x80000000) };
        // The port is already released before WM_ENDSESSION returns.
        let rebound = TcpListener::bind(address).unwrap();
        drop(rebound);
        runtime.process().unwrap();
        runtime.exit_with(|_| panic!("Session shutdown must not prompt"));
        runtime.action(MenuAction::Pair).unwrap();
        runtime.configure(runtime.config.clone()).unwrap();
    } else {
        runtime.exit_with(|text| {
            assert_eq!(text, "Trwa odbieranie (0/14). Zakończyć?");
            false
        });
        assert!(runtime.running);
        assert!(runtime.server().snapshot().unwrap().address.is_some());
        runtime.exit_with(|_| true);
    }
    assert!(!runtime.running);
    drop(runtime);
    drop(client);
    assert_eq!(fs::read(&part).unwrap(), bytes[..prefix]);
    assert_eq!(
        fs::read(paths.data_root.join("config.toml")).unwrap(),
        before
    );
    let runtime = Runtime::with_discovery(paths.clone(), Box::new(NoDiscovery), Some(0)).unwrap();
    assert_eq!(runtime.server().qr_fingerprint, pin);
    let resumed_address = SocketAddrV4::new(
        Ipv4Addr::LOCALHOST,
        runtime.server().snapshot().unwrap().address.unwrap().port(),
    );
    let mut client = connect(resumed_address);
    let response: DeclareFileResponse = client.json("POST", "/v1/files", &file, 200).unwrap();
    assert!(matches!(response, DeclareFileResponse::Upload { offset } if offset == prefix as u64));
    assert_eq!(
        client
            .raw(
                "PUT",
                &format!("/v1/files/{}/content?offset={prefix}", file.file_id),
                FILE_CONTENT_TYPE,
                &bytes[prefix..]
            )
            .unwrap()
            .0,
        200
    );
    let committed: CommitFileResponse = client
        .json(
            "POST",
            &format!("/v1/files/{}/commit", file.file_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!(
        fs::read(save_root.join(committed.receipt.relative_path)).unwrap(),
        bytes
    );
    drop(client);
    drop(runtime);
    let log = fs::read_to_string(paths.data_root.join("logs/ciemnia.log")).unwrap();
    for secret in [&pairing_token, &paired.device_token] {
        assert!(!log.contains(secret));
    }
    assert!(log.contains("shutdown completed"));
    fs::remove_dir_all(root).unwrap();
}
#[test]
fn menu_exit_can_be_cancelled_and_confirmed_transfer_resumes_after_restart() {
    run_scenario(false);
}
#[test]
fn session_shutdown_closes_active_https_synchronously_and_preserves_resume() {
    run_scenario(true);
}

#[link(name = "user32")]
unsafe extern "system" {
    fn FindWindowW(class: *const u16, name: *const u16) -> *mut c_void;
    fn SendMessageW(window: *mut c_void, message: u32, wparam: usize, lparam: isize) -> isize;
}
