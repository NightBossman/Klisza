use super::*;
use crate::platform::wide;
use std::{
    path::PathBuf,
    process::Command,
    sync::atomic::{AtomicU32, Ordering},
};

struct Fixture {
    root: PathBuf,
    paths: AppPaths,
    key: String,
}
impl Fixture {
    fn new() -> Self {
        static NEXT: AtomicU32 = AtomicU32::new(0);
        let id = format!(
            "{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        );
        let root = std::env::temp_dir().join(format!("ciemnia-uninstall-{id}"));
        let paths = AppPaths {
            install_root: root.join("install space ' 📷"),
            data_root: root.join("data"),
            pictures_root: root.join("pictures"),
            one_drive_roots: vec![],
        };
        for directory in [&paths.install_root, &paths.data_root, &paths.pictures_root] {
            fs::create_dir_all(directory).unwrap();
        }
        Self {
            root,
            paths,
            key: format!("Software\\CiemniaUninstallTest\\{id}"),
        }
    }
    fn autostart(&self) -> Autostart {
        Autostart::testing(self.key.clone())
    }
    fn senders(&self) -> NotificationSenders {
        NotificationSenders::testing(format!("{}-senders", self.key))
    }
    fn populate(&self) {
        for relative in PROGRAM_FILES {
            fs::write(self.paths.install_root.join(relative), b"program").unwrap();
        }
        for relative in DATA_FILES {
            let path = self.paths.data_root.join(relative);
            fs::create_dir_all(path.parent().unwrap()).unwrap();
            fs::write(&path, b"metadata").unwrap();
        }
        self.autostart()
            .set(&self.paths.install_root.join("ciemnia.exe"), true)
            .unwrap();
    }
}
impl Drop for Fixture {
    fn drop(&mut self) {
        let _ = self
            .autostart()
            .set(&self.paths.install_root.join("ciemnia.exe"), false);
        unsafe {
            RegDeleteTreeW(
                0x80000001u32 as i32 as isize as *mut _,
                wide(&format!("{}-senders", self.key)).as_ptr(),
            );
            RegDeleteKeyW(
                0x80000001u32 as i32 as isize as *mut _,
                wide(&self.key).as_ptr(),
            );
            RegDeleteKeyW(
                0x80000001u32 as i32 as isize as *mut _,
                wide("Software\\CiemniaUninstallTest").as_ptr(),
            );
        }
        let _ = fs::remove_dir_all(&self.root);
    }
}
#[test]
fn uninstall_keeps_all_data_without_separate_confirmation() {
    let fixture = Fixture::new();
    fixture.populate();
    remove(
        &fixture.paths,
        false,
        &fixture.autostart(),
        &fixture.senders(),
    )
    .unwrap();
    assert!(!fixture.paths.install_root.exists());
    assert!(
        !fixture
            .autostart()
            .enabled(&fixture.paths.install_root.join("ciemnia.exe"))
            .unwrap()
    );
    for relative in DATA_FILES {
        assert_eq!(
            fs::read(fixture.paths.data_root.join(relative)).unwrap(),
            b"metadata"
        );
    }
}
#[test]
fn uninstall_forgets_only_the_installed_toast_name_and_removes_its_icon() {
    let fixture = Fixture::new();
    fixture.populate();
    let installed = fixture.paths.install_root.join("ciemnia.exe");
    let other = std::env::current_exe().unwrap();
    let senders = fixture.senders();
    senders.register([1; 16], &installed, None).unwrap();
    senders.register([2; 16], &other, None).unwrap();
    let sender = |guid| {
        format!(
            "{}-senders\\{}",
            fixture.key,
            crate::tray::notification_app_id(&guid)
        )
    };
    assert!(registry_value(&sender([1; 16]), "DisplayName").is_some());
    remove(&fixture.paths, false, &fixture.autostart(), &senders).unwrap();
    assert!(registry_value(&sender([1; 16]), "DisplayName").is_none());
    assert_eq!(
        registry_value(&sender([2; 16]), "CiemniaExecutable").as_deref(),
        Some(other.to_str().unwrap())
    );
    assert!(!fixture.paths.install_root.join("ciemnia.png").exists());
}
fn registry_value(key: &str, name: &str) -> Option<String> {
    let mut data = vec![0u16; 32768];
    let mut size = (data.len() * 2) as u32;
    let result = unsafe {
        RegGetValueW(
            0x80000001u32 as i32 as isize as *mut _,
            wide(key).as_ptr(),
            wide(name).as_ptr(),
            2,
            std::ptr::null_mut(),
            data.as_mut_ptr().cast(),
            &mut size,
        )
    };
    (result == 0).then(|| String::from_utf16(&data[..size as usize / 2 - 1]).unwrap())
}
#[test]
fn confirmed_uninstall_preserves_media_even_inside_application_directories() {
    let fixture = Fixture::new();
    fixture.populate();
    let mut media = Vec::new();
    for root in [
        &fixture.paths.install_root,
        &fixture.paths.data_root,
        &fixture.paths.pictures_root,
        &fixture.paths.data_root.join("logs"),
        &fixture.paths.data_root.join("cert"),
    ] {
        let path = root.join("demo.jpg");
        fs::write(&path, crate::test_media::jpeg_payload(4096)).unwrap();
        media.push(path);
    }
    remove(
        &fixture.paths,
        true,
        &fixture.autostart(),
        &fixture.senders(),
    )
    .unwrap();
    for relative in DATA_FILES {
        assert!(!fixture.paths.data_root.join(relative).exists());
    }
    for path in media {
        assert_eq!(
            fs::read(path).unwrap(),
            crate::test_media::jpeg_payload(4096)
        );
    }
    remove(
        &fixture.paths,
        true,
        &fixture.autostart(),
        &fixture.senders(),
    )
    .unwrap();
}
#[test]
fn confirmed_uninstall_removes_empty_data_directory() {
    let fixture = Fixture::new();
    fixture.populate();
    remove(
        &fixture.paths,
        true,
        &fixture.autostart(),
        &fixture.senders(),
    )
    .unwrap();
    assert!(!fixture.paths.data_root.exists());
    assert!(!fixture.paths.install_root.exists());
}
#[test]
fn installed_executable_is_removed_after_its_process_exits() {
    let fixture = Fixture::new();
    let copy = fixture.paths.install_root.join("ciemnia.exe");
    fs::copy(std::env::current_exe().unwrap(), &copy).unwrap();
    let result = Command::new(&copy)
        .args([
            "--exact",
            "lifecycle::uninstall::tests::self_unlink_helper",
            "--nocapture",
        ])
        .env("CIEMNIA_SELF_UNLINK_TEST", "1")
        .output()
        .unwrap();
    assert!(
        result.status.success(),
        "{} {}",
        String::from_utf8_lossy(&result.stdout),
        String::from_utf8_lossy(&result.stderr)
    );
    let text = String::from_utf8(result.stdout).unwrap();
    let pid = text
        .split_whitespace()
        .find_map(|token| token.strip_prefix("cleanup_pid="))
        .unwrap_or_else(|| panic!("cleanup helper did not print its PID: {text}"))
        .parse()
        .unwrap();
    let helper = unsafe { OpenProcess(0x00100000, 0, pid) };
    if !helper.is_null() {
        assert_eq!(unsafe { WaitForSingleObject(helper, 15_000) }, 0);
        unsafe { CloseHandle(helper) };
    }
    assert!(
        !copy.exists(),
        "{}",
        fs::read_to_string(fixture.root.join("cleanup-output.log")).unwrap_or_default()
    );
    assert!(!fixture.paths.install_root.exists());
}
#[test]
fn self_unlink_helper() {
    if std::env::var_os("CIEMNIA_SELF_UNLINK_TEST").is_none() {
        return;
    }
    let executable = std::env::current_exe().unwrap();
    let child = schedule_program_removal(
        executable.parent().unwrap(),
        std::process::id(),
        &format!("Local\\CiemniaCleanupStartup.{}", std::process::id()),
        &format!("Local\\CiemniaCleanupInstance.{}", std::process::id()),
    )
    .unwrap();
    println!("cleanup_pid={}", child.id());
    drop(child);
}
#[link(name = "kernel32")]
unsafe extern "system" {
    fn OpenProcess(access: u32, inherit: i32, pid: u32) -> *mut std::ffi::c_void;
    fn WaitForSingleObject(handle: *mut std::ffi::c_void, timeout: u32) -> u32;
    fn CloseHandle(handle: *mut std::ffi::c_void) -> i32;
}
#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegDeleteKeyW(key: *mut std::ffi::c_void, subkey: *const u16) -> i32;
    fn RegDeleteTreeW(key: *mut std::ffi::c_void, subkey: *const u16) -> i32;
    fn RegGetValueW(
        key: *mut std::ffi::c_void,
        subkey: *const u16,
        value: *const u16,
        flags: u32,
        kind: *mut u32,
        data: *mut std::ffi::c_void,
        size: *mut u32,
    ) -> i32;
}
