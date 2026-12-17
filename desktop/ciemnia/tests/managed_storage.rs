#![cfg(windows)]
use ciemnia::{app_data::*, managed_storage::ManagedStorage};
use ciemnia_core::{config::Config, protocol::*, server::*};
use std::{
    fs,
    path::PathBuf,
    sync::{
        Arc, Mutex,
        atomic::{AtomicU64, Ordering},
    },
    time::{Duration, Instant},
};

#[path = "../../../tools/demo-media/fixtures/protocol_payload.rs"]
mod media;

#[derive(Default)]
struct Events(Mutex<Vec<ServerEvent>>);
impl EventSink for Events {
    fn emit(&self, event: ServerEvent) {
        self.0.lock().unwrap().push(event);
    }
}

struct Directory(PathBuf);
impl Directory {
    fn new() -> Self {
        static NEXT: AtomicU64 = AtomicU64::new(0);
        let root = std::env::temp_dir().join(format!(
            "ciemnia-managed-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&root).unwrap();
        Self(root)
    }
    fn data(&self) -> AppData {
        AppData::open(AppPaths {
            install_root: self.0.join("install"),
            data_root: self.0.join("data"),
            pictures_root: self.0.join("Pictures"),
            one_drive_roots: vec![],
        })
        .unwrap()
    }
    fn storage(&self, events: Arc<Events>) -> ManagedStorage {
        let data = self.data();
        ManagedStorage::new(
            data.paths.data_root,
            data.loaded_config.config,
            data.config_store,
            events,
        )
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

fn response<T>(mut pending: PendingResponse<T>) -> T {
    let end = Instant::now() + Duration::from_secs(5);
    loop {
        if let Some(value) = pending.try_take().unwrap() {
            return value;
        }
        assert!(Instant::now() < end);
        std::thread::sleep(Duration::from_millis(1));
    }
}

#[test]
fn streaming_progress_is_bounded_and_completion_is_reported_immediately() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let mut storage = dir.storage(events.clone());
    let bytes = media::jpeg_payload(256 * 1024);
    let request = DeclareFileRequest {
        file_id: "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa".into(),
        batch_id: "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb".into(),
        album: Album {
            album_id: "cccccccc-cccc-4ccc-8ccc-cccccccccccc".into(),
            name: "Test".into(),
        },
        file_name: "demo.jpg".into(),
        mime_type: "image/jpeg".into(),
        sha256: ring::digest::digest(&ring::digest::SHA256, &bytes)
            .as_ref()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect(),
        size: bytes.len() as u64,
        mtime_ms: 0,
        taken_local_date: "2026-10-12".into(),
    };
    let start = Instant::now();
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 1,
            total_bytes: request.size,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    storage.declare_file(request.clone()).unwrap();
    storage.begin_chunk(&request.file_id, 0).unwrap();
    for bytes in bytes.chunks(1024) {
        storage.write_chunk(&request.file_id, bytes).unwrap();
    }
    storage.end_chunk(&request.file_id).unwrap();
    storage.commit_file(&request.file_id).unwrap();
    let elapsed = start.elapsed();
    let events = events.0.lock().unwrap();
    let progress = events
        .iter()
        .filter(|event| matches!(event, ServerEvent::TransferProgress { .. }))
        .count();
    assert!(progress <= (elapsed.as_millis() / 100) as usize + 3);
    assert_eq!(
        events
            .iter()
            .filter(|event| matches!(event, ServerEvent::SaveRootAvailable(_)))
            .count(),
        1
    );
    assert!(matches!(
        events.last(),
        Some(ServerEvent::TransferProgress {
            received: 1,
            total: 1,
            ..
        })
    ));
}

#[test]
fn progress_recovers_thousands_of_receipts_without_retaining_completed_identifiers() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let mut storage = dir.storage(events.clone());
    let request = DeclareFileRequest {
        file_id: "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa".into(),
        batch_id: "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb".into(),
        sha256: "12a2e0a5f3d8303ca88e469c07bc06215dd9ac610ec838c15c639f4c88e44dc2".into(),
        size: 1024,
        file_name: "demo.jpg".into(),
        mime_type: "image/jpeg".into(),
        mtime_ms: 1700000000000,
        taken_local_date: "2026-10-10".into(),
        album: Album {
            album_id: "cccccccc-cccc-4ccc-8ccc-cccccccccccc".into(),
            name: "Demo".into(),
        },
    };
    let batch = OpenBatchRequest {
        batch_id: request.batch_id.clone(),
        item_count: 4100,
        total_bytes: 4100 * 1024,
        video_count: None,
        device_name: None,
    };
    storage.open_batch(batch.clone()).unwrap();
    storage.declare_file(request.clone()).unwrap();
    storage.begin_chunk(&request.file_id, 0).unwrap();
    storage
        .write_chunk(&request.file_id, &media::jpeg_payload(1024))
        .unwrap();
    storage.commit_file(&request.file_id).unwrap();
    drop(storage);
    let path = dir.0.join("data/receipts.jsonl");
    let first = fs::read_to_string(&path).unwrap();
    let mut history = first.clone();
    for index in 1..4097 {
        history.push_str(
            &first
                .replace(
                    &request.file_id,
                    &format!("{index:08x}-aaaa-4aaa-8aaa-aaaaaaaaaaaa"),
                )
                .replace("\"via\":\"UPLOAD\"", "\"via\":\"DEDUP\""),
        );
    }
    fs::write(path, history).unwrap();
    let mut storage = dir.storage(events.clone());
    storage.open_batch(batch).unwrap();
    storage.declare_file(request.clone()).unwrap();
    let mut next = request.clone();
    next.file_id = "dddddddd-dddd-4ddd-8ddd-dddddddddddd".into();
    assert!(matches!(
        storage.declare_file(next.clone()).unwrap(),
        DeclareFileResponse::AlreadyReceived { .. }
    ));
    storage.declare_file(next).unwrap();
    let events = events.0.lock().unwrap();
    assert!(events.iter().any(|event| matches!(
        event,
        ServerEvent::TransferProgress {
            received: 4097,
            total: 4100,
            ..
        }
    )));
    assert!(matches!(
        events.last(),
        Some(ServerEvent::TransferProgress {
            received: 4098,
            total: 4100,
            ..
        })
    ));
}

#[test]
fn live_settings_persist_restart_and_respect_listener_conditions() {
    let dir = Directory::new();
    let data = dir.data();
    let events = Arc::new(Events::default());
    let storage = dir.storage(events.clone());
    let server = ServerHandle::spawn(
        ServerConfig {
            preferred_port: 0,
            ..Default::default()
        },
        Box::new(data.secrets),
        Box::new(storage),
        events.clone(),
    )
    .unwrap();
    assert!(
        response(server.request_snapshot().unwrap())
            .address
            .is_none()
    );
    let _session = response(server.request_pairing(false).unwrap()).unwrap();
    assert!(
        response(server.request_snapshot().unwrap())
            .address
            .is_some()
    );
    let mut config = dir.data().loaded_config.config;
    config.receiving = false;
    config.save_root = dir.0.join("Other");
    config.subfolder_layout = SubfolderLayout::None;
    config.max_file_bytes = 16 << 30;
    response(server.request_configure(config.clone()).unwrap()).unwrap();
    let snapshot = response(server.request_snapshot().unwrap());
    assert!(!snapshot.receiving);
    assert!(snapshot.address.is_none());
    assert_eq!(dir.data().loaded_config.config, config);
    config.receiving = true;
    response(server.request_configure(config.clone()).unwrap()).unwrap();
    assert!(
        response(server.request_snapshot().unwrap())
            .address
            .is_some()
    );
    response(server.request_cancel_pairing().unwrap()).unwrap();
    assert!(
        response(server.request_snapshot().unwrap())
            .address
            .is_none()
    );
    drop(server);
    assert_eq!(dir.data().loaded_config.config, config);
}

#[test]
fn failed_config_write_rolls_back_destination_and_settings() {
    let dir = Directory::new();
    let mut storage = dir.storage(Arc::new(Events::default()));
    let old = dir.data().loaded_config.config;
    fs::create_dir(dir.0.join("data/config.toml.new")).unwrap();
    let new = Config {
        save_root: dir.0.join("Other"),
        subfolder_layout: SubfolderLayout::None,
        ..old.clone()
    };
    assert!(storage.configure(&new).is_err());
    assert_eq!(
        storage.status().unwrap().subfolder_layout,
        old.subfolder_layout
    );
    assert_eq!(dir.data().loaded_config.config, old);
}

#[test]
fn unavailable_save_root_keeps_controller_usable_and_can_be_replaced() {
    let dir = Directory::new();
    let data = dir.data();
    let mut config = data.loaded_config.config;
    let file = dir.0.join("not-a-folder");
    fs::write(&file, b"synthetic").unwrap();
    config.save_root = file;
    data.config_store.save(&config).unwrap();
    let events = Arc::new(Events::default());
    let mut storage = dir.storage(events.clone());
    assert!(storage.status().is_err());
    config.receiving = false;
    storage.configure(&config).unwrap();
    config.save_root = dir.0.join("Recovered");
    storage.configure(&config).unwrap();
    assert!(storage.status().is_ok());
    let events = events.0.lock().unwrap();
    assert!(events.contains(&ServerEvent::SaveRootAvailable(false)));
    assert!(events.contains(&ServerEvent::SaveRootAvailable(true)));
}

#[test]
fn unavailable_save_root_recovers_automatically_after_cooldown() {
    let dir = Directory::new();
    let data = dir.data();
    let mut config = data.loaded_config.config;
    let target = dir.0.join("removable-root");
    fs::write(&target, b"synthetic").unwrap();
    config.save_root = target.clone();
    data.config_store.save(&config).unwrap();
    let events = Arc::new(Events::default());
    let mut storage = dir.storage(events.clone());
    assert!(storage.status().is_err());
    fs::remove_file(&target).unwrap();
    // Respect the open-retry cooldown before the next status call reopens DiskStorage.
    assert!(storage.status().is_err());
    std::thread::sleep(Duration::from_millis(2100));
    assert!(storage.status().is_ok());
    assert!(target.is_dir());
    let events = events.0.lock().unwrap();
    assert!(events.contains(&ServerEvent::SaveRootAvailable(false)));
    assert!(events.contains(&ServerEvent::SaveRootAvailable(true)));
}

#[test]
fn progress_counts_receipts_once_and_settings_leave_declared_files_in_old_root() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let mut storage = dir.storage(events.clone());
    let payload = media::jpeg_payload(1024);
    let request = DeclareFileRequest {
        file_id: "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa".into(),
        batch_id: "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb".into(),
        sha256: "12a2e0a5f3d8303ca88e469c07bc06215dd9ac610ec838c15c639f4c88e44dc2".into(),
        size: payload.len() as u64,
        file_name: "demo.jpg".into(),
        mime_type: "image/jpeg".into(),
        mtime_ms: 1700000000000,
        taken_local_date: "2026-10-10".into(),
        album: Album {
            album_id: "cccccccc-cccc-4ccc-8ccc-cccccccccccc".into(),
            name: "Demo".into(),
        },
    };
    storage
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 1,
            total_bytes: 1024,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    storage.declare_file(request.clone()).unwrap();
    let mut config = dir.data().loaded_config.config;
    let old = config.save_root.clone();
    config.save_root = dir.0.join("Other");
    config.subfolder_layout = SubfolderLayout::None;
    storage.configure(&config).unwrap();
    storage.begin_chunk(&request.file_id, 0).unwrap();
    storage.write_chunk(&request.file_id, &payload).unwrap();
    let result = storage.commit_file(&request.file_id).unwrap();
    storage.commit_file(&request.file_id).unwrap();
    assert!(old.join(&result.receipt.relative_path).is_file());
    assert!(
        !config
            .save_root
            .join(&result.receipt.relative_path)
            .exists()
    );
    let finish = storage.finish_batch(&request.batch_id).unwrap();
    assert_eq!(finish.received, 1);
    let events = events.0.lock().unwrap();
    assert!(events.iter().any(|e| matches!(
        e,
        ServerEvent::TransferProgress {
            received: 1,
            total: 1,
            ..
        }
    )));
    assert!(matches!(events.last(), Some(ServerEvent::TransferIdle)));
}
