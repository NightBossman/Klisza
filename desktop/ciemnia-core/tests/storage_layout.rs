mod storage_support;
use ciemnia_core::{protocol::*, server::*, storage::*};
use std::{cell::Cell, fs, io, path::Path};
use storage_support::*;

#[derive(Default)]
struct CountingDisk {
    disk: TestDisk,
    writes: Cell<usize>,
    fail: Cell<bool>,
}

impl DiskOps for CountingDisk {
    fn free_bytes(&self, root: &Path) -> io::Result<u64> {
        self.disk.free_bytes(root)
    }
    fn hide_directory(&self, path: &Path) -> io::Result<()> {
        self.disk.hide_directory(path)
    }
    fn move_file(&self, source: &Path, target: &Path, replace: bool) -> io::Result<()> {
        if target.file_name().is_some_and(|name| name == "albums.json") {
            self.writes.set(self.writes.get() + 1);
            if self.fail.get() {
                return Err(io::ErrorKind::PermissionDenied.into());
            }
        }
        self.disk.move_file(source, target, replace)
    }
    fn copy_file(&self, source: &Path, target: &Path) -> io::Result<()> {
        self.disk.copy_file(source, target)
    }
    fn hard_link(&self, source: &Path, target: &Path) -> io::Result<()> {
        self.disk.hard_link(source, target)
    }
    fn set_times(&self, path: &Path, time: i64) -> io::Result<()> {
        self.disk.set_times(path, time)
    }
}

#[test]
fn known_album_many_files_writes_json_once_and_name_change_is_transactional() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = CountingDisk::default();
    let events = Events::default();
    let mut request = request(1, &[]);
    for _ in 0..1000 {
        assert_eq!(
            albums
                .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
                .unwrap(),
            "Wakacje"
        );
    }
    assert_eq!(disk.writes.get(), 1);
    let saved = fs::read(dir.0.join("albums.json")).unwrap();
    request.album.name = "Nowa nazwa".into();
    disk.fail.set(true);
    assert_eq!(
        albums.folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request),
        Err(ErrorCode::C4.into())
    );
    assert_eq!(fs::read(dir.0.join("albums.json")).unwrap(), saved);
    disk.fail.set(false);
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "Wakacje"
    );
    assert_eq!(disk.writes.get(), 3);
    albums
        .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
        .unwrap();
    assert_eq!(disk.writes.get(), 3);
    assert!(
        fs::read_to_string(dir.0.join("albums.json"))
            .unwrap()
            .contains("Nowa nazwa")
    );
    assert!(events.0.lock().unwrap().is_empty());
}

#[test]
fn new_album_json_failure_rolls_back_folder_and_mapping() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = CountingDisk::default();
    let events = Events::default();
    let request = request(1, &[]);
    disk.fail.set(true);
    assert_eq!(
        albums.folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request),
        Err(ErrorCode::C4.into())
    );
    assert!(!dir.0.join("Wakacje").exists());
    assert!(!dir.0.join("albums.json").exists());
    disk.fail.set(false);
    assert_eq!(
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "Wakacje"
    );
    assert!(events.0.lock().unwrap().is_empty());
    let reopened = AlbumFolders::open(&dir.0).unwrap();
    drop(reopened);
    fs::remove_dir(dir.0.join("Wakacje")).unwrap();
    for _ in 0..2 {
        albums
            .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
            .unwrap();
    }
    assert_eq!(
        events.0.lock().unwrap().as_slice(),
        &[ServerEvent::AlbumFolderRecreated {
            album_id: request.album.album_id
        }]
    );
    assert_eq!(disk.writes.get(), 2);
}

#[test]
fn folder_creation_failure_writes_nothing_and_retry_is_a_new_album() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = CountingDisk::default();
    let events = Events::default();
    let request = request(1, &[]);
    let root = dir.0.join("missing");
    assert_eq!(
        albums.folder(&disk, &events, &root, SubfolderLayout::ByAlbum, &request),
        Err(ErrorCode::C3.into())
    );
    assert_eq!(disk.writes.get(), 0);
    fs::create_dir(&root).unwrap();
    assert_eq!(
        albums
            .folder(&disk, &events, &root, SubfolderLayout::ByAlbum, &request)
            .unwrap(),
        "Wakacje"
    );
    assert_eq!(disk.writes.get(), 1);
    assert!(events.0.lock().unwrap().is_empty());
}

#[test]
fn foreign_folder_and_file_get_suffixes_without_modifying_their_contents() {
    let dir = Directory::new();
    fs::create_dir(dir.0.join("Wakacje")).unwrap();
    fs::write(dir.0.join("Wakacje/marker"), b"untouched").unwrap();
    fs::write(dir.0.join("Wakacje (2)"), b"untouched").unwrap();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    assert_eq!(
        albums
            .folder(
                &CountingDisk::default(),
                &Events::default(),
                &dir.0,
                SubfolderLayout::ByAlbum,
                &request(1, &[])
            )
            .unwrap(),
        "Wakacje (3)"
    );
    assert_eq!(
        fs::read(dir.0.join("Wakacje/marker")).unwrap(),
        b"untouched"
    );
    assert_eq!(fs::read(dir.0.join("Wakacje (2)")).unwrap(), b"untouched");
}

#[test]
fn known_folder_replaced_by_file_is_rejected_without_writing_the_map() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let disk = CountingDisk::default();
    let events = Events::default();
    let mut request = request(1, &[]);
    albums
        .folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request)
        .unwrap();
    fs::remove_dir(dir.0.join("Wakacje")).unwrap();
    fs::write(dir.0.join("Wakacje"), b"untouched").unwrap();
    request.album.name = "Changed".into();
    assert_eq!(
        albums.folder(&disk, &events, &dir.0, SubfolderLayout::ByAlbum, &request),
        Err(ErrorCode::C3.into())
    );
    assert_eq!(disk.writes.get(), 1);
    assert_eq!(fs::read(dir.0.join("Wakacje")).unwrap(), b"untouched");
    assert!(events.0.lock().unwrap().is_empty());
}

#[test]
fn open_rejects_duplicate_folders_and_data_directory_but_preserves_distinct_names() {
    let dir = Directory::new();
    for (first, second, accepted) in [
        ("Wakacje", "WAKACJE", false),
        ("Łódź", "ŁÓDŹ", false),
        ("οδος", "οδοσ", false),
        ("Straße", "Strasse", true),
        (".CIEMNIA", "Other", false),
        (".CIEMNIA. ", "Other", false),
        ("Wakacje.", "Other", false),
        ("COM¹", "Other", false),
    ] {
        let entries = serde_json::json!({"a": {"relative_folder": first, "last_name": first}, "b": {"relative_folder": second, "last_name": second}});
        fs::write(
            dir.0.join("albums.json"),
            serde_json::to_vec(&entries).unwrap(),
        )
        .unwrap();
        let result = AlbumFolders::open(&dir.0);
        if accepted {
            assert!(result.is_ok());
        } else {
            assert!(matches!(result, Err(StorageError::Protocol(ErrorCode::C6))));
        }
    }
}

#[test]
fn date_layouts_reject_unicode_digits_without_panicking() {
    let dir = Directory::new();
    let mut albums = AlbumFolders::open(&dir.0).unwrap();
    let mut request = request(1, &[]);
    for layout in [SubfolderLayout::YearMonth, SubfolderLayout::YearMonthDay] {
        for date in ["２０２６-10-13", "2026-١٠-13", "2026-10-💡", "2026-02-30"] {
            request.taken_local_date = date.into();
            assert_eq!(
                albums.folder(
                    &CountingDisk::default(),
                    &Events::default(),
                    &dir.0,
                    layout,
                    &request
                ),
                Err(ErrorCode::X1.into())
            );
        }
    }
}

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
