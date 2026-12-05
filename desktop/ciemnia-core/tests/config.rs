#[allow(dead_code)]
mod storage_support;

use ciemnia_core::{config::*, data::atomic_write, protocol::SubfolderLayout, storage::*};
use std::{
    fs, io,
    path::Path,
    sync::{
        Arc,
        atomic::{AtomicU8, Ordering},
    },
};
use storage_support::{Directory, TestDisk};

fn store(directory: &Directory) -> ConfigStore {
    ConfigStore::open(
        &directory.0.join("data"),
        &directory.0.join("Pictures"),
        Box::new(TestDisk::default()),
    )
    .unwrap()
}

#[test]
fn first_start_persists_all_defaults_and_redirected_pictures() {
    let directory = Directory::new();
    let loaded = store(&directory).load().unwrap();
    assert!(loaded.created && !loaded.recovered);
    assert_eq!(
        loaded.config,
        Config::defaults(&directory.0.join("Pictures"))
    );
    assert!(loaded.config.receiving);
    assert_eq!(loaded.config.subfolder_layout, SubfolderLayout::ByAlbum);
    assert_eq!(
        loaded.config.notifications,
        NotificationMode::CompletionOnly
    );
    assert_eq!(loaded.config.max_file_bytes, 4 << 30);
    assert_eq!(loaded.config.duplicate_strategy, DuplicateStrategy::Copy);
    assert_eq!(loaded.config.preferred_port, 50850);
    let loaded = store(&directory).load().unwrap();
    assert!(!loaded.created && !loaded.recovered);
}

#[test]
fn settings_survive_restart_including_unicode_and_windows_escaping() {
    let directory = Directory::new();
    let mut config = store(&directory).load().unwrap().config;
    for layout in [
        SubfolderLayout::None,
        SubfolderLayout::YearMonth,
        SubfolderLayout::YearMonthDay,
        SubfolderLayout::ByAlbum,
    ] {
        for notifications in [
            NotificationMode::All,
            NotificationMode::CompletionOnly,
            NotificationMode::Off,
        ] {
            config.receiving = false;
            config.save_root = directory.0.join("Zdjęcia ' rodzina");
            config.subfolder_layout = layout;
            config.notifications = notifications;
            config.max_file_bytes = 8 << 30;
            config.duplicate_strategy = DuplicateStrategy::HardLink;
            config.preferred_port = 65535;
            store(&directory).save(&config).unwrap();
            assert_eq!(store(&directory).load().unwrap().config, config);
        }
    }
}

#[test]
fn partial_config_uses_defaults_but_explicit_empty_root_is_corruption() {
    let directory = Directory::new();
    let store = store(&directory);
    let path = directory.0.join("data/config.toml");
    fs::write(&path, "receiving = false\nnotifications = 'OFF'\n").unwrap();
    let loaded = store.load().unwrap();
    assert!(!loaded.config.receiving);
    assert_eq!(loaded.config.notifications, NotificationMode::Off);
    assert_eq!(
        loaded.config.save_root,
        directory.0.join("Pictures/Ciemnia")
    );
    assert!(!loaded.recovered);
    fs::write(&path, "save_root = ''").unwrap();
    assert!(store.load().unwrap().recovered);
}

#[test]
fn old_default_all_drops_the_start_notice_but_an_explicit_choice_keeps_it() {
    let directory = Directory::new();
    let store = store(&directory);
    let path = directory.0.join("data/config.toml");
    store.load().unwrap();
    fs::write(&path, "notifications = 'ALL'\n").unwrap();
    let loaded = store.load().unwrap();
    assert!(!loaded.recovered);
    assert_eq!(
        loaded.config.notifications,
        NotificationMode::CompletionOnly
    );
    let mut config = loaded.config;
    config.notifications = NotificationMode::All;
    store.save(&config).unwrap();
    assert!(
        fs::read_to_string(&path)
            .unwrap()
            .contains("START_AND_COMPLETION")
    );
    assert_eq!(
        store.load().unwrap().config.notifications,
        NotificationMode::All
    );
}

#[test]
fn corruption_is_backed_up_byte_for_byte_and_signalled_once() {
    let directory = Directory::new();
    let store = store(&directory);
    let path = directory.0.join("data/config.toml");
    for bytes in [
        b"receiving = [".as_slice(),
        &[0xff, 0xfe],
        b"receiving = 'false'",
        b"preferred_port = 0",
        b"max_file_bytes = 0",
        b"save_root = 'relative'",
        b"notifications = 'INVALID'",
        b"receivng = false",
        b"receiving = true\nreceiving = false",
    ] {
        fs::write(&path, bytes).unwrap();
        let loaded = store.load().unwrap();
        assert!(loaded.recovered && !loaded.created);
        assert_eq!(
            loaded.config,
            Config::defaults(&directory.0.join("Pictures"))
        );
        assert_eq!(fs::read(path.with_extension("toml.bak")).unwrap(), bytes);
        assert!(!store.load().unwrap().recovered);
    }
}

#[test]
fn oversized_config_is_preserved_without_unbounded_parsing() {
    let directory = Directory::new();
    let store = store(&directory);
    let bytes = vec![b'#'; 65537];
    fs::write(directory.0.join("data/config.toml"), &bytes).unwrap();
    assert!(store.load().unwrap().recovered);
    assert_eq!(
        fs::read(directory.0.join("data/config.toml.bak")).unwrap(),
        bytes
    );
}

#[test]
fn read_and_backup_failures_do_not_replace_user_config() {
    let directory = Directory::new();
    let store = store(&directory);
    let path = directory.0.join("data/config.toml");
    fs::create_dir(&path).unwrap();
    assert!(store.load().is_err());
    fs::remove_dir(&path).unwrap();
    let original = b"broken = [";
    fs::write(&path, original).unwrap();
    fs::create_dir(path.with_extension("toml.bak")).unwrap();
    assert!(store.load().is_err());
    assert_eq!(fs::read(path).unwrap(), original);
}

struct FailingDisk(Arc<AtomicU8>);
impl DiskOps for FailingDisk {
    fn free_bytes(&self, _: &Path) -> io::Result<u64> {
        Ok(u64::MAX)
    }
    fn hide_directory(&self, _: &Path) -> io::Result<()> {
        Ok(())
    }
    fn move_file(&self, source: &Path, target: &Path, _: bool) -> io::Result<()> {
        let mode = self.0.load(Ordering::Relaxed);
        if mode == 1 {
            return Err(io::ErrorKind::PermissionDenied.into());
        }
        fs::rename(source, target)?;
        if mode == 2 {
            return Err(io::ErrorKind::Interrupted.into());
        }
        Ok(())
    }
    fn copy_file(&self, _: &Path, _: &Path) -> io::Result<()> {
        unreachable!()
    }
    fn hard_link(&self, _: &Path, _: &Path) -> io::Result<()> {
        unreachable!()
    }
    fn set_times(&self, _: &Path, _: i64) -> io::Result<()> {
        unreachable!()
    }
}

#[test]
fn failure_before_or_after_atomic_replace_keeps_a_complete_config() {
    let directory = Directory::new();
    let mode = Arc::new(AtomicU8::new(0));
    let store = ConfigStore::open(
        &directory.0,
        &directory.0,
        Box::new(FailingDisk(mode.clone())),
    )
    .unwrap();
    let old = store.load().unwrap().config;
    let mut new = old.clone();
    new.receiving = false;
    mode.store(1, Ordering::Relaxed);
    assert!(store.save(&new).is_err());
    assert_eq!(store.load().unwrap().config, old);
    mode.store(2, Ordering::Relaxed);
    assert!(store.save(&new).is_err());
    assert_eq!(store.load().unwrap().config, new);
    mode.store(0, Ordering::Relaxed);
    store.save(&new).unwrap();
    assert!(!directory.0.join("config.toml.new").exists());
}

#[test]
fn invalid_settings_are_rejected_before_writing() {
    let directory = Directory::new();
    let store = store(&directory);
    let old = store.load().unwrap().config;
    let mut invalid = old.clone();
    invalid.max_file_bytes = u64::MAX;
    assert!(store.save(&invalid).is_err());
    assert_eq!(store.load().unwrap().config, old);
}

#[cfg(unix)]
#[test]
fn atomic_write_refuses_a_symlink_temporary_file() {
    let directory = Directory::new();
    let target = directory.0.join("config.toml");
    let outside = directory.0.join("untouched");
    fs::write(&outside, b"original").unwrap();
    std::os::unix::fs::symlink(&outside, target.with_extension("toml.new")).unwrap();
    assert!(atomic_write(&TestDisk::default(), &target, b"replacement").is_err());
    assert_eq!(fs::read(outside).unwrap(), b"original");
}

#[test]
fn atomic_write_does_not_trust_stale_temporary_bytes() {
    let directory = Directory::new();
    let path = directory.0.join("data.json");
    fs::write(path.with_extension("json.new"), b"unfinished old write").unwrap();
    atomic_write(&TestDisk::default(), &path, b"new").unwrap();
    assert_eq!(fs::read(path).unwrap(), b"new");
}
