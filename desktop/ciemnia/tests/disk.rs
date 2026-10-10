#![cfg(windows)]
use ciemnia::disk::WindowsDisk;
use ciemnia_core::storage::DiskOps;
use std::{
    fs,
    os::windows::fs::MetadataExt,
    time::{Duration, SystemTime},
};

#[test]
fn native_disk_preserves_files_flushes_metadata_and_sets_both_times() {
    let root = std::env::temp_dir().join(format!("ciemnia-native-disk-{}", std::process::id()));
    fs::create_dir(&root).unwrap();
    let disk = WindowsDisk;
    assert!(disk.free_bytes(&root).unwrap() > 0);
    disk.hide_directory(&root).unwrap();
    assert_ne!(fs::metadata(&root).unwrap().file_attributes() & 2, 0);
    let a = root.join("a");
    let b = root.join("b");
    let c = root.join("c");
    fs::write(&a, b"first").unwrap();
    fs::write(&b, b"second").unwrap();
    assert!(disk.move_file(&a, &b, false).is_err());
    assert_eq!(fs::read(&b).unwrap(), b"second");
    assert!(disk.copy_file(&a, &b).is_err());
    disk.move_file(&a, &b, true).unwrap();
    disk.copy_file(&b, &c).unwrap();
    disk.hard_link(&b, &a).unwrap();
    fs::write(&a, b"linked").unwrap();
    assert_eq!(fs::read(&b).unwrap(), b"linked");
    assert_eq!(fs::read(&c).unwrap(), b"first");
    disk.set_times(&c, 1_700_000_000_123).unwrap();
    let metadata = fs::metadata(&c).unwrap();
    let expected = SystemTime::UNIX_EPOCH + Duration::from_millis(1_700_000_000_123);
    assert_eq!(metadata.modified().unwrap(), expected);
    assert_eq!(metadata.created().unwrap(), expected);
    fs::remove_dir_all(&root).unwrap();
}

#[test]
fn native_directory_rename_preserves_contents_and_refuses_conflicts() {
    let root = std::env::temp_dir().join(format!("ciemnia-native-rename-{}", std::process::id()));
    fs::create_dir(&root).unwrap();
    fs::create_dir(root.join("Old")).unwrap();
    fs::create_dir(root.join("Taken")).unwrap();
    fs::write(root.join("Old/test"), b"old").unwrap();
    fs::write(root.join("Taken/test"), b"taken").unwrap();
    let disk = WindowsDisk;
    assert!(
        disk.move_file(&root.join("Old"), &root.join("Taken"), false)
            .is_err()
    );
    disk.move_file(&root.join("Old"), &root.join("New"), false)
        .unwrap();
    assert_eq!(fs::read(root.join("New/test")).unwrap(), b"old");
    disk.move_file(&root.join("New"), &root.join("new"), false)
        .unwrap();
    assert!(
        fs::read_dir(&root)
            .unwrap()
            .any(|entry| entry.unwrap().file_name() == "new")
    );
    assert_eq!(fs::read(root.join("Taken/test")).unwrap(), b"taken");
    fs::remove_dir_all(root).unwrap();
}
