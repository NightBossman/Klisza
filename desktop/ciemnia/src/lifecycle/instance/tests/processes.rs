use super::super::*;
use std::{
    fs,
    os::windows::process::CommandExt,
    path::PathBuf,
    process::{Child, Command, Stdio},
    sync::atomic::{AtomicU32, Ordering},
};

struct Probe {
    child: Child,
    name: String,
    root: PathBuf,
}
impl Probe {
    fn new(mode: &str) -> Self {
        static NEXT: AtomicU32 = AtomicU32::new(0);
        let name = format!(
            "CiemniaProcessTest.{}.{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        );
        let ready_name = wide(&format!("Local\\{name}.Ready"));
        let ready = HandleOwner(unsafe { CreateEventW(ptr::null(), 0, 0, ready_name.as_ptr()) });
        assert!(!ready.0.is_null());
        let root = std::env::temp_dir().join(&name);
        fs::create_dir_all(&root).unwrap();
        if mode == "runtime" {
            fs::create_dir_all(root.join("data")).unwrap();
            fs::write(root.join("data/welcome.sent"), b"").unwrap();
        }
        let child = Command::new(std::env::current_exe().unwrap())
            .args([
                "--exact",
                "lifecycle::instance::tests::processes::process_helper",
                "--nocapture",
            ])
            .env("CIEMNIA_LIFECYCLE_PROBE", &name)
            .env("CIEMNIA_LIFECYCLE_MODE", mode)
            .env("CIEMNIA_LIFECYCLE_ROOT", &root)
            .creation_flags(0x0800_0000)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .spawn()
            .unwrap();
        let probe = Self { child, name, root };
        assert_eq!(
            unsafe { WaitForSingleObject(ready.0, 5000) },
            0,
            "probe failed to start"
        );
        probe
    }
    fn finish(&mut self) {
        use std::os::windows::io::AsRawHandle;
        assert_eq!(
            unsafe { WaitForSingleObject(self.child.as_raw_handle(), 3000) },
            0
        );
        assert!(self.child.wait().unwrap().success());
    }
}
impl Drop for Probe {
    fn drop(&mut self) {
        let _ = self.child.kill();
        let _ = self.child.wait();
        fs::remove_dir_all(&self.root).unwrap();
    }
}
fn ready(name: &str) {
    let event =
        HandleOwner(unsafe { OpenEventW(2, 0, wide(&format!("Local\\{name}.Ready")).as_ptr()) });
    assert!(!event.0.is_null());
    assert_ne!(unsafe { SetEvent(event.0) }, 0);
}
#[test]
fn process_helper() {
    let Ok(name) = std::env::var("CIEMNIA_LIFECYCLE_PROBE") else {
        return;
    };
    let mode = std::env::var("CIEMNIA_LIFECYCLE_MODE").unwrap();
    let instance = NamedMutex::acquire(&format!("Local\\{name}.Instance"), 0)
        .unwrap()
        .unwrap();
    let endpoint = Endpoint::new(&name).unwrap();
    if mode == "runtime" {
        let root = PathBuf::from(std::env::var_os("CIEMNIA_LIFECYCLE_ROOT").unwrap());
        let paths = crate::app_data::AppPaths {
            install_root: root.join("install"),
            data_root: root.join("data"),
            pictures_root: root.join("pictures"),
            one_drive_roots: vec![],
        };
        let mut runtime = crate::runtime::Runtime::with_discovery(
            paths,
            Box::new(ciemnia_core::discovery::NoDiscovery),
            Some(0),
        )
        .unwrap();
        runtime.attach_lifecycle(endpoint);
        ready(&name);
        runtime.run().unwrap();
        return;
    }
    ready(&name);
    loop {
        if endpoint.take_duplicate() {
            break;
        }
        if let Some(request) = endpoint.take_update() {
            match mode.as_str() {
                "idle" => break,
                "busy" => signal_busy(request),
                "timeout" => {}
                _ => panic!("unknown probe mode"),
            }
        }
        crate::platform::next_message().unwrap();
    }
    drop(endpoint);
    drop(instance);
    if mode == "idle" {
        std::thread::sleep(Duration::from_millis(100));
    }
}
#[test]
fn duplicate_message_crosses_process_boundary_and_does_not_take_instance_mutex() {
    let mut probe = Probe::new("duplicate");
    assert!(
        NamedMutex::acquire(&format!("Local\\{}.Instance", probe.name), 0)
            .unwrap()
            .is_none()
    );
    notify_existing(&probe.name).unwrap();
    probe.finish();
    assert!(
        NamedMutex::acquire(&format!("Local\\{}.Instance", probe.name), 0)
            .unwrap()
            .is_some()
    );
}
#[test]
fn idle_update_waits_for_process_exit_after_mutex_release() {
    let mut probe = Probe::new("idle");
    let start = Instant::now();
    assert!(request_update_with_timeout(&probe.name, 3000).unwrap());
    assert!(start.elapsed() >= Duration::from_millis(80));
    probe.finish();
}
#[test]
fn busy_response_and_update_timeout_leave_process_alive() {
    for mode in ["busy", "timeout"] {
        let mut probe = Probe::new(mode);
        let start = Instant::now();
        let result = request_update_with_timeout(&probe.name, 150);
        if mode == "busy" {
            assert!(!result.unwrap());
        } else {
            assert_eq!(result.unwrap_err().kind(), io::ErrorKind::TimedOut);
            assert!(start.elapsed() < Duration::from_secs(2));
        }
        assert!(probe.child.try_wait().unwrap().is_none());
        notify_existing(&probe.name).unwrap();
        probe.finish();
    }
}
#[test]
fn native_runtime_accepts_idle_update_and_releases_all_process_resources() {
    let mut probe = Probe::new("runtime");
    assert!(request_update(&probe.name).unwrap());
    probe.finish();
    assert!(probe.root.join("data/welcome.sent").exists());
    assert!(probe.root.join("data/cert").exists());
}
