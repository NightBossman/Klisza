use ciemnia_core::{protocol::*, server::*};
use mock_ciemnia::{cli, secrets::LocalSecrets};

fn options(args: &[&str]) -> cli::Options {
    cli::parse(args.iter().map(|s| s.to_string()))
        .unwrap()
        .unwrap()
}

#[test]
fn parses_all_fault_switches_and_network_options() {
    let value = options(&[
        "--fail",
        "E-C6",
        "--drop-after",
        "0",
        "--wrong-hash",
        "--free-bytes",
        "1",
        "--slow",
        "23",
        "--bind",
        "0.0.0.0",
        "--advertise",
        "10.0.2.2",
        "--port",
        "0",
        "--state-dir",
        "local/test",
        "--name",
        "Pracownia Łódź",
        "--save-root",
        "D:\\Zdjęcia\\Ciemnia",
    ]);
    assert_eq!(value.faults.fail, Some(ErrorCode::C6));
    assert_eq!(value.faults.drop_after, Some(0));
    assert!(value.wrong_hash);
    assert_eq!(value.free_bytes, 1);
    assert_eq!(value.faults.slow.as_millis(), 23);
    assert!(value.bind.is_unspecified());
    assert_eq!(value.port, 0);
    assert_eq!(value.name, "Pracownia Łódź");
    assert_eq!(value.save_root, "D:\\Zdjęcia\\Ciemnia");
    assert_eq!(options(&[]).name, "Mock Ciemnia");
}

#[test]
fn rejects_ambiguous_unsafe_and_overflowing_options() {
    for args in [
        vec!["--fail", "E-N5"],
        vec!["--fail", "E-UNKNOWN"],
        vec!["--slow", "120001"],
        vec!["--slow", "-1"],
        vec!["--free-bytes", "18446744073709551616"],
        vec!["--drop-after", "+1"],
        vec!["--wrong-hash", "--wrong-hash"],
        vec!["--port"],
        vec!["--port", "65536"],
        vec!["--bind", "8.8.8.8"],
        vec!["--advertise", "10.0.2.2"],
        vec!["--state-dir", ""],
        vec!["--name", " "],
        vec!["--name", "Pracownia\n"],
        vec!["--save-root", ""],
        vec!["--unknown", "1"],
    ] {
        assert!(cli::parse(args.into_iter().map(str::to_string)).is_err());
    }
}

#[test]
fn accepts_every_http_error_and_help() {
    for entry in ERROR_CATALOG.iter().filter(|e| e.http_status.is_some()) {
        assert_eq!(
            options(&["--fail", entry.code.as_str()]).faults.fail,
            Some(entry.code)
        );
    }
    assert!(cli::parse(["--help".to_string()]).unwrap().is_none());
}

#[test]
fn test_identity_survives_restart_and_corruption_never_regenerates() {
    let directory =
        std::env::temp_dir().join(format!("mock-ciemnia-secrets-{}", std::process::id()));
    std::fs::create_dir_all(&directory).unwrap();
    let path = directory.join("secrets.json");
    let mut store = LocalSecrets::open(path.clone()).unwrap();
    let identity = ServerIdentity::load_or_create(&mut store).unwrap();
    let device = PairedDevice {
        device_id: "93f04688-509c-4d9b-bf0a-6ebc8281ba17".into(),
        device_name: "Test".into(),
        token_hash: [1; 32],
        paired_at: "2026-10-09T12:00:00.000Z".into(),
    };
    store.save_device(Some(&device)).unwrap();
    let mut reloaded = LocalSecrets::open(path.clone()).unwrap();
    assert_eq!(
        identity.fingerprint,
        ServerIdentity::load_or_create(&mut reloaded)
            .unwrap()
            .fingerprint
    );
    assert_eq!(
        reloaded.load_device().unwrap().unwrap().device_id,
        device.device_id
    );
    std::fs::write(&path, b"corrupted").unwrap();
    assert!(LocalSecrets::open(path.clone()).is_err());
    assert_eq!(std::fs::read(&path).unwrap(), b"corrupted");
    std::fs::write(&path, b"{}").unwrap();
    assert!(LocalSecrets::open(path.clone()).is_err());
    std::fs::write(&path, vec![b' '; 1024 * 1024 + 1]).unwrap();
    assert!(LocalSecrets::open(path).is_err());
    std::fs::remove_dir_all(directory).unwrap();
}

#[test]
fn status_reports_the_chosen_save_root_text() {
    use mock_ciemnia::storage::MemoryStorage;
    let mut storage = MemoryStorage::new(1, false);
    assert_eq!(
        storage.status().unwrap().save_root_display,
        "Simulated memory storage"
    );
    let mut storage = storage.with_save_root("D:\\Zdjęcia\\Ciemnia");
    assert_eq!(
        storage.status().unwrap().save_root_display,
        "D:\\Zdjęcia\\Ciemnia"
    );
}
