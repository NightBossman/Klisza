#![cfg(windows)]
use ciemnia::{app_data::*, dpapi::Dpapi};
use ciemnia_core::{secrets::SecretProtection, server::*};
use std::{
    fs,
    path::{Path, PathBuf},
    sync::atomic::{AtomicU64, Ordering},
};

struct Directory(PathBuf);
impl Directory {
    fn new() -> Self {
        static NEXT: AtomicU64 = AtomicU64::new(0);
        let path = std::env::temp_dir().join(format!(
            "ciemnia-config-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&path).unwrap();
        Self(path)
    }
    fn paths(&self, cloud: bool) -> AppPaths {
        AppPaths {
            install_root: self.0.join("install"),
            data_root: self.0.join("data"),
            pictures_root: self.0.join("Pictures"),
            one_drive_roots: if cloud {
                vec![self.0.clone()]
            } else {
                Vec::new()
            },
        }
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

#[test]
fn native_dpapi_round_trip_rejects_tampering_and_plaintext() {
    let bytes = b"synthetic private key material";
    let protected = Dpapi.protect(bytes).unwrap();
    assert_eq!(Dpapi.unprotect(&protected).unwrap(), bytes);
    assert!(!protected.windows(bytes.len()).any(|part| part == bytes));
    let mut corrupt = protected.clone();
    let last = corrupt.len() - 1;
    corrupt[last] ^= 1;
    assert!(Dpapi.unprotect(&corrupt).is_err());
    assert!(Dpapi.unprotect(bytes).is_err());
}

#[test]
fn native_secret_store_keeps_the_same_tls_identity_across_restart() {
    let directory = Directory::new();
    let mut data = AppData::open(directory.paths(false)).unwrap();
    let first = ServerIdentity::load_or_create(&mut data.secrets).unwrap();
    let identity = data.secrets.load_identity().unwrap().unwrap();
    let protected = fs::read(directory.0.join("data/cert/private-key.dpapi")).unwrap();
    assert!(
        !protected
            .windows(identity.private_key.secret_pkcs8_der().len())
            .any(|part| part == identity.private_key.secret_pkcs8_der())
    );
    assert_eq!(
        Dpapi.unprotect(&protected).unwrap(),
        identity.private_key.secret_pkcs8_der()
    );
    data.loaded_config.config.receiving = false;
    data.config_store.save(&data.loaded_config.config).unwrap();
    ciemnia::app_data::mark_welcome_sent(&data.paths.data_root).unwrap();
    drop(data);
    let mut data = AppData::open(directory.paths(false)).unwrap();
    let second = ServerIdentity::load_or_create(&mut data.secrets).unwrap();
    assert_eq!(first.ciemnia_id, second.ciemnia_id);
    assert!(!data.loaded_config.config.receiving);
    assert!(data.notices.is_empty());
}

#[test]
fn welcome_remains_pending_until_accepted_and_is_not_repeated_after_config_reset() {
    let directory = Directory::new();
    for _ in 0..2 {
        let data = AppData::open(directory.paths(false)).unwrap();
        assert_eq!(data.notices, [StartupNotice::Welcome]);
    }
    ciemnia::app_data::mark_welcome_sent(&directory.paths(false).data_root).unwrap();
    ciemnia::app_data::mark_welcome_sent(&directory.paths(false).data_root).unwrap();
    fs::remove_file(directory.0.join("data/config.toml")).unwrap();
    assert!(
        AppData::open(directory.paths(false))
            .unwrap()
            .notices
            .is_empty()
    );
}

#[test]
fn native_startup_prepares_cloud_warning_and_corrupt_config_notice() {
    let directory = Directory::new();
    let first = AppData::open(directory.paths(true)).unwrap();
    assert!(first.save_root_in_onedrive);
    assert_eq!(
        first.notices,
        [StartupNotice::Welcome, StartupNotice::OneDriveSaveRoot]
    );
    ciemnia::app_data::mark_welcome_sent(&first.paths.data_root).unwrap();
    drop(first);
    assert!(
        AppData::open(directory.paths(true))
            .unwrap()
            .notices
            .is_empty()
    );
    fs::write(directory.0.join("data/config.toml"), b"invalid = [").unwrap();
    let recovered = AppData::open(directory.paths(true)).unwrap();
    assert_eq!(
        recovered.notices,
        [
            StartupNotice::ConfigRecovered,
            StartupNotice::OneDriveSaveRoot
        ]
    );
    assert_eq!(
        fs::read(directory.0.join("data/config.toml.bak")).unwrap(),
        b"invalid = ["
    );
}

#[test]
fn cloud_detection_is_case_insensitive_and_respects_directory_boundaries() {
    let root = Path::new("D:\\Cloud Archive");
    assert!(is_within(
        Path::new("d:\\CLOUD ARCHIVE\\Pictures\\Ciemnia"),
        root
    ));
    assert!(is_within(root, root));
    assert!(is_within(
        Path::new("D:/Cloud Archive/Pictures"),
        Path::new("D:\\Cloud Archive\\")
    ));
    assert!(is_within(
        Path::new("\\\\server\\share\\Cloud\\Pictures"),
        Path::new("//SERVER/share/Cloud/")
    ));
    assert!(!is_within(
        Path::new("D:\\Cloud Archive old\\Pictures"),
        root
    ));
    assert!(!is_within(Path::new("D:\\Pictures"), root));
    assert!(!is_within(
        Path::new("D:\\Cloud Archive"),
        Path::new("Cloud Archive")
    ));
}

#[test]
fn warning_follows_the_selected_root_instead_of_the_default_pictures_folder() {
    let directory = Directory::new();
    let mut data = AppData::open(directory.paths(true)).unwrap();
    data.loaded_config.config.save_root = directory.0.with_file_name("outside-cloud-test");
    data.config_store.save(&data.loaded_config.config).unwrap();
    ciemnia::app_data::mark_welcome_sent(&data.paths.data_root).unwrap();
    let data = AppData::open(directory.paths(true)).unwrap();
    assert!(!data.save_root_in_onedrive);
    assert!(data.notices.is_empty());
}
