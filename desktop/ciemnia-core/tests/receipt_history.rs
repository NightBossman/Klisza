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
