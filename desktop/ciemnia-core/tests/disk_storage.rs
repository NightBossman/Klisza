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
        })
        .unwrap();
}

fn upload(store: &mut DiskStorage, request: &DeclareFileRequest, bytes: &[u8]) -> Receipt {
    open(store, request);
    assert_eq!(
        store.declare_file(request.clone()).unwrap(),
        DeclareFileResponse::Upload { offset: 0 }
    );
    store.begin_chunk(&request.file_id, 0).unwrap();
    for chunk in bytes.chunks(37) {
        store.write_chunk(&request.file_id, chunk).unwrap();
    }
    store.commit_file(&request.file_id).unwrap().receipt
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
