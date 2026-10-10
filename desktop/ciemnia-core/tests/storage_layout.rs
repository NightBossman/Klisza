mod storage_support;
use ciemnia_core::{protocol::*, server::*, storage::*};
use std::fs;
use storage_support::*;

#[test]
fn layouts_use_local_date_and_persist_album_identity() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = TestDisk::default();
    let events = Events::default();
    let mut request = request(1, &media::jpeg_payload(128));
    for (layout, expected) in [
        (SubfolderLayout::None, ""),
        (SubfolderLayout::YearMonth, "2026/10"),
        (SubfolderLayout::YearMonthDay, "2026/10/09"),
        (SubfolderLayout::ByAlbum, "Wakacje"),
    ] {
        assert_eq!(
            albums
                .folder(&disk, &events, &dir.0, layout, &request)
                .unwrap(),
            expected
        );
        assert!(dir.0.join(expected).is_dir());
    }
    request.album.name = "Inna nazwa".into();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "Wakacje"
    );
    fs::remove_dir(dir.0.join("Wakacje")).unwrap();
    albums
        .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
        .unwrap();
    assert_eq!(
        events.0.lock().unwrap().as_slice(),
        &[ServerEvent::AlbumFolderRecreated {
            album_id: request.album.album_id.clone()
        }]
    );
    let saved = fs::read_to_string(dir.0.join("albums.json")).unwrap();
    assert!(saved.contains("Inna nazwa"));
}

#[test]
fn album_collisions_case_and_reserved_internal_directory_get_suffixes() {
    let dir = Directory::new();
    fs::create_dir(dir.0.join("Wakacje")).unwrap();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = TestDisk::default();
    let events = Events::default();
    let mut request = request(1, &media::jpeg_payload(128));
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "Wakacje (2)"
    );
    request.album.album_id = "30000000-0000-4000-8000-000000000000".into();
    request.album.name = "wakacje (2)".into();
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "wakacje (2) (2)"
    );
    request.album.album_id = "40000000-0000-4000-8000-000000000000".into();
    request.album.name = "../CON".into();
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "CON_"
    );
}

#[test]
fn corrupted_mapping_and_invalid_date_are_rejected() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let mut request = request(1, &[]);
    request.taken_local_date = "../../etc/".into();
    assert_eq!(
        albums.folder(
            &TestDisk::default(),
            &Events::default(),
            &dir.0,
            SubfolderLayout::YearMonth,
            &request
        ),
        Err(ErrorCode::X1.into())
    );
    fs::write(
        dir.0.join("albums.json"),
        br#"{"a":{"relative_folder":"../outside","last_name":"x"}}"#,
    )
    .unwrap();
    assert!(AlbumFolders::open(&dir.0).is_err());
}

#[test]
fn io_errors_follow_protocol_codes() {
    for (kind, code) in [
        (std::io::ErrorKind::NotFound, ErrorCode::C3),
        (std::io::ErrorKind::PermissionDenied, ErrorCode::C4),
        (std::io::ErrorKind::StorageFull, ErrorCode::C2),
        (std::io::ErrorKind::Other, ErrorCode::C6),
    ] {
        assert_eq!(
            io_error(std::io::Error::from(kind)),
            StorageError::Protocol(code)
        );
    }
}

#[cfg(windows)]
#[test]
fn windows_disk_errors_include_removed_drives_and_write_protection() {
    for (number, code) in [
        (15, ErrorCode::C3),
        (21, ErrorCode::C3),
        (53, ErrorCode::C3),
        (1167, ErrorCode::C3),
        (19, ErrorCode::C4),
        (39, ErrorCode::C2),
        (112, ErrorCode::C2),
        (1117, ErrorCode::C6),
    ] {
        assert_eq!(
            io_error(std::io::Error::from_raw_os_error(number)),
            StorageError::Protocol(code)
        );
    }
}
