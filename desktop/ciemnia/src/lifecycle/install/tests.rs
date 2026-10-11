use super::*;
use crate::test_media as media;
mod native;
use std::sync::{
    atomic::{AtomicU32, Ordering},
    mpsc,
};
const OLD: Version = Version([0, 1, 0, 0]);
const CURRENT: Version = Version([0, 2, 0, 0]);
const NEWER: Version = Version([0, 10, 0, 0]);

#[derive(Default)]
struct Host {
    launches: Vec<PathBuf>,
    autostart: Vec<bool>,
    notices: Vec<String>,
    notifications: usize,
    stop_called: usize,
    fail_launch: bool,
    fail_autostart: bool,
    stop: Option<Running>,
}
impl InstallHost for Host {
    fn version(&mut self, path: &Path) -> io::Result<Version> {
        match fs::read(path)?.as_slice() {
            b"old" => Ok(OLD),
            b"current" => Ok(CURRENT),
            b"newer" => Ok(NEWER),
            _ => Err(io::ErrorKind::InvalidData.into()),
        }
    }
    fn launch(&mut self, path: &Path) -> io::Result<()> {
        self.launches.push(path.into());
        if self.fail_launch {
            Err(io::ErrorKind::PermissionDenied.into())
        } else {
            Ok(())
        }
    }
    fn autostart(&mut self, _: &Path, enabled: bool) -> io::Result<()> {
        self.autostart.push(enabled);
        if self.fail_autostart {
            Err(io::ErrorKind::PermissionDenied.into())
        } else {
            Ok(())
        }
    }
    fn notify(&mut self) -> io::Result<()> {
        self.notifications += 1;
        Ok(())
    }
    fn stop(&mut self) -> io::Result<bool> {
        self.stop_called += 1;
        if let Some(running) = self.stop.take() {
            drop(running);
            Ok(true)
        } else {
            Ok(false)
        }
    }
    fn notice(&mut self, text: &str) {
        self.notices.push(text.into());
    }
}
struct Fixture {
    root: PathBuf,
    paths: AppPaths,
    source: PathBuf,
    instance: String,
    startup: String,
}
impl Fixture {
    fn new() -> Self {
        static NEXT: AtomicU32 = AtomicU32::new(0);
        let id = format!(
            "{}-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap()
                .as_nanos()
        );
        let root = std::env::temp_dir().join(format!("ciemnia-install-{id}"));
        fs::create_dir_all(root.join("download space 📷")).unwrap();
        let source = root.join("download space 📷/ciemnia.exe");
        fs::write(&source, b"current").unwrap();
        let paths = AppPaths {
            install_root: root.join("install"),
            data_root: root.join("data"),
            pictures_root: root.join("pictures"),
            one_drive_roots: vec![],
        };
        Self {
            root,
            paths,
            source,
            instance: format!("Local\\CiemniaInstallInstance.{id}"),
            startup: format!("Local\\CiemniaInstallStartup.{id}"),
        }
    }
    fn target(&self) -> PathBuf {
        self.paths.install_root.join("ciemnia.exe")
    }
    fn install(&self, bytes: &[u8]) {
        fs::create_dir_all(&self.paths.install_root).unwrap();
        fs::write(self.target(), bytes).unwrap();
    }
    fn boot(&self, host: &mut Host) -> io::Result<Bootstrap> {
        bootstrap_with(
            &self.source,
            &self.paths,
            CURRENT,
            &self.instance,
            &self.startup,
            host,
        )
    }
    fn no_staging(&self) {
        assert!(!self.target().with_extension("exe.new").exists());
        assert!(!self.target().with_extension("exe.previous").exists());
    }
}
impl Drop for Fixture {
    fn drop(&mut self) {
        fs::remove_dir_all(&self.root).unwrap();
    }
}
struct Running {
    stop: Option<mpsc::Sender<()>>,
    worker: Option<std::thread::JoinHandle<()>>,
}
impl Running {
    fn new(name: &str) -> Self {
        let name = name.to_owned();
        let (stop, rx) = mpsc::channel();
        let (ready, prepared) = mpsc::channel();
        let worker = std::thread::spawn(move || {
            let _instance = NamedMutex::acquire(&name, 0).unwrap().unwrap();
            ready.send(()).unwrap();
            rx.recv_timeout(std::time::Duration::from_secs(10)).unwrap();
        });
        prepared.recv().unwrap();
        Self {
            stop: Some(stop),
            worker: Some(worker),
        }
    }
}
impl Drop for Running {
    fn drop(&mut self) {
        self.stop.take().unwrap().send(()).unwrap();
        self.worker.take().unwrap().join().unwrap();
    }
}

#[test]
fn first_install_publishes_registers_and_launches_only_installed_path() {
    let fixture = Fixture::new();
    let mut host = Host::default();
    assert!(matches!(fixture.boot(&mut host).unwrap(), Bootstrap::Done));
    assert_eq!(fs::read(fixture.target()).unwrap(), b"current");
    assert_eq!(host.autostart, [true]);
    assert_eq!(host.launches, [fixture.target()]);
    assert!(!fixture.paths.data_root.exists());
    fixture.no_staging();
}
#[test]
fn equal_version_launches_installed_copy_or_notifies_running_instance() {
    let fixture = Fixture::new();
    fixture.install(b"current");
    let mut host = Host::default();
    fixture.boot(&mut host).unwrap();
    assert_eq!(host.launches, [fixture.target()]);
    let _running = Running::new(&fixture.instance);
    fixture.boot(&mut host).unwrap();
    assert_eq!(host.notifications, 1);
    assert_eq!(host.launches.len(), 1);
    assert!(host.autostart.is_empty());
}
#[test]
fn installed_copy_keeps_both_locks_until_window_is_ready() {
    let mut fixture = Fixture::new();
    fixture.install(b"current");
    fixture.source = fixture.target();
    let Bootstrap::Start { instance, startup } = fixture.boot(&mut Host::default()).unwrap() else {
        panic!("expected installed startup")
    };
    for name in [&fixture.instance, &fixture.startup] {
        let name = name.clone();
        assert!(
            std::thread::spawn(move || NamedMutex::acquire(&name, 0).unwrap().is_none())
                .join()
                .unwrap()
        );
    }
    drop(startup);
    drop(instance);
}
#[test]
fn older_version_never_changes_files_or_contacts_running_instance() {
    let fixture = Fixture::new();
    fixture.install(b"newer");
    let _running = Running::new(&fixture.instance);
    let mut host = Host::default();
    fixture.boot(&mut host).unwrap();
    assert_eq!(host.notices, [strings::INSTALL_OLDER]);
    assert_eq!(fs::read(fixture.target()).unwrap(), b"newer");
    assert!(host.autostart.is_empty() && host.launches.is_empty());
    assert_eq!(host.stop_called + host.notifications, 0);
}
#[test]
fn busy_update_preserves_old_program_and_cleans_staging() {
    let fixture = Fixture::new();
    fixture.install(b"old");
    let _running = Running::new(&fixture.instance);
    let mut host = Host::default();
    fixture.boot(&mut host).unwrap();
    assert_eq!(host.notices, [strings::INSTALL_BUSY]);
    assert_eq!(fs::read(fixture.target()).unwrap(), b"old");
    assert!(host.launches.is_empty() && host.autostart.is_empty());
    fixture.no_staging();
}
#[test]
fn idle_update_waits_for_instance_and_preserves_real_dpapi_identity_and_data() {
    use crate::app_data::AppData;
    use ciemnia_core::server::{PairedDevice, SecretStore, ServerIdentity};
    let fixture = Fixture::new();
    fixture.install(b"old");
    let paths = AppPaths {
        install_root: fixture.paths.install_root.clone(),
        data_root: fixture.paths.data_root.clone(),
        pictures_root: fixture.paths.pictures_root.clone(),
        one_drive_roots: vec![],
    };
    let mut data = AppData::open(paths).unwrap();
    let identity = ServerIdentity::load_or_create(&mut data.secrets).unwrap();
    data.secrets
        .save_device(Some(&PairedDevice {
            device_id: "00000000-0000-4000-8000-000000000001".into(),
            device_name: "Demo phone".into(),
            token_hash: [7; 32],
            paired_at: "2026-10-11T00:00:00Z".into(),
        }))
        .unwrap();
    crate::app_data::mark_welcome_sent(&fixture.paths.data_root).unwrap();
    fs::write(
        fixture.paths.data_root.join("receipts.jsonl"),
        b"demo receipt",
    )
    .unwrap();
    fs::write(fixture.paths.data_root.join("albums.json"), b"demo albums").unwrap();
    fs::create_dir_all(&fixture.paths.pictures_root).unwrap();
    let media = media::jpeg_payload(128);
    fs::write(fixture.paths.pictures_root.join("demo.jpg"), &media).unwrap();
    let config = fs::read(fixture.paths.data_root.join("config.toml")).unwrap();
    let mut host = Host {
        stop: Some(Running::new(&fixture.instance)),
        ..Default::default()
    };
    fixture.boot(&mut host).unwrap();
    assert_eq!(host.stop_called, 1);
    assert_eq!(fs::read(fixture.target()).unwrap(), b"current");
    assert_eq!(host.launches, [fixture.target()]);
    assert!(host.autostart.is_empty());
    let restored = ServerIdentity::load_or_create(&mut data.secrets).unwrap();
    assert_eq!(identity.fingerprint, restored.fingerprint);
    assert_eq!(
        data.secrets.load_device().unwrap().unwrap().token_hash,
        [7; 32]
    );
    assert_eq!(
        fs::read(fixture.paths.data_root.join("config.toml")).unwrap(),
        config
    );
    assert!(fixture.paths.data_root.join("welcome.sent").exists());
    assert_eq!(
        fs::read(fixture.paths.data_root.join("receipts.jsonl")).unwrap(),
        b"demo receipt"
    );
    assert_eq!(
        fs::read(fixture.paths.data_root.join("albums.json")).unwrap(),
        b"demo albums"
    );
    assert_eq!(
        fs::read(fixture.paths.pictures_root.join("demo.jpg")).unwrap(),
        media
    );
    fixture.no_staging();
}
#[test]
fn launch_failure_restores_old_binary_and_first_install_rolls_back_autostart() {
    for installed in [false, true] {
        let fixture = Fixture::new();
        if installed {
            fixture.install(b"old");
        }
        let mut host = Host {
            fail_launch: true,
            ..Default::default()
        };
        assert!(fixture.boot(&mut host).is_err());
        if installed {
            assert_eq!(fs::read(fixture.target()).unwrap(), b"old");
            assert!(host.autostart.is_empty());
        } else {
            assert!(!fixture.target().exists());
            assert_eq!(host.autostart, [true, false]);
        }
        fixture.no_staging();
    }
}
#[test]
fn autostart_failure_and_invalid_staging_never_launch_or_destroy_installed_program() {
    let fixture = Fixture::new();
    let mut host = Host {
        fail_autostart: true,
        ..Default::default()
    };
    assert!(fixture.boot(&mut host).is_err());
    assert!(!fixture.target().exists());
    assert!(host.launches.is_empty());
    assert_eq!(host.autostart, [true]);
    fixture.install(b"old");
    fs::write(&fixture.source, b"invalid").unwrap();
    assert!(fixture.boot(&mut host).is_err());
    assert_eq!(fs::read(fixture.target()).unwrap(), b"old");
    fixture.no_staging();
}
