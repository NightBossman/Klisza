mod storage_support;
use ciemnia_core::{protocol::*, server::*, storage::*};
use std::{fs, sync::Arc};
use storage_support::*;

fn storage(dir: &Directory) -> DiskStorage {
    DiskStorage::open(
        &dir.0,
        &dir.0.join("state"),
        Box::new(TestDisk::default()),
        Arc::new(Events::default()),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap()
}

fn upload(store: &mut DiskStorage, request: &DeclareFileRequest, bytes: &[u8]) {
    store
        .open_batch(OpenBatchRequest {
            batch_id: request.batch_id.clone(),
            item_count: 10,
            total_bytes: 10000,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    if matches!(
        store.declare_file(request.clone()).unwrap(),
        DeclareFileResponse::Upload { .. }
    ) {
        store.write_chunk(&request.file_id, bytes).unwrap();
        store.commit_file(&request.file_id).unwrap();
    }
}

fn query(store: &mut DiskStorage, hash: &str, check_presence: bool) -> ReceiptPresence {
    store
        .query_receipts(QueryReceiptsRequest {
            sha256: vec![hash.into()],
            check_presence,
        })
        .unwrap()
        .items
        .remove(0)
}

#[test]
fn query_keeps_history_after_deletion_and_does_not_hash_present_files() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let req = request(1, &bytes);
    let mut store = storage(&dir);
    assert!(!query(&mut store, &req.sha256, true).known);
    upload(&mut store, &req, &bytes);
    let path = dir.0.join("Wakacje/photo.jpg");
    fs::write(&path, vec![0; 128]).unwrap();
    assert!(query(&mut store, &req.sha256, true).present);
    fs::write(&path, vec![0; 127]).unwrap();
    assert!(!query(&mut store, &req.sha256, true).present);
    fs::remove_file(&path).unwrap();
    drop(store);
    let mut store = storage(&dir);
    let item = query(&mut store, &req.sha256, true);
    assert!(item.known && !item.present);
    assert_eq!(item.relative_paths, ["Wakacje/photo.jpg"]);
    assert!(query(&mut store, &req.sha256, false).present);
}

#[test]
fn indexed_query_returns_unique_paths_and_any_remaining_copy() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let mut req = request(1, &bytes);
    let mut store = storage(&dir);
    upload(&mut store, &req, &bytes);
    req.file_id = request(2, &bytes).file_id;
    upload(&mut store, &req, &bytes);
    req.file_id = request(3, &bytes).file_id;
    req.album.album_id = request(3, &bytes).file_id;
    req.album.name = "Drugi".into();
    upload(&mut store, &req, &bytes);
    fs::remove_file(dir.0.join("Wakacje/photo.jpg")).unwrap();
    drop(store);
    let mut store = storage(&dir);
    let item = query(&mut store, &req.sha256, true);
    assert!(item.known && item.present);
    assert_eq!(
        item.relative_paths,
        ["Drugi/photo.jpg", "Wakacje/photo.jpg"]
    );
}

#[test]
fn query_enforces_hash_format_and_limit_and_preserves_request_order() {
    let dir = Directory::new();
    let mut store = storage(&dir);
    for hashes in [vec!["invalid".into()], vec!["0".repeat(64); 501]] {
        assert_eq!(
            store.query_receipts(QueryReceiptsRequest {
                sha256: hashes,
                check_presence: true
            }),
            Err(ErrorCode::X1.into())
        );
    }
    let hashes = vec!["f".repeat(64), "0".repeat(64), "f".repeat(64)];
    let response = store
        .query_receipts(QueryReceiptsRequest {
            sha256: hashes.clone(),
            check_presence: true,
        })
        .unwrap();
    assert_eq!(
        response
            .items
            .into_iter()
            .map(|item| item.sha256)
            .collect::<Vec<_>>(),
        hashes
    );
}

fn rename(store: &mut DiskStorage, id: &str, name: &str) -> StorageResult<RenameAlbumResponse> {
    store.rename_album(
        id,
        RenameAlbumRequest {
            new_name: name.into(),
        },
    )
}

#[test]
fn rename_updates_history_copies_and_resumable_files_after_restart() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let req = request(1, &bytes);
    let mut store = storage(&dir);
    upload(&mut store, &req, &bytes);
    let mut pending = request(2, &media::jpeg_payload(129));
    pending.file_name = "pending.jpg".into();
    store.declare_file(pending.clone()).unwrap();
    store
        .write_chunk(&pending.file_id, &media::jpeg_payload(129)[..73])
        .unwrap();
    assert_eq!(
        rename(&mut store, &req.album.album_id, "Nowy"),
        Ok(RenameAlbumResponse::Renamed {
            relative_folder: "Nowy".into()
        })
    );
    assert!(!dir.0.join("Wakacje").exists());
    assert_eq!(fs::read(dir.0.join("Nowy/photo.jpg")).unwrap(), bytes);
    assert_eq!(
        query(&mut store, &req.sha256, true).relative_paths,
        ["Nowy/photo.jpg"]
    );
    drop(store);
    let mut store = storage(&dir);
    assert_eq!(
        store
            .commit_file(&req.file_id)
            .unwrap()
            .receipt
            .relative_path,
        "Nowy/photo.jpg"
    );
    assert_eq!(
        store.declare_file(pending.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 73 }
    );
    store
        .write_chunk(&pending.file_id, &media::jpeg_payload(129)[73..])
        .unwrap();
    assert_eq!(
        store
            .commit_file(&pending.file_id)
            .unwrap()
            .receipt
            .relative_path,
        "Nowy/pending.jpg"
    );
    assert!(query(&mut store, &pending.sha256, true).present);
    let mut copy = request(3, &bytes);
    copy.album.album_id = copy.file_id.clone();
    copy.album.name = "Kopia".into();
    upload(&mut store, &copy, &bytes);
    assert_eq!(
        query(&mut store, &req.sha256, true).relative_paths,
        ["Kopia/photo.jpg", "Nowy/photo.jpg"]
    );
}

#[test]
fn rename_preserves_unrelated_prefixes_and_rejects_existing_or_reserved_folders() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let req = request(1, &bytes);
    let mut store = storage(&dir);
    upload(&mut store, &req, &bytes);
    let mut other = request(2, &bytes);
    other.album.album_id = other.file_id.clone();
    other.album.name = "WakacjeDalsze".into();
    upload(&mut store, &other, &bytes);
    fs::create_dir(dir.0.join("Zajety")).unwrap();
    fs::write(dir.0.join("Zajety/keep"), b"keep").unwrap();
    for name in [
        "Zajety",
        "zajety",
        "WakacjeDalsze",
        ".ciemnia",
        ".CIEMNIA. ",
        ".cıemnıa",
    ] {
        assert_eq!(
            rename(&mut store, &req.album.album_id, name),
            Err(ErrorCode::C5.into())
        );
    }
    assert!(!dir.0.join("state/album-rename.json").exists());
    rename(&mut store, &req.album.album_id, "../CON").unwrap();
    assert_eq!(
        query(&mut store, &req.sha256, true).relative_paths,
        ["CON_/photo.jpg", "WakacjeDalsze/photo.jpg"]
    );
    assert_eq!(fs::read(dir.0.join("Zajety/keep")).unwrap(), b"keep");
    rename(&mut store, &req.album.album_id, "CON").unwrap();
    assert!(query(&mut store, &req.sha256, true).present);
}

#[test]
fn rename_unmapped_or_in_another_layout_does_nothing() {
    let dir = Directory::new();
    let bytes = media::jpeg_payload(128);
    let req = request(1, &bytes);
    let mut store = storage(&dir);
    assert_eq!(
        rename(&mut store, &req.album.album_id, "Nowy"),
        Ok(RenameAlbumResponse::NotMapped)
    );
    upload(&mut store, &req, &bytes);
    store
        .set_destination(&dir.0, SubfolderLayout::YearMonth, DuplicateStrategy::Copy)
        .unwrap();
    assert_eq!(
        rename(&mut store, &req.album.album_id, "Nowy"),
        Ok(RenameAlbumResponse::NotMapped)
    );
    assert!(dir.0.join("Wakacje/photo.jpg").exists());
}

struct FailingDisk {
    target: String,
    after: bool,
    armed: Arc<std::sync::atomic::AtomicBool>,
}

impl DiskOps for FailingDisk {
    fn free_bytes(&self, root: &std::path::Path) -> std::io::Result<u64> {
        TestDisk::default().free_bytes(root)
    }
    fn hide_directory(&self, path: &std::path::Path) -> std::io::Result<()> {
        TestDisk::default().hide_directory(path)
    }
    fn move_file(
        &self,
        source: &std::path::Path,
        target: &std::path::Path,
        replace: bool,
    ) -> std::io::Result<()> {
        use std::sync::atomic::Ordering;
        let fail = target.file_name().unwrap() == self.target.as_str()
            && self.armed.swap(false, Ordering::Relaxed);
        if fail && !self.after {
            return Err(std::io::Error::other("injected before move"));
        }
        TestDisk::default().move_file(source, target, replace)?;
        if fail {
            return Err(std::io::Error::other("injected after move"));
        }
        Ok(())
    }
    fn copy_file(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        TestDisk::default().copy_file(source, target)
    }
    fn hard_link(&self, source: &std::path::Path, target: &std::path::Path) -> std::io::Result<()> {
        TestDisk::default().hard_link(source, target)
    }
    fn set_times(&self, path: &std::path::Path, ms: i64) -> std::io::Result<()> {
        TestDisk::default().set_times(path, ms)
    }
}

#[test]
fn interrupted_rename_recovers_every_persistence_boundary() {
    for target in [
        "Nowy",
        "receipts.jsonl",
        "albums.json",
        "00000000-0000-4000-8000-000000000002.json",
    ] {
        for after in [false, true] {
            let dir = Directory::new();
            let bytes = media::jpeg_payload(128);
            let req = request(1, &bytes);
            let armed = Arc::new(std::sync::atomic::AtomicBool::new(false));
            let mut store = DiskStorage::open(
                &dir.0,
                &dir.0.join("state"),
                Box::new(FailingDisk {
                    target: target.into(),
                    after,
                    armed: armed.clone(),
                }),
                Arc::new(Events::default()),
                SubfolderLayout::ByAlbum,
                DuplicateStrategy::Copy,
                1 << 32,
            )
            .unwrap();
            upload(&mut store, &req, &bytes);
            let pending_bytes = media::jpeg_payload(129);
            let mut pending = request(2, &pending_bytes);
            pending.file_name = "pending.jpg".into();
            store.declare_file(pending.clone()).unwrap();
            store
                .write_chunk(&pending.file_id, &pending_bytes[..73])
                .unwrap();
            armed.store(true, std::sync::atomic::Ordering::Relaxed);
            assert_eq!(
                rename(&mut store, &req.album.album_id, "Nowy"),
                Err(ErrorCode::C6.into())
            );
            drop(store);
            let mut store = storage(&dir);
            assert_eq!(
                query(&mut store, &req.sha256, true).relative_paths,
                ["Nowy/photo.jpg"]
            );
            assert!(query(&mut store, &req.sha256, true).present);
            assert_eq!(
                store
                    .commit_file(&req.file_id)
                    .unwrap()
                    .receipt
                    .relative_path,
                "Nowy/photo.jpg"
            );
            assert!(!dir.0.join("state/album-rename.json").exists());
            assert_eq!(
                store.declare_file(pending.clone()).unwrap(),
                DeclareFileResponse::Upload { offset: 73 }
            );
            store
                .write_chunk(&pending.file_id, &pending_bytes[73..])
                .unwrap();
            assert_eq!(
                store
                    .commit_file(&pending.file_id)
                    .unwrap()
                    .receipt
                    .relative_path,
                "Nowy/pending.jpg"
            );
        }
    }
}

#[test]
fn failed_hash_survives_restart_in_batch_summary_and_can_be_retried() {
    let dir = Directory::new();
    let correct = media::jpeg_payload(128);
    let mut wrong = correct.clone();
    wrong[127] ^= 1;
    let req = request(1, &correct);
    let mut store = storage(&dir);
    store
        .open_batch(OpenBatchRequest {
            batch_id: req.batch_id.clone(),
            item_count: 1,
            total_bytes: req.size,
            video_count: None,
            device_name: None,
        })
        .unwrap();
    store.declare_file(req.clone()).unwrap();
    store.write_chunk(&req.file_id, &wrong).unwrap();
    assert_eq!(store.commit_file(&req.file_id), Err(ErrorCode::F2.into()));
    drop(store);
    let mut store = storage(&dir);
    assert_eq!(
        store.finish_batch(&req.batch_id).unwrap().failed[0].code,
        ErrorCode::F2
    );
    upload(&mut store, &req, &correct);
    let summary = store.finish_batch(&req.batch_id).unwrap();
    assert_eq!(summary.received, 1);
    assert!(summary.failed.is_empty());
    assert!(query(&mut store, &req.sha256, true).present);
}
