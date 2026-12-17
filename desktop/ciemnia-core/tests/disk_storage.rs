mod storage_support;
use ciemnia_core::{protocol::*, server::*, storage::*};
use std::{
    fs,
    sync::{Arc, atomic::Ordering},
    time::{Duration, SystemTime},
};
use storage_support::*;

fn storage(dir: &Directory, disk: TestDisk) -> DiskStorage {
    DiskStorage::open(
        &dir.0,
        &dir.0.join("state"),
        Box::new(disk),
        Arc::new(Events::default()),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap()
}

fn open(store: &mut DiskStorage, request: &DeclareFileRequest) {
    store
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 10,
            total_bytes: 10_000_000,
            video_count: None,
            device_name: None,
        })
        .unwrap();
}

#[test]
fn date_layouts_publish_and_find_receipts_after_restart_with_canonical_roots() {
    for (layout, relative) in [
        (SubfolderLayout::YearMonth, "2026/10/photo.jpg"),
        (SubfolderLayout::YearMonthDay, "2026/10/09/photo.jpg"),
    ] {
        let dir = Directory::new();
        let root = fs::canonicalize(&dir.0).unwrap();
        let state = dir.0.join("state");
        let new_store = || {
            DiskStorage::open(
                &root,
                &state,
                Box::new(TestDisk::default()),
                Arc::new(Events::default()),
                layout,
                DuplicateStrategy::Copy,
                1 << 32,
            )
            .unwrap()
        };
        let mut store = new_store();
        let bytes = media::jpeg_payload(128);
        let r = request(1, &bytes);
        let receipt = upload(&mut store, &r, &bytes);
        assert_eq!(receipt.relative_path, relative);
        let target = root.join(relative);
        #[cfg(windows)]
        {
            assert!(root.as_os_str().to_string_lossy().starts_with(r"\\?\"));
            assert!(!target.as_os_str().to_string_lossy().contains('/'));
            let shown = store.status().unwrap().save_root_display;
            assert_eq!(format!(r"\\?\{shown}"), root.as_os_str().to_string_lossy());
        }
        assert_eq!(fs::read(&target).unwrap(), bytes);
        drop(store);
        let mut store = new_store();
        assert_eq!(store.commit_file(&r.file_id).unwrap().receipt, receipt);
        let query = store
            .query_receipts(QueryReceiptsRequest {
                sha256: vec![r.sha256.clone()],
                check_presence: true,
            })
            .unwrap();
        assert!(query.items[0].present);
        let next = request(2, &bytes);
        assert!(matches!(
            store.declare_file(next).unwrap(),
            DeclareFileResponse::AlreadyReceived { .. }
        ));
    }
}

#[test]
fn sessions_evict_idle_files_without_exceeding_two_active_writers() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let requests: Vec<_> = (1..=4).map(|number| request(number, &bytes)).collect();
    open(&mut store, &requests[0]);
    for r in &requests {
        store.declare_file(r.clone()).unwrap();
    }
    store.begin_chunk(&requests[0].file_id, 0).unwrap();
    store.begin_chunk(&requests[1].file_id, 0).unwrap();
    assert_eq!(
        store.begin_chunk(&requests[2].file_id, 0),
        Err(ErrorCode::X1.into())
    );
    store
        .write_chunk(&requests[0].file_id, &bytes[..64])
        .unwrap();
    store.end_chunk(&requests[0].file_id).unwrap();
    store.begin_chunk(&requests[2].file_id, 0).unwrap();
    store.cancel_file(&requests[1].file_id).unwrap();
    store.begin_chunk(&requests[3].file_id, 0).unwrap();
    assert_eq!(
        store.write_chunk(&requests[3].file_id, b"MZ invalid media"),
        Err(ErrorCode::F3.into())
    );
    store.begin_chunk(&requests[0].file_id, 64).unwrap();
    store
        .write_chunk(&requests[0].file_id, &bytes[64..])
        .unwrap();
    assert_eq!(
        store.commit_file(&requests[0].file_id).unwrap().receipt.via,
        ReceiptVia::Upload
    );
    store.write_chunk(&requests[2].file_id, &bytes).unwrap();
    assert_eq!(
        store.commit_file(&requests[2].file_id).unwrap().receipt.via,
        ReceiptVia::Dedup
    );
}

#[cfg(windows)]
#[test]
fn consecutive_requests_reuse_the_native_handle_until_session_close() {
    use std::os::windows::fs::OpenOptionsExt;
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.begin_chunk(&r.file_id, 0).unwrap();
    let part = dir.0.join(format!(".ciemnia/tmp/{}.part", r.file_id));
    assert!(
        fs::OpenOptions::new()
            .read(true)
            .share_mode(0)
            .open(&part)
            .is_err()
    );
    store.write_chunk(&r.file_id, &bytes[..73]).unwrap();
    store.end_chunk(&r.file_id).unwrap();
    assert_eq!(fs::read(&part).unwrap(), bytes[..73]);
    assert!(
        fs::OpenOptions::new()
            .read(true)
            .share_mode(0)
            .open(&part)
            .is_err()
    );
    let moved = part.with_extension("held");
    fs::rename(&part, &moved).unwrap();
    store.begin_chunk(&r.file_id, 73).unwrap();
    store.write_chunk(&r.file_id, &bytes[73..]).unwrap();
    store.end_chunk(&r.file_id).unwrap();
    store.close_session(&r.file_id).unwrap();
    drop(
        fs::OpenOptions::new()
            .read(true)
            .share_mode(0)
            .open(&moved)
            .unwrap(),
    );
    fs::rename(&moved, &part).unwrap();
    let receipt = store.commit_file(&r.file_id).unwrap().receipt;
    assert_eq!(fs::read(dir.0.join(receipt.relative_path)).unwrap(), bytes);
}

#[cfg(windows)]
#[test]
fn every_session_close_drains_bytes_and_releases_the_native_handle() {
    use std::os::windows::fs::OpenOptionsExt;
    for action in [
        "close",
        "all",
        "destination",
        "rename",
        "drop",
        "commit",
        "cancel",
        "signature",
        "evict",
        "oversize",
    ] {
        let dir = Directory::new();
        let mut store = storage(&dir, TestDisk::default());
        let bytes = media::jpeg_payload(2 * 1024 * 1024 + 211);
        let r = request(1, &bytes);
        open(&mut store, &r);
        store.declare_file(r.clone()).unwrap();
        let part = dir.0.join(format!(".ciemnia/tmp/{}.part", r.file_id));
        let held = dir.0.join("handle-check.part");
        fs::hard_link(&part, &held).unwrap();
        store.begin_chunk(&r.file_id, 0).unwrap();
        let prefix = match action {
            "commit" => bytes.len(),
            "signature" => 0,
            _ => 1280 * 1024,
        };
        store.write_chunk(&r.file_id, &bytes[..prefix]).unwrap();
        if action == "evict" {
            store.end_chunk(&r.file_id).unwrap();
        }
        match action {
            "close" => store.close_session(&r.file_id).unwrap(),
            "all" => store.close_sessions().unwrap(),
            "destination" => {
                let other = dir.0.join("other");
                fs::create_dir(&other).unwrap();
                store
                    .set_destination(&other, SubfolderLayout::ByAlbum, DuplicateStrategy::Copy)
                    .unwrap();
            }
            "rename" => {
                store
                    .rename_album(
                        &r.album.album_id,
                        RenameAlbumRequest {
                            new_name: "Nowy".into(),
                        },
                    )
                    .unwrap();
            }
            "drop" => {
                drop(store);
                store = storage(&dir, TestDisk::default());
            }
            "commit" => {
                assert_eq!(
                    store.commit_file(&r.file_id).unwrap().receipt.sha256,
                    r.sha256
                );
            }
            "cancel" => store.cancel_file(&r.file_id).unwrap(),
            "signature" => {
                assert_eq!(
                    store.write_chunk(&r.file_id, b"MZ invalid media"),
                    Err(ErrorCode::F3.into())
                );
            }
            "oversize" => {
                assert_eq!(
                    store.write_chunk(&r.file_id, &bytes),
                    Err(ErrorCode::F4.into())
                );
            }
            "evict" => {
                for number in 2..=3 {
                    let next = request(number, &bytes);
                    store.declare_file(next.clone()).unwrap();
                    store.begin_chunk(&next.file_id, 0).unwrap();
                }
            }
            _ => unreachable!(),
        }
        drop(
            fs::OpenOptions::new()
                .read(true)
                .share_mode(0)
                .open(&held)
                .unwrap_or_else(|error| panic!("{action}: {error}")),
        );
        assert_eq!(fs::read(&held).unwrap(), bytes[..prefix], "{action}");
        if !matches!(action, "commit" | "cancel" | "signature") {
            assert_eq!(
                store.declare_file(r.clone()).unwrap(),
                DeclareFileResponse::Upload {
                    offset: prefix as u64
                }
            );
            store.close_sessions().unwrap();
            store.begin_chunk(&r.file_id, prefix as u64).unwrap();
            store.write_chunk(&r.file_id, &bytes[prefix..]).unwrap();
            assert_eq!(
                store.commit_file(&r.file_id).unwrap().receipt.sha256,
                r.sha256
            );
        }
    }
}

#[cfg(windows)]
#[test]
fn failed_buffer_flush_recovers_the_real_prefix_and_hash_after_a_native_lock() {
    locked_write_recovers_prefix(0, 65576, 65536);
}

#[cfg(windows)]
#[test]
fn failed_full_frame_resumes_the_real_prefix_and_hash() {
    locked_write_recovers_prefix(128 * 1024, 64 * 1024 + 1024 * 1024, 64 * 1024);
}

#[cfg(windows)]
#[test]
fn later_full_frame_failure_preserves_all_preceding_frames() {
    locked_write_recovers_prefix(
        64 * 1024 + 1024 * 1024,
        64 * 1024 + 2 * 1024 * 1024,
        64 * 1024 + 1024 * 1024,
    );
}

#[cfg(windows)]
fn locked_write_recovers_prefix(lock_offset: u32, write_end: usize, prefix: usize) {
    use std::{ffi::c_void, os::windows::io::AsRawHandle};
    #[repr(C)]
    #[derive(Default)]
    struct Overlapped {
        internal: usize,
        internal_high: usize,
        offset: u32,
        offset_high: u32,
        event: usize,
    }
    #[link(name = "kernel32")]
    unsafe extern "system" {
        fn LockFileEx(
            file: *mut c_void,
            flags: u32,
            reserved: u32,
            low: u32,
            high: u32,
            overlapped: *mut Overlapped,
        ) -> i32;
        fn UnlockFileEx(
            file: *mut c_void,
            reserved: u32,
            low: u32,
            high: u32,
            overlapped: *mut Overlapped,
        ) -> i32;
    }
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(3 * 1024 * 1024 + 211);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.begin_chunk(&r.file_id, 0).unwrap();
    store.write_chunk(&r.file_id, &bytes[..65536]).unwrap();
    let part = dir.0.join(format!(".ciemnia/tmp/{}.part", r.file_id));
    let lock = fs::OpenOptions::new()
        .read(true)
        .write(true)
        .open(&part)
        .unwrap();
    let mut overlapped = Overlapped {
        offset: lock_offset,
        ..Overlapped::default()
    };
    assert_ne!(
        unsafe { LockFileEx(lock.as_raw_handle(), 3, 0, u32::MAX, 0, &mut overlapped) },
        0
    );
    store
        .write_chunk(&r.file_id, &bytes[65536..write_end])
        .unwrap();
    assert!(store.end_chunk(&r.file_id).is_err());
    assert_eq!(
        fs::File::open(&part).unwrap().metadata().unwrap().len(),
        prefix as u64
    );
    if lock_offset == 0 {
        assert!(store.begin_chunk(&r.file_id, prefix as u64).is_err());
    }
    assert_ne!(
        unsafe { UnlockFileEx(lock.as_raw_handle(), 0, u32::MAX, 0, &mut overlapped) },
        0
    );
    drop(lock);
    assert_eq!(fs::read(&part).unwrap(), bytes[..prefix]);
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload {
            offset: prefix as u64
        }
    );
    store.begin_chunk(&r.file_id, prefix as u64).unwrap();
    store.write_chunk(&r.file_id, &bytes[prefix..]).unwrap();
    store.end_chunk(&r.file_id).unwrap();
    let receipt = store.commit_file(&r.file_id).unwrap().receipt;
    assert_eq!(receipt.sha256, r.sha256);
    assert_eq!(fs::read(dir.0.join(receipt.relative_path)).unwrap(), bytes);
}

fn upload(store: &mut DiskStorage, request: &DeclareFileRequest, bytes: &[u8]) -> Receipt {
    open(store, request);
    match store.declare_file(request.clone()).unwrap() {
        DeclareFileResponse::Upload { offset: 0 } => (),
        DeclareFileResponse::AlreadyReceived { receipt }
        | DeclareFileResponse::CopiedOnPc { receipt } => return receipt,
        other => panic!("unexpected response: {other:?}"),
    }
    store.begin_chunk(&request.file_id, 0).unwrap();
    for chunk in bytes.chunks(37) {
        store.write_chunk(&request.file_id, chunk).unwrap();
    }
    store.commit_file(&request.file_id).unwrap().receipt
}

#[test]
fn dropping_an_active_request_drains_queued_bytes_and_resumes_the_real_hash() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(2 * 1024 * 1024);
    let r = request(1, &bytes);
    let prefix = 1280 * 1024;
    let mut store = storage(&dir, TestDisk::default());
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.begin_chunk(&r.file_id, 0).unwrap();
    for frame in bytes[..prefix].chunks(32 * 1024) {
        store.write_chunk(&r.file_id, frame).unwrap();
    }
    drop(store);
    let part = dir.0.join(format!(".ciemnia/tmp/{}.part", r.file_id));
    assert_eq!(fs::read(&part).unwrap(), bytes[..prefix]);
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload {
            offset: prefix as u64
        }
    );
    store.begin_chunk(&r.file_id, prefix as u64).unwrap();
    for frame in bytes[prefix..].chunks(32 * 1024) {
        store.write_chunk(&r.file_id, frame).unwrap();
    }
    store.end_chunk(&r.file_id).unwrap();
    let receipt = store.commit_file(&r.file_id).unwrap().receipt;
    assert_eq!(fs::read(dir.0.join(receipt.relative_path)).unwrap(), bytes);
}

#[test]
fn cancelled_file_failures_still_count_once_after_restart() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let create = || {
        DiskStorage::open(
            &dir.0,
            &dir.0.join("state"),
            Box::new(TestDisk::default()),
            events.clone(),
            SubfolderLayout::ByAlbum,
            DuplicateStrategy::Copy,
            1 << 32,
        )
        .unwrap()
    };
    let bad = request(1, &[0; 128]);
    let mut store = create();
    open(&mut store, &bad);
    store.declare_file(bad.clone()).unwrap();
    assert_eq!(
        store.write_chunk(&bad.file_id, &[0; 128]),
        Err(ErrorCode::F3.into())
    );
    store.cancel_file(&bad.file_id).unwrap();
    store.cancel_file(&bad.file_id).unwrap();
    drop(store);
    let mut store = create();
    let result = store.finish_batch(&bad.batch_id).unwrap();
    assert!(result.failed.is_empty());
    assert!(
        matches!(events.0.lock().unwrap().last(), Some(ServerEvent::BatchFinished { rejected, .. }) if rejected == &vec![(ErrorCode::F3, 1)])
    );
    let bytes = media::jpeg_payload(128);
    let bad_hash = request(2, &[0; 128]);
    open(&mut store, &bad_hash);
    store.declare_file(bad_hash.clone()).unwrap();
    store.write_chunk(&bad_hash.file_id, &bytes).unwrap();
    assert_eq!(
        store.commit_file(&bad_hash.file_id),
        Err(ErrorCode::F2.into())
    );
    store.cancel_file(&bad_hash.file_id).unwrap();
    drop(store);
    let mut store = create();
    store.finish_batch(&bad_hash.batch_id).unwrap();
    assert!(
        matches!(events.0.lock().unwrap().last(), Some(ServerEvent::BatchFinished { rejected, .. }) if rejected == &vec![(ErrorCode::F2, 1)])
    );
}

#[test]
fn declaration_rejections_survive_restart_count_once_and_disappear_after_receipt() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let create = || {
        DiskStorage::open(
            &dir.0,
            &dir.0.join("state"),
            Box::new(TestDisk::default()),
            events.clone(),
            SubfolderLayout::ByAlbum,
            DuplicateStrategy::Copy,
            1 << 32,
        )
        .unwrap()
    };
    let bytes = media::jpeg_payload(128);
    let first = request(1, &bytes);
    let second = request(2, &bytes);
    let mut store = create();
    open(&mut store, &first);
    for _ in 0..3 {
        store
            .record_rejection(&first.batch_id, &first.file_id, ErrorCode::F3)
            .unwrap();
    }
    store
        .record_rejection(&second.batch_id, &second.file_id, ErrorCode::F4)
        .unwrap();
    drop(store);
    let mut store = create();
    upload(&mut store, &second, &bytes);
    store.finish_batch(&first.batch_id).unwrap();
    assert!(
        matches!(events.0.lock().unwrap().last(), Some(ServerEvent::BatchFinished {
        rejected, result, ..
    }) if rejected == &vec![(ErrorCode::F3, 1)] && result.received == 1)
    );
    drop(store);
    let mut store = create();
    open(&mut store, &first);
    store.finish_batch(&first.batch_id).unwrap();
    assert!(
        matches!(events.0.lock().unwrap().last(), Some(ServerEvent::BatchFinished {
        rejected, ..
    }) if rejected.is_empty())
    );
}

#[test]
fn batch_notifications_use_durable_receipts_after_restart_and_skip_repeated_open() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let first = request(1, &bytes);
    let events = Arc::new(Events::default());
    let create = || {
        DiskStorage::open(
            &dir.0,
            &dir.0.join("state"),
            Box::new(TestDisk::default()),
            events.clone(),
            SubfolderLayout::ByAlbum,
            DuplicateStrategy::Copy,
            1 << 32,
        )
        .unwrap()
    };
    let mut store = create();
    upload(&mut store, &first, &bytes);
    upload(&mut store, &request(2, &bytes), &bytes);
    assert_eq!(
        events
            .0
            .lock()
            .unwrap()
            .iter()
            .filter(|e| matches!(e, ServerEvent::BatchStarted { .. }))
            .count(),
        1
    );
    drop(store);
    let mut store = create();
    open(&mut store, &first);
    let result = store.finish_batch(&first.batch_id).unwrap();
    assert_eq!((result.received, result.deduplicated), (1, 1));
    assert_eq!(
        events.0.lock().unwrap().last(),
        Some(&ServerEvent::BatchFinished {
            rejected: vec![],
            result,
            received_bytes: 128,
            received_videos: 0,
            folder: fs::canonicalize(dir.0.join("Wakacje")).unwrap(),
        })
    );
    assert!(store.finish_batch(&first.batch_id).is_err());
    assert_eq!(
        events
            .0
            .lock()
            .unwrap()
            .iter()
            .filter(|e| matches!(e, ServerEvent::BatchFinished { .. }))
            .count(),
        1
    );
}

#[test]
fn mixed_and_empty_batches_open_save_root_and_failed_receipts_add_no_bytes() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let mut store = DiskStorage::open(
        &dir.0,
        &dir.0.join("state"),
        Box::new(TestDisk::default()),
        events.clone(),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap();
    let bytes = media::jpeg_payload(128);
    let first = request(1, &bytes);
    upload(&mut store, &first, &bytes);
    let mut second = request(2, &bytes);
    second.album.album_id = "30000000-0000-4000-8000-000000000000".into();
    second.album.name = "Demo".into();
    upload(&mut store, &second, &bytes);
    let bad = request(3, &[0; 128]);
    store.declare_file(bad.clone()).unwrap();
    assert_eq!(
        store.write_chunk(&bad.file_id, &[0; 128]),
        Err(ErrorCode::F3.into())
    );
    let result = store.finish_batch(&first.batch_id).unwrap();
    assert_eq!(result.failed[0].code, ErrorCode::F3);
    assert_eq!(
        events.0.lock().unwrap().last(),
        Some(&ServerEvent::BatchFinished {
            rejected: vec![],
            result,
            received_bytes: 256,
            received_videos: 0,
            folder: fs::canonicalize(&dir.0).unwrap(),
        })
    );
    open(&mut store, &first);
    let empty_id = request(4, &bytes).batch_id.replace("10000000", "40000000");
    store
        .open_batch(OpenBatchRequest {
            batch_id: empty_id.clone(),
            item_count: 0,
            total_bytes: 0,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    let result = store.finish_batch(&empty_id).unwrap();
    assert_eq!(
        events.0.lock().unwrap().last(),
        Some(&ServerEvent::BatchFinished {
            rejected: vec![],
            result,
            received_bytes: 0,
            received_videos: 0,
            folder: fs::canonicalize(&dir.0).unwrap(),
        })
    );
}

#[test]
fn resumes_disk_prefix_after_restart_and_confirms_only_final_file() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128 * 1024);
    let request = request(1, &bytes);
    let mut store = storage(&dir, TestDisk::default());
    open(&mut store, &request);
    store.declare_file(request.clone()).unwrap();
    store.write_chunk(&request.file_id, &bytes[..77]).unwrap();
    let temporary = dir.0.join(".ciemnia/tmp");
    assert_eq!(
        fs::read(temporary.join(format!("{}.part", request.file_id))).unwrap(),
        bytes[..77]
    );
    assert!(!dir.0.join("Wakacje/photo.jpg").exists());
    assert_eq!(
        fs::metadata(dir.0.join("state/receipts.jsonl"))
            .unwrap()
            .len(),
        0
    );
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.declare_file(request.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 77 }
    );
    assert_eq!(
        store.begin_chunk(&request.file_id, 0),
        Err(StorageError::Offset(77))
    );
    store.begin_chunk(&request.file_id, 77).unwrap();
    store.write_chunk(&request.file_id, &bytes[77..]).unwrap();
    let receipt = store.commit_file(&request.file_id).unwrap().receipt;
    assert_eq!(receipt.via, ReceiptVia::Upload);
    assert_eq!(fs::read(dir.0.join(&receipt.relative_path)).unwrap(), bytes);
    assert_eq!(
        fs::metadata(dir.0.join(&receipt.relative_path))
            .unwrap()
            .modified()
            .unwrap(),
        SystemTime::UNIX_EPOCH + Duration::from_millis(request.mtime_ms as u64)
    );
    assert_eq!(fs::read_dir(temporary).unwrap().count(), 0);
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.commit_file(&request.file_id).unwrap().receipt,
        receipt
    );
    assert_eq!(
        store.declare_file(request).unwrap(),
        DeclareFileResponse::AlreadyReceived { receipt }
    );
}

#[test]
fn same_name_conflicts_preserve_original_and_dedup_identical_bytes() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let first = media::jpeg_payload(130);
    let second = media::jpeg_payload(129);
    let r1 = request(1, &first);
    upload(&mut store, &r1, &first);
    let r2 = request(2, &second);
    let receipt = upload(&mut store, &r2, &second);
    assert_eq!(receipt.relative_path, "Wakacje/photo (2).jpg");
    let receipt = upload(&mut store, &request(3, &first), &first);
    assert_eq!(receipt.via, ReceiptVia::Dedup);
    assert_eq!(receipt.relative_path, "Wakacje/photo.jpg");
    assert_eq!(fs::read(dir.0.join("Wakacje/photo.jpg")).unwrap(), first);
    assert_eq!(
        fs::read(dir.0.join("Wakacje/photo (2).jpg")).unwrap(),
        second
    );
    let summary = store.finish_batch(&r1.batch_id).unwrap();
    assert_eq!((summary.received, summary.deduplicated), (2, 1));
    assert!(summary.failed.is_empty());
}

#[test]
fn wrong_hash_length_and_signature_never_produce_receipts() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let mut r = request(1, &bytes);
    r.sha256 = "0".repeat(64);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.write_chunk(&r.file_id, &bytes[..50]).unwrap();
    assert_eq!(store.commit_file(&r.file_id), Err(ErrorCode::F2.into()));
    store.write_chunk(&r.file_id, &bytes[50..]).unwrap();
    assert_eq!(store.commit_file(&r.file_id), Err(ErrorCode::F2.into()));
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
    let r = request(2, &bytes);
    store.declare_file(r.clone()).unwrap();
    assert_eq!(
        store.write_chunk(&r.file_id, b"MZ invalid media"),
        Err(ErrorCode::F3.into())
    );
    assert!(
        !dir.0
            .join(format!(".ciemnia/tmp/{}.part", r.file_id))
            .exists()
    );
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(store.declare_file(r.clone()), Err(ErrorCode::F3.into()));
    assert_eq!(store.commit_file(&r.file_id), Err(ErrorCode::F3.into()));
    assert_eq!(
        fs::metadata(dir.0.join("state/receipts.jsonl"))
            .unwrap()
            .len(),
        0
    );
}

#[test]
fn changed_destination_applies_only_to_new_files_even_after_restart() {
    let dir = Directory::new();
    let next = dir.0.join("next");
    fs::create_dir(&next).unwrap();
    let bytes = media::jpeg_payload(128);
    let r1 = request(1, &bytes);
    let r2 = request(2, &bytes);
    let mut store = storage(&dir, TestDisk::default());
    open(&mut store, &r1);
    store.declare_file(r1.clone()).unwrap();
    store.write_chunk(&r1.file_id, &bytes[..10]).unwrap();
    store
        .set_destination(
            &next,
            SubfolderLayout::YearMonthDay,
            DuplicateStrategy::Copy,
        )
        .unwrap();
    store.declare_file(r2.clone()).unwrap();
    drop(store);
    let mut store = DiskStorage::open(
        &next,
        &dir.0.join("state"),
        Box::new(TestDisk::default()),
        Arc::new(Events::default()),
        SubfolderLayout::YearMonthDay,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap();
    store.write_chunk(&r1.file_id, &bytes[10..]).unwrap();
    store.write_chunk(&r2.file_id, &bytes).unwrap();
    store.commit_file(&r1.file_id).unwrap();
    store.commit_file(&r2.file_id).unwrap();
    assert!(dir.0.join("Wakacje/photo.jpg").is_file());
    assert!(next.join("2026/10/09/photo.jpg").is_file());
}

#[test]
fn space_reserve_accounts_for_concurrent_uploads_and_resumed_prefix() {
    let dir = Directory::new();
    let disk = TestDisk::default();
    let mut store = storage(&dir, disk.clone());
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    open(&mut store, &r);
    disk.0.store((1 << 30) + 127, Ordering::Relaxed);
    assert_eq!(store.declare_file(r.clone()), Err(ErrorCode::C2.into()));
    disk.0.store((1 << 30) + 128, Ordering::Relaxed);
    store.declare_file(r.clone()).unwrap();
    assert_eq!(
        store.declare_file(request(2, &bytes)),
        Err(ErrorCode::C2.into())
    );
    store.write_chunk(&r.file_id, &bytes[..64]).unwrap();
    disk.0.store((1 << 30) + 64, Ordering::Relaxed);
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 64 }
    );
    disk.0.store((1 << 30) + 63, Ordering::Relaxed);
    assert_eq!(store.declare_file(r), Err(ErrorCode::C2.into()));
}

#[test]
fn cancellation_and_expiry_remove_only_temporary_files() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let r1 = request(1, &bytes);
    let r2 = request(2, &bytes);
    let mut store = storage(&dir, TestDisk::default());
    open(&mut store, &r1);
    store.declare_file(r1.clone()).unwrap();
    store.declare_file(r2.clone()).unwrap();
    store.cancel_file(&r1.file_id).unwrap();
    let old_part = dir.0.join(format!(".ciemnia/tmp/{}.part", r2.file_id));
    fs::File::options()
        .write(true)
        .open(&old_part)
        .unwrap()
        .set_modified(SystemTime::now() - Duration::from_secs(8 * 24 * 3600))
        .unwrap();
    let untouched = dir.0.join("outside.part");
    fs::write(&untouched, b"keep").unwrap();
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert!(!old_part.exists());
    assert!(!old_part.with_extension("json").exists());
    assert_eq!(fs::read(untouched).unwrap(), b"keep");
    assert_eq!(
        store.declare_file(r2).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
}

#[test]
fn journal_repairs_torn_tail_and_rejects_corrupted_complete_record() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    let receipt = upload(&mut store, &r, &bytes);
    drop(store);
    let path = dir.0.join("state/receipts.jsonl");
    let original = fs::read(&path).unwrap();
    let mut torn = original.clone();
    torn.extend(b"{\"incomplete");
    fs::write(&path, torn).unwrap();
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(store.commit_file(&r.file_id).unwrap().receipt, receipt);
    assert_eq!(fs::read(&path).unwrap(), original);
    drop(store);
    fs::write(&path, b"broken\n").unwrap();
    assert!(
        DiskStorage::open(
            &dir.0,
            &dir.0.join("state"),
            Box::new(TestDisk::default()),
            Arc::new(Events::default()),
            SubfolderLayout::ByAlbum,
            DuplicateStrategy::Copy,
            1 << 32
        )
        .is_err()
    );
    assert_eq!(fs::read(&path).unwrap(), b"broken\n");
}

#[test]
fn declaration_validates_identifiers_and_immutable_metadata() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let mut r = request(1, &media::jpeg_payload(128));
    open(&mut store, &r);
    let mut invalid = r.clone();
    invalid.file_id = "../escape".into();
    assert_eq!(store.declare_file(invalid), Err(ErrorCode::X1.into()));
    store.declare_file(r.clone()).unwrap();
    r.file_name = "changed.jpg".into();
    assert_eq!(store.declare_file(r), Err(ErrorCode::X1.into()));
}

#[test]
fn copies_from_journal_after_restart_and_uploads_when_source_disappears() {
    for strategy in [DuplicateStrategy::Copy, DuplicateStrategy::HardLink] {
        let dir = Directory::new();
        let mut store = storage(&dir, TestDisk::default());
        let bytes = media::jpeg_payload(128);
        let first = upload(&mut store, &request(1, &bytes), &bytes);
        drop(store);
        let mut store = storage(&dir, TestDisk::default());
        store
            .set_destination(&dir.0, SubfolderLayout::ByAlbum, strategy)
            .unwrap();
        let mut second = request(2, &bytes);
        second.album.album_id = "30000000-0000-4000-8000-000000000000".into();
        second.album.name = "Drugi".into();
        let DeclareFileResponse::CopiedOnPc { receipt } = store.declare_file(second).unwrap()
        else {
            panic!("expected local copy")
        };
        assert_eq!(receipt.via, ReceiptVia::Copy);
        assert_eq!(receipt.relative_path, "Drugi/photo.jpg");
        assert_eq!(fs::read(dir.0.join(&receipt.relative_path)).unwrap(), bytes);
        assert_eq!(
            fs::metadata(dir.0.join(&receipt.relative_path))
                .unwrap()
                .modified()
                .unwrap(),
            SystemTime::UNIX_EPOCH + Duration::from_millis(1_700_000_000_123)
        );
        fs::remove_file(dir.0.join(first.relative_path)).unwrap();
        fs::remove_file(dir.0.join(receipt.relative_path)).unwrap();
        assert_eq!(
            store.declare_file(request(3, &bytes)).unwrap(),
            DeclareFileResponse::Upload { offset: 0 }
        );
    }
}

#[test]
fn known_hash_does_not_bypass_guard_or_copy_space_reserve() {
    let dir = Directory::new();
    let disk = TestDisk::default();
    let mut store = storage(&dir, disk.clone());
    let bytes = media::jpeg_payload(128);
    upload(&mut store, &request(1, &bytes), &bytes);
    let mut other_type = request(2, &bytes);
    other_type.file_name = "photo.png".into();
    other_type.mime_type = "image/png".into();
    assert_eq!(store.declare_file(other_type), Err(ErrorCode::F3.into()));
    let mut copy = request(3, &bytes);
    copy.album.album_id = "30000000-0000-4000-8000-000000000000".into();
    copy.album.name = "Drugi".into();
    disk.0.store((1 << 30) + 127, Ordering::Relaxed);
    assert_eq!(store.declare_file(copy.clone()), Err(ErrorCode::C2.into()));
    disk.0.store((1 << 30) + 128, Ordering::Relaxed);
    assert!(matches!(
        store.declare_file(copy).unwrap(),
        DeclareFileResponse::CopiedOnPc { .. }
    ));
    disk.0.store(0, Ordering::Relaxed);
    assert!(matches!(
        store.declare_file(request(4, &bytes)).unwrap(),
        DeclareFileResponse::AlreadyReceived { .. }
    ));
}

struct FaultDisk {
    mode: u8,
    disk: TestDisk,
}
impl DiskOps for FaultDisk {
    fn free_bytes(&self, root: &std::path::Path) -> std::io::Result<u64> {
        self.disk.free_bytes(root)
    }
    fn hide_directory(&self, path: &std::path::Path) -> std::io::Result<()> {
        self.disk.hide_directory(path)
    }
    fn move_file(
        &self,
        source: &std::path::Path,
        target: &std::path::Path,
        replace: bool,
    ) -> std::io::Result<()> {
        if !replace && self.mode == 1 {
            return Err(std::io::Error::from(std::io::ErrorKind::PermissionDenied));
        }
        if !replace && self.mode == 3 && target.file_name().unwrap() == "photo.jpg" {
            fs::write(target, media::jpeg_payload(129))?;
            return Err(std::io::Error::from(std::io::ErrorKind::AlreadyExists));
        }
        self.disk.move_file(source, target, replace)
    }
    fn copy_file(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        if self.mode == 4 {
            fs::remove_file(source)?;
        }
        self.disk.copy_file(source, target)
    }
    fn hard_link(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        self.disk.hard_link(source, target)
    }
    fn set_times(&self, path: &std::path::Path, ms: i64) -> std::io::Result<()> {
        if self.mode == 2 {
            return Err(std::io::Error::from(std::io::ErrorKind::PermissionDenied));
        }
        self.disk.set_times(path, ms)
    }
}

fn fault_storage(dir: &Directory, mode: u8) -> DiskStorage {
    DiskStorage::open(
        &dir.0,
        &dir.0.join("state"),
        Box::new(FaultDisk {
            mode,
            disk: TestDisk::default(),
        }),
        Arc::new(Events::default()),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap()
}

#[test]
fn restart_completes_commit_before_or_after_move_without_duplicate() {
    for mode in [1, 2] {
        let dir = Directory::new();
        let mut store = fault_storage(&dir, mode);
        let bytes = media::jpeg_payload(128);
        let r = request(1, &bytes);
        open(&mut store, &r);
        store.declare_file(r.clone()).unwrap();
        store.write_chunk(&r.file_id, &bytes).unwrap();
        assert_eq!(store.commit_file(&r.file_id), Err(ErrorCode::C4.into()));
        assert_eq!(
            fs::metadata(dir.0.join("state/receipts.jsonl"))
                .unwrap()
                .len(),
            0
        );
        assert_eq!(dir.0.join("Wakacje/photo.jpg").exists(), mode == 2);
        drop(store);
        let mut store = storage(&dir, TestDisk::default());
        let DeclareFileResponse::AlreadyReceived { receipt } =
            store.declare_file(r.clone()).unwrap()
        else {
            panic!("expected recovered receipt")
        };
        assert_eq!(receipt.via, ReceiptVia::Upload);
        assert_eq!(fs::read_dir(dir.0.join("Wakacje")).unwrap().count(), 1);
        assert_eq!(fs::read(dir.0.join(&receipt.relative_path)).unwrap(), bytes);
        assert_eq!(
            fs::read_to_string(dir.0.join("state/receipts.jsonl"))
                .unwrap()
                .lines()
                .count(),
            1
        );
        assert_eq!(store.commit_file(&r.file_id).unwrap().receipt, receipt);
    }
}

#[test]
fn publication_race_chooses_new_suffix_without_replacing_new_file() {
    let dir = Directory::new();
    let mut store = fault_storage(&dir, 3);
    let bytes = media::jpeg_payload(128);
    let receipt = upload(&mut store, &request(1, &bytes), &bytes);
    assert_eq!(receipt.relative_path, "Wakacje/photo (2).jpg");
    assert_eq!(
        fs::read(dir.0.join("Wakacje/photo.jpg")).unwrap(),
        media::jpeg_payload(129)
    );
}

#[test]
fn disappearing_source_during_copy_falls_back_to_upload() {
    let dir = Directory::new();
    let mut store = fault_storage(&dir, 4);
    let bytes = media::jpeg_payload(128);
    upload(&mut store, &request(1, &bytes), &bytes);
    let mut r = request(2, &bytes);
    r.album.album_id = "30000000-0000-4000-8000-000000000000".into();
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
    store.write_chunk(&r.file_id, &bytes).unwrap();
    assert_eq!(
        store.commit_file(&r.file_id).unwrap().receipt.via,
        ReceiptVia::Upload
    );
}

#[test]
fn commit_deduplicates_file_created_after_declaration() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    fs::write(dir.0.join("Wakacje/photo.jpg"), &bytes).unwrap();
    store.write_chunk(&r.file_id, &bytes).unwrap();
    assert_eq!(
        store.commit_file(&r.file_id).unwrap().receipt.via,
        ReceiptVia::Dedup
    );
    assert_eq!(fs::read_dir(dir.0.join("Wakacje")).unwrap().count(), 1);
}

#[test]
fn unfinished_hard_link_copy_never_truncates_its_source() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let mut store = storage(&dir, TestDisk::default());
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    drop(store);
    let part = dir.0.join(format!(".ciemnia/tmp/{}.part", r.file_id));
    let sidecar = part.with_extension("json");
    let mut metadata: serde_json::Value =
        serde_json::from_slice(&fs::read(&sidecar).unwrap()).unwrap();
    metadata["via"] = serde_json::json!("COPY");
    fs::write(&sidecar, serde_json::to_vec(&metadata).unwrap()).unwrap();
    fs::remove_file(&part).unwrap();
    let source = dir.0.join("source.jpg");
    let changed = media::jpeg_payload(127);
    fs::write(&source, &changed).unwrap();
    fs::hard_link(&source, &part).unwrap();
    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.begin_chunk(&r.file_id, 127),
        Err(ErrorCode::X1.into())
    );
    assert_eq!(
        store.write_chunk(&r.file_id, b"x"),
        Err(ErrorCode::X1.into())
    );
    assert_eq!(store.declare_file(r.clone()), Err(ErrorCode::F2.into()));
    assert_eq!(fs::read(&source).unwrap(), changed);
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
    store.write_chunk(&r.file_id, &bytes).unwrap();
    store.commit_file(&r.file_id).unwrap();
    assert_eq!(fs::read(&source).unwrap(), changed);
}

#[test]
fn restart_cleans_already_journaled_publication_and_orphan_prefix_can_be_reused() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let mut store = storage(&dir, TestDisk::default());
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    let sidecar = dir.0.join(format!(".ciemnia/tmp/{}.json", r.file_id));
    let saved = fs::read(&sidecar).unwrap();
    store.write_chunk(&r.file_id, &bytes).unwrap();
    store.commit_file(&r.file_id).unwrap();
    fs::write(&sidecar, saved).unwrap();
    drop(store);
    let mut store = storage(&dir, TestDisk::default());
    assert!(!sidecar.exists());
    assert!(store.finish_batch(&r.batch_id).unwrap().failed.is_empty());
    let next = request(2, &bytes);
    open(&mut store, &next);
    fs::remove_file(dir.0.join("Wakacje/photo.jpg")).unwrap();
    let part = dir.0.join(format!(".ciemnia/tmp/{}.part", next.file_id));
    fs::write(&part, &bytes[..5]).unwrap();
    assert_eq!(
        store.declare_file(next).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
    assert_eq!(fs::metadata(part).unwrap().len(), 0);
}

#[test]
fn conflict_suffixes_keep_file_and_album_utf16_limits() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let first = media::jpeg_payload(128);
    let second = media::jpeg_payload(129);
    let mut r1 = request(1, &first);
    r1.file_name = format!("{}.jpg", "a".repeat(196));
    r1.album.name = "😀".repeat(50);
    upload(&mut store, &r1, &first);
    let mut r2 = request(2, &second);
    r2.file_name = r1.file_name.clone();
    r2.album = r1.album.clone();
    let receipt = upload(&mut store, &r2, &second);
    let name = receipt.relative_path.rsplit('/').next().unwrap();
    assert_eq!(name.encode_utf16().count(), 200);
    assert!(name.ends_with(" (2).jpg"));
    let mut r3 = request(3, &first);
    r3.album.name = r1.album.name;
    r3.album.album_id = "30000000-0000-4000-8000-000000000000".into();
    let receipt = upload(&mut store, &r3, &first);
    let folder = receipt.relative_path.split('/').next().unwrap();
    assert_eq!(folder.encode_utf16().count(), 100);
    assert!(folder.ends_with(" (2)"));
}

#[cfg(unix)]
#[test]
fn album_symlink_cannot_redirect_upload_outside_save_root() {
    let dir = Directory::new();
    let outside = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.write_chunk(&r.file_id, &bytes).unwrap();
    fs::remove_dir(dir.0.join("Wakacje")).unwrap();
    std::os::unix::fs::symlink(&outside.0, dir.0.join("Wakacje")).unwrap();
    assert_eq!(store.commit_file(&r.file_id), Err(ErrorCode::C4.into()));
    assert_eq!(fs::read_dir(&outside.0).unwrap().count(), 0);
}

#[test]
fn idle_batches_expire_without_finish_event_and_persist_rejection_cleanup() {
    let dir = Directory::new();
    let events = Arc::new(Events::default());
    let mut store = DiskStorage::open(
        &dir.0,
        &dir.0.join("state"),
        Box::new(TestDisk::default()),
        events.clone(),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap();
    store.set_batch_idle_timeout(std::time::Duration::from_millis(20));
    let bytes = media::jpeg_payload(128);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store
        .record_rejection(&r.batch_id, &r.file_id, ErrorCode::F3)
        .unwrap();
    std::thread::sleep(std::time::Duration::from_millis(35));
    let expired = store.expire_idle_batch_ids().unwrap();
    assert_eq!(expired, vec![r.batch_id.clone()]);
    assert!(store.next_batch_expiry().is_none());
    let rejections: serde_json::Value =
        serde_json::from_slice(&fs::read(dir.0.join("state/batch-rejections.json")).unwrap())
            .unwrap();
    assert!(rejections.as_object().unwrap().is_empty());
    let recorded = events.0.lock().unwrap();
    assert!(recorded.contains(&ServerEvent::BatchExpired {
        batch_id: r.batch_id.clone()
    }));
    assert!(
        !recorded
            .iter()
            .any(|event| matches!(event, ServerEvent::BatchFinished { .. }))
    );
    drop(recorded);

    let mut r2 = request(2, &bytes);
    r2.batch_id = "22222222-2222-4222-8222-222222222222".into();
    open(&mut store, &r2);
    store.declare_file(r2.clone()).unwrap();
    store.begin_chunk(&r2.file_id, 0).unwrap();
    std::thread::sleep(std::time::Duration::from_millis(35));
    assert!(store.next_batch_expiry().is_none());
    assert!(store.expire_idle_batch_ids().unwrap().is_empty());
    store.end_chunk(&r2.file_id).unwrap();
    store
        .record_rejection(&r2.batch_id, &request(3, &bytes).file_id, ErrorCode::F4)
        .unwrap();
    store.finish_batch(&r2.batch_id).unwrap();
    let rejections: serde_json::Value =
        serde_json::from_slice(&fs::read(dir.0.join("state/batch-rejections.json")).unwrap())
            .unwrap();
    assert!(rejections.as_object().unwrap().is_empty());
}

#[test]
fn large_partial_file_resumes_lazily_and_missing_old_root_does_not_block_open() {
    let dir = Directory::new();
    let mut store = storage(&dir, TestDisk::default());
    let bytes = media::jpeg_payload(256 * 1024 + 17);
    let r = request(1, &bytes);
    open(&mut store, &r);
    store.declare_file(r.clone()).unwrap();
    store.begin_chunk(&r.file_id, 0).unwrap();
    store.write_chunk(&r.file_id, &bytes[..128 * 1024]).unwrap();
    store.end_chunk(&r.file_id).unwrap();
    drop(store);

    let roots_path = dir.0.join("state/storage-roots.json");
    let mut roots: Vec<std::path::PathBuf> =
        serde_json::from_slice(&fs::read(&roots_path).unwrap()).unwrap();
    roots.push(std::path::PathBuf::from(
        r"\\?\Z:\nonexistent-old-ciemnia-root",
    ));
    fs::write(&roots_path, serde_json::to_vec(&roots).unwrap()).unwrap();

    let mut store = storage(&dir, TestDisk::default());
    assert_eq!(
        store.declare_file(r.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 128 * 1024 }
    );
    store.begin_chunk(&r.file_id, 128 * 1024).unwrap();
    store.write_chunk(&r.file_id, &bytes[128 * 1024..]).unwrap();
    store.end_chunk(&r.file_id).unwrap();
    assert_eq!(
        store.commit_file(&r.file_id).unwrap().receipt.sha256,
        r.sha256
    );
}
