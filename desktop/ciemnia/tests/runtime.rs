#![cfg(windows)]
use ciemnia::disk::WindowsDisk;
use ciemnia::{
    app_data::AppPaths,
    runtime::Runtime,
    tray::{TrayStatus, menu::MenuAction},
};
use ciemnia_core::{
    config::{ConfigStore, NotificationMode},
    discovery::NoDiscovery,
    protocol::SubfolderLayout,
};
use std::{
    fs,
    path::PathBuf,
    ptr,
    sync::atomic::{AtomicU64, Ordering},
    time::{Duration, Instant},
};

struct Directory(PathBuf);
impl Directory {
    fn new() -> Self {
        static NEXT: AtomicU64 = AtomicU64::new(0);
        let path = std::env::temp_dir().join(format!(
            "ciemnia-runtime-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&path).unwrap();
        Self(path)
    }
    fn paths(&self) -> AppPaths {
        AppPaths {
            install_root: self.0.join("install"),
            data_root: self.0.join("data"),
            pictures_root: self.0.join("Pictures"),
            one_drive_roots: vec![],
        }
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

#[link(name = "user32")]
unsafe extern "system" {
    fn PeekMessageW(
        message: *mut ciemnia::platform::Message,
        window: *mut std::ffi::c_void,
        minimum: u32,
        maximum: u32,
        remove: u32,
    ) -> i32;
    fn DispatchMessageW(message: *const ciemnia::platform::Message) -> isize;
}
fn pump() -> usize {
    let mut count = 0;
    let mut message = ciemnia::platform::Message::default();
    while unsafe { PeekMessageW(&mut message, ptr::null_mut(), 0, 0, 1) } != 0 {
        unsafe { DispatchMessageW(&message) };
        count += 1;
        assert!(count < 100, "UI must become idle");
    }
    count
}
fn settle(runtime: &mut Runtime) {
    let end = Instant::now() + Duration::from_secs(5);
    loop {
        pump();
        runtime.process().unwrap();
        if !runtime.busy() {
            break;
        }
        assert!(Instant::now() < end);
        std::thread::sleep(Duration::from_millis(1));
    }
}

#[test]
fn composed_process_persists_menu_choices_and_returns_to_idle_without_self_wakeups() {
    let dir = Directory::new();
    let mut runtime = Runtime::with_discovery(dir.paths(), Box::new(NoDiscovery), Some(0)).unwrap();
    assert_eq!(runtime.status(), TrayStatus::Unpaired);
    for action in [
        MenuAction::Notifications(NotificationMode::Off),
        MenuAction::Layout(SubfolderLayout::YearMonthDay),
        MenuAction::FileLimit(8 << 30),
        MenuAction::Receiving,
    ] {
        runtime.action(action).unwrap();
        settle(&mut runtime);
    }
    assert_eq!(runtime.status(), TrayStatus::Paused);
    let paths = dir.paths();
    let store = ConfigStore::open(
        &paths.data_root,
        &paths.pictures_root,
        Box::new(WindowsDisk),
    )
    .unwrap();
    assert_eq!(&store.load().unwrap().config, runtime.config());
    for _ in 0..5 {
        pump();
        runtime.process().unwrap();
        std::thread::sleep(Duration::from_millis(5));
    }
    pump();
    runtime.process().unwrap();
    assert_eq!(pump(), 0);
    drop(runtime);
    let restarted = Runtime::with_discovery(dir.paths(), Box::new(NoDiscovery), Some(0)).unwrap();
    assert_eq!(restarted.status(), TrayStatus::Paused);
    assert_eq!(restarted.config().max_file_bytes, 8 << 30);
}

#[test]
fn composed_process_shows_folder_failure_and_recovers_through_configuration() {
    let dir = Directory::new();
    let paths = dir.paths();
    let store = ConfigStore::open(
        &paths.data_root,
        &paths.pictures_root,
        Box::new(WindowsDisk),
    )
    .unwrap();
    let mut config = store.load().unwrap().config;
    let blocked = dir.0.join("blocked");
    fs::write(&blocked, b"synthetic").unwrap();
    config.save_root = blocked;
    store.save(&config).unwrap();
    let mut runtime = Runtime::with_discovery(paths, Box::new(NoDiscovery), Some(0)).unwrap();
    assert!(matches!(runtime.status(), TrayStatus::Error(_)));
    config.save_root = dir.0.join("Recovered");
    runtime.configure(config).unwrap();
    settle(&mut runtime);
    assert_eq!(runtime.status(), TrayStatus::Unpaired);
}
