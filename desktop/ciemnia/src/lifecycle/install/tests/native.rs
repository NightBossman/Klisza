use super::*;
use crate::{network_events::win32::Handle, platform::wide};
use std::{
    ffi::c_void,
    os::windows::{ffi::OsStrExt, io::AsRawHandle},
    ptr,
};

struct NativeFixture {
    fixture: Fixture,
    ready: Handle,
    key: String,
    active: bool,
}
impl NativeFixture {
    fn new() -> Self {
        let fixture = Fixture::new();
        let name = wide(&format!("{}.Ready", fixture.startup));
        let ready = unsafe { CreateEventW(ptr::null(), 0, 0, name.as_ptr()) };
        assert!(!ready.is_null());
        let key = format!(
            "Software\\CiemniaInstallTest\\{}",
            fixture.root.file_name().unwrap().to_string_lossy()
        );
        Self {
            fixture,
            ready,
            key,
            active: false,
        }
    }
    fn start(&mut self) {
        let mut wrapper = Command::new(&self.fixture.source)
            .args([
                "--exact",
                "lifecycle::install::tests::native::bootstrap_process_helper",
                "--nocapture",
            ])
            .env("CIEMNIA_INSTALL_TEST_ROOT", &self.fixture.root)
            .env("CIEMNIA_INSTALL_TEST_INSTANCE", &self.fixture.instance)
            .env("CIEMNIA_INSTALL_TEST_STARTUP", &self.fixture.startup)
            .env("CIEMNIA_INSTALL_TEST_KEY", &self.key)
            .creation_flags(0x0800_0000)
            .stdin(Stdio::null())
            .stdout(Stdio::from(
                fs::File::create(self.fixture.root.join("wrapper-output.log")).unwrap(),
            ))
            .stderr(Stdio::from(
                fs::File::create(self.fixture.root.join("wrapper-error.log")).unwrap(),
            ))
            .spawn()
            .unwrap();
        self.active = true;
        assert_eq!(
            unsafe { WaitForSingleObject(self.ready, 10_000) },
            0,
            "installed process did not become ready: {} {} {}",
            fs::read_to_string(self.fixture.root.join("wrapper-output.log")).unwrap_or_default(),
            fs::read_to_string(self.fixture.root.join("wrapper-error.log")).unwrap_or_default(),
            fs::read_to_string(self.fixture.root.join("child-output.log")).unwrap_or_default()
        );
        assert_eq!(
            unsafe { WaitForSingleObject(wrapper.as_raw_handle(), 5000) },
            0
        );
        assert!(wrapper.wait().unwrap().success());
    }
    fn autostart(&self) -> Autostart {
        Autostart::testing(self.key.clone())
    }
}
impl Drop for NativeFixture {
    fn drop(&mut self) {
        if self.active {
            let _ = request_update(&self.fixture.instance);
        }
        let _ = self.autostart().set(&self.fixture.target(), false);
        unsafe {
            RegDeleteKeyW(HKCU, wide(&self.key).as_ptr());
            RegDeleteKeyW(HKCU, wide("Software\\CiemniaInstallTest").as_ptr());
            CloseHandle(self.ready);
        }
    }
}
const HKCU: Handle = 0x80000001u32 as i32 as isize as Handle;

#[test]
fn uninstall_stop_waits_for_the_receiver_process_and_preserves_data() {
    let mut native = NativeFixture::new();
    fs::copy(std::env::current_exe().unwrap(), &native.fixture.source).unwrap();
    native.start();
    let config = native.fixture.paths.data_root.join("config.toml");
    let before = fs::read(&config).unwrap();
    request_stop(&native.fixture.instance).unwrap();
    native.active = false;
    assert!(
        NamedMutex::acquire(&native.fixture.instance, 0)
            .unwrap()
            .is_some()
    );
    assert_eq!(fs::read(config).unwrap(), before);
}

#[test]
fn bootstrap_process_helper() {
    let Some(root) = std::env::var_os("CIEMNIA_INSTALL_TEST_ROOT") else {
        return;
    };
    let root = PathBuf::from(root);
    let instance_name = std::env::var("CIEMNIA_INSTALL_TEST_INSTANCE").unwrap();
    let startup_name = std::env::var("CIEMNIA_INSTALL_TEST_STARTUP").unwrap();
    let paths = AppPaths {
        install_root: root.join("install"),
        data_root: root.join("data"),
        pictures_root: root.join("pictures"),
        one_drive_roots: vec![],
    };
    let mut host = NativeHost {
        autostart: Autostart::testing(std::env::var("CIEMNIA_INSTALL_TEST_KEY").unwrap()),
        window_name: instance_name.clone(),
    };
    let source = std::env::current_exe().unwrap();
    let Bootstrap::Start {
        instance: _instance,
        startup,
    } = bootstrap_with(
        &source,
        &paths,
        Version::read(&source).unwrap(),
        &instance_name,
        &startup_name,
        &mut host,
    )
    .unwrap()
    else {
        return;
    };
    let mut runtime = crate::runtime::Runtime::with_discovery(
        paths,
        Box::new(ciemnia_core::discovery::NoDiscovery),
        Some(0),
    )
    .unwrap();
    runtime.attach_lifecycle(Endpoint::new(&instance_name).unwrap());
    drop(startup);
    let ready = unsafe { OpenEventW(2, 0, wide(&format!("{startup_name}.Ready")).as_ptr()) };
    assert!(!ready.is_null());
    unsafe {
        SetEvent(ready);
        CloseHandle(ready);
    }
    runtime.run().unwrap();
}

#[test]
fn actual_executable_installs_relaunches_and_updates_with_scoped_autostart() {
    let mut native = NativeFixture::new();
    fs::copy(std::env::current_exe().unwrap(), &native.fixture.source).unwrap();
    set_version(&native.fixture.source, OLD);
    assert_eq!(Version::read(&native.fixture.source).unwrap(), OLD);
    native.start();
    assert_eq!(Version::read(&native.fixture.target()).unwrap(), OLD);
    assert!(
        native
            .autostart()
            .enabled(&native.fixture.target())
            .unwrap()
    );
    let certificate =
        fs::read(native.fixture.paths.data_root.join("cert/certificate.der")).unwrap();
    let encrypted_key = fs::read(
        native
            .fixture
            .paths
            .data_root
            .join("cert/private-key.dpapi"),
    )
    .unwrap();
    crate::app_data::mark_welcome_sent(&native.fixture.paths.data_root).unwrap();
    native
        .autostart()
        .set(&native.fixture.target(), false)
        .unwrap();
    fs::copy(std::env::current_exe().unwrap(), &native.fixture.source).unwrap();
    native.start();
    assert_eq!(
        Version::read(&native.fixture.target()).unwrap(),
        Version::current()
    );
    assert!(
        !native
            .autostart()
            .enabled(&native.fixture.target())
            .unwrap()
    );
    assert_eq!(
        fs::read(native.fixture.paths.data_root.join("cert/certificate.der")).unwrap(),
        certificate
    );
    assert_eq!(
        fs::read(
            native
                .fixture
                .paths
                .data_root
                .join("cert/private-key.dpapi")
        )
        .unwrap(),
        encrypted_key
    );
    assert!(native.fixture.paths.data_root.join("welcome.sent").exists());
    native.fixture.no_staging();
    assert!(request_update(&native.fixture.instance).unwrap());
    native.active = false;
}

fn set_version(path: &Path, version: Version) {
    let path: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
    let module = unsafe { LoadLibraryExW(path.as_ptr(), ptr::null_mut(), 2) };
    assert!(!module.is_null());
    let kind = 16usize as *const u16;
    let name = ptr::without_provenance::<u16>(1);
    let mut language = 0u16;
    assert_ne!(
        unsafe {
            EnumResourceLanguagesW(
                module,
                kind,
                name,
                Some(resource_language),
                (&mut language as *mut u16) as isize,
            )
        },
        0
    );
    let resource = unsafe { FindResourceW(module, name, kind) };
    assert!(!resource.is_null());
    let size = unsafe { SizeofResource(module, resource) } as usize;
    let raw = unsafe { LockResource(LoadResource(module, resource)) };
    assert!(!raw.is_null());
    let mut bytes = unsafe { std::slice::from_raw_parts(raw.cast::<u8>(), size) }.to_vec();
    unsafe { FreeLibrary(module) };
    let fixed = bytes
        .windows(4)
        .position(|bytes| bytes == [0xbd, 0x04, 0xef, 0xfe])
        .unwrap();
    let ms = (u32::from(version.0[0]) << 16) | u32::from(version.0[1]);
    let ls = (u32::from(version.0[2]) << 16) | u32::from(version.0[3]);
    for (offset, word) in [(8, ms), (12, ls), (16, ms), (20, ls)] {
        bytes[fixed + offset..fixed + offset + 4].copy_from_slice(&word.to_le_bytes());
    }
    let update = unsafe { BeginUpdateResourceW(path.as_ptr(), 0) };
    assert!(!update.is_null());
    let success = unsafe {
        UpdateResourceW(
            update,
            kind,
            name,
            language,
            bytes.as_mut_ptr().cast(),
            bytes.len() as u32,
        )
    };
    let ended = unsafe { EndUpdateResourceW(update, i32::from(success == 0)) };
    assert_ne!(success, 0);
    assert_ne!(ended, 0);
}
unsafe extern "system" fn resource_language(
    _: Handle,
    _: *const u16,
    _: *const u16,
    language: u16,
    parameter: isize,
) -> i32 {
    unsafe {
        *(parameter as *mut u16) = language;
    }
    1
}
#[link(name = "kernel32")]
unsafe extern "system" {
    fn CreateEventW(security: *const c_void, manual: i32, initial: i32, name: *const u16)
    -> Handle;
    fn OpenEventW(access: u32, inherit: i32, name: *const u16) -> Handle;
    fn SetEvent(event: Handle) -> i32;
    fn CloseHandle(handle: Handle) -> i32;
    fn WaitForSingleObject(handle: Handle, timeout: u32) -> u32;
    fn LoadLibraryExW(path: *const u16, file: Handle, flags: u32) -> Handle;
    fn EnumResourceLanguagesW(
        module: Handle,
        kind: *const u16,
        name: *const u16,
        callback: Option<
            unsafe extern "system" fn(Handle, *const u16, *const u16, u16, isize) -> i32,
        >,
        parameter: isize,
    ) -> i32;
    fn FindResourceW(module: Handle, name: *const u16, kind: *const u16) -> Handle;
    fn SizeofResource(module: Handle, resource: Handle) -> u32;
    fn LoadResource(module: Handle, resource: Handle) -> Handle;
    fn LockResource(resource: Handle) -> *mut c_void;
    fn FreeLibrary(module: Handle) -> i32;
    fn BeginUpdateResourceW(path: *const u16, delete: i32) -> Handle;
    fn UpdateResourceW(
        update: Handle,
        kind: *const u16,
        name: *const u16,
        language: u16,
        data: *mut c_void,
        size: u32,
    ) -> i32;
    fn EndUpdateResourceW(update: Handle, discard: i32) -> i32;
}
#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegDeleteKeyW(key: Handle, subkey: *const u16) -> i32;
}
