#[allow(dead_code)]
mod storage_support;
use ciemnia_core::{secrets::*, server::*, storage::*};
use std::{
    fs, io,
    path::Path,
    sync::{
        Arc,
        atomic::{AtomicUsize, Ordering},
    },
};
use storage_support::{Directory, TestDisk};

struct TestProtection;
impl SecretProtection for TestProtection {
    fn protect(&self, bytes: &[u8]) -> io::Result<Vec<u8>> {
        Ok(b"TEST-ONLY"
            .iter()
            .copied()
            .chain(bytes.iter().map(|byte| byte ^ 0x5a))
            .collect())
    }
    fn unprotect(&self, bytes: &[u8]) -> io::Result<Vec<u8>> {
        let bytes = bytes
            .strip_prefix(b"TEST-ONLY")
            .ok_or(io::ErrorKind::InvalidData)?;
        Ok(bytes.iter().map(|byte| byte ^ 0x5a).collect())
    }
}

fn store(path: &Path) -> SecretFiles<TestProtection> {
    SecretFiles::open(path, Box::new(TestDisk::default()), TestProtection).unwrap()
}

fn device() -> PairedDevice {
    PairedDevice {
        device_id: "00000000-0000-4000-8000-000000000001".into(),
        device_name: "Telefon testowy".into(),
        token_hash: [0x42; 32],
        paired_at: "2026-10-10T12:34:56.789Z".into(),
    }
}

#[test]
fn certificate_and_protected_key_survive_restart_without_regeneration() {
    let directory = Directory::new();
    let first = ServerIdentity::load_or_create(&mut store(&directory.0)).unwrap();
    let second = ServerIdentity::load_or_create(&mut store(&directory.0)).unwrap();
    assert_eq!(first.certificate_der, second.certificate_der);
    assert_eq!(first.ciemnia_id, second.ciemnia_id);
    let key = store(&directory.0).load_identity().unwrap().unwrap();
    let encrypted = fs::read(directory.0.join("cert/private-key.dpapi")).unwrap();
    assert!(
        !encrypted
            .windows(key.private_key.secret_pkcs8_der().len())
            .any(|part| part == key.private_key.secret_pkcs8_der())
    );
    assert!(directory.0.join("logs").is_dir());
    assert!(!directory.0.join("cert.pending").exists());
    assert!(store(&directory.0).save_identity(&key).is_err());
}

#[test]
fn device_replacement_and_forgetting_are_durable_without_a_plain_token() {
    let directory = Directory::new();
    assert!(store(&directory.0).load_device().unwrap().is_none());
    store(&directory.0).save_device(Some(&device())).unwrap();
    let mut replacement = device();
    replacement.device_id = "00000000-0000-4000-8000-000000000002".into();
    replacement.device_name = "Drugi telefon".into();
    replacement.token_hash = [0x24; 32];
    store(&directory.0).save_device(Some(&replacement)).unwrap();
    let actual = store(&directory.0).load_device().unwrap().unwrap();
    assert_eq!(actual.device_id, replacement.device_id);
    assert_eq!(actual.token_hash, replacement.token_hash);
    let json = fs::read_to_string(directory.0.join("device.json")).unwrap();
    assert!(json.contains("tokenHash"));
    assert!(!json.contains("deviceToken"));
    store(&directory.0).save_device(None).unwrap();
    assert!(store(&directory.0).load_device().unwrap().is_none());
}

#[test]
fn corrupt_device_is_an_error_without_backup_or_data_loss() {
    let directory = Directory::new();
    for bytes in [b"{".as_slice(), b"{}", b"[]"] {
        fs::write(directory.0.join("device.json"), bytes).unwrap();
        assert!(store(&directory.0).load_device().is_err());
        assert_eq!(fs::read(directory.0.join("device.json")).unwrap(), bytes);
    }
    let mut invalid = device();
    invalid.device_id = "invalid".into();
    assert!(store(&directory.0).save_device(Some(&invalid)).is_err());
    invalid = device();
    invalid.paired_at = "invalid".into();
    assert!(store(&directory.0).save_device(Some(&invalid)).is_err());
    assert!(!directory.0.join("device.json.bak").exists());
    invalid = device();
    invalid.device_name = "   ".into();
    assert!(store(&directory.0).save_device(Some(&invalid)).is_err());
}

#[test]
fn corrupt_or_missing_identity_parts_stop_startup_without_replacement() {
    for part in ["certificate.der", "private-key.dpapi"] {
        for remove in [false, true] {
            let directory = Directory::new();
            ServerIdentity::load_or_create(&mut store(&directory.0)).unwrap();
            let path = directory.0.join("cert").join(part);
            if remove {
                fs::remove_file(&path).unwrap();
            } else {
                fs::write(&path, b"corrupt").unwrap();
            }
            assert!(ServerIdentity::load_or_create(&mut store(&directory.0)).is_err());
            if !remove {
                assert_eq!(fs::read(path).unwrap(), b"corrupt");
            }
            assert!(!directory.0.join("cert.pending").exists());
        }
    }
}

struct FaultDisk {
    moves: Arc<AtomicUsize>,
    boundary: usize,
    after: bool,
}
impl DiskOps for FaultDisk {
    fn free_bytes(&self, _: &Path) -> io::Result<u64> {
        Ok(u64::MAX)
    }
    fn hide_directory(&self, _: &Path) -> io::Result<()> {
        Ok(())
    }
    fn move_file(&self, source: &Path, target: &Path, replace: bool) -> io::Result<()> {
        let failed = self.moves.fetch_add(1, Ordering::Relaxed) + 1 == self.boundary;
        if failed && !self.after {
            return Err(io::ErrorKind::Interrupted.into());
        }
        TestDisk::default().move_file(source, target, replace)?;
        if failed {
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
fn identity_recovers_at_six_publish_boundaries_or_refuses_incomplete_data() {
    for boundary in 1..=3 {
        for after in [false, true] {
            let directory = Directory::new();
            let source = directory.0.join("seed");
            let expected = ServerIdentity::load_or_create(&mut store(&source)).unwrap();
            let identity = store(&source).load_identity().unwrap().unwrap();
            let target = directory.0.join("data");
            let mut fault = SecretFiles::open(
                &target,
                Box::new(FaultDisk {
                    moves: Arc::new(AtomicUsize::new(0)),
                    boundary,
                    after,
                }),
                TestProtection,
            )
            .unwrap();
            assert!(fault.save_identity(&identity).is_err());
            let loaded = ServerIdentity::load_or_create(&mut store(&target));
            if boundary == 3 || boundary == 2 && after {
                assert_eq!(loaded.unwrap().certificate_der, expected.certificate_der);
                assert!(!target.join("cert.pending").exists());
            } else {
                assert!(loaded.is_err());
                assert!(target.join("cert.pending").exists());
                assert!(!target.join("cert").exists());
            }
        }
    }
}

#[test]
fn device_failure_preserves_previous_pairing_and_can_be_retried() {
    let directory = Directory::new();
    store(&directory.0).save_device(Some(&device())).unwrap();
    let mut fault = SecretFiles::open(
        &directory.0,
        Box::new(FaultDisk {
            moves: Arc::new(AtomicUsize::new(0)),
            boundary: 1,
            after: false,
        }),
        TestProtection,
    )
    .unwrap();
    assert!(fault.save_device(None).is_err());
    assert_eq!(
        store(&directory.0)
            .load_device()
            .unwrap()
            .unwrap()
            .device_id,
        device().device_id
    );
    fault.save_device(None).unwrap();
    assert!(store(&directory.0).load_device().unwrap().is_none());
}

#[test]
fn oversized_secrets_are_errors_and_are_never_silently_recreated() {
    let directory = Directory::new();
    fs::write(directory.0.join("device.json"), vec![b' '; 16385]).unwrap();
    assert!(store(&directory.0).load_device().is_err());
    ServerIdentity::load_or_create(&mut store(&directory.0)).unwrap();
    fs::write(directory.0.join("cert/certificate.der"), vec![0; 65537]).unwrap();
    assert!(ServerIdentity::load_or_create(&mut store(&directory.0)).is_err());
}
