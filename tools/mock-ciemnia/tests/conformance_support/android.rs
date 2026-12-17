use super::{Fixture, executable, state};
use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use std::{
    env, fs,
    io::{BufRead, BufReader},
    process::{Command, Stdio},
    time::Duration,
};

const SCENARIOS: &[&str] = &[
    "full_batch_upload",
    "resume_after_interruption",
    "resume_after_ciemnia_restart",
    "mismatched_hash",
    "rejected_type_including_renamed_executable",
    "oversized_file",
    "insufficient_space",
    "deduplication_in_same_folder",
    "local_copy_from_another_folder",
    "album_folder_rename_and_conflict",
    "incompatible_protocol_version",
    "mismatched_certificate",
    "expired_pairing_code",
    "receiving_disabled_during_transfer",
];
const RUNNER: &str = "pl.nightbosman.klisza.debug.test/androidx.test.runner.AndroidJUnitRunner";
const PHOTO: &[u8] = include_bytes!("../../../demo-media/fixtures/viewer/large.jpg");
const LARGE_SIZE: usize = 4 * 1024 * 1024 + 73;
const PART: &str = ".ciemnia/tmp/00000000-0000-4000-8000-000000000003.part";

#[test]
fn android_scenarios_match_protocol_inventory() {
    let coverage = include_str!("../../../../docs/TESTY-PROTOKOLU.md");
    let tests: Vec<_> = coverage
        .lines()
        .filter_map(|line| line.strip_prefix("| "))
        .skip(1)
        .map(|line| line.split('|').nth(1).unwrap().trim())
        .collect();
    assert_eq!(SCENARIOS, tests);
}

struct Emulator {
    adb: std::ffi::OsString,
    serial: String,
}

impl Emulator {
    fn selected() -> Self {
        let serial = env::var("KLISZA_T7_EMULATOR")
            .expect("Set KLISZA_T7_EMULATOR to the ADB emulator serial");
        assert!(
            serial.starts_with("emulator-"),
            "T7 conformance requires an emulator"
        );
        let adb = env::var_os("KLISZA_T7_ADB").unwrap_or_else(|| "adb".into());
        let device = Self { adb, serial };
        let output = device
            .command()
            .args(["shell", "getprop", "ro.kernel.qemu"])
            .output()
            .unwrap();
        assert!(
            output.status.success() && String::from_utf8_lossy(&output.stdout).trim() == "1",
            "ADB emulator is unavailable"
        );
        device
    }

    fn command(&self) -> Command {
        let mut command = Command::new(&self.adb);
        command.args(["-s", &self.serial]);
        command
    }

    fn run(&self, fixture: &Fixture, fixture_id: &str, scenario: &str, uri: Option<&str>) {
        let port = fixture
            .server()
            .snapshot()
            .unwrap()
            .address
            .unwrap()
            .port()
            .to_string();
        let mut command = self.command();
        command.args([
            "shell",
            "am",
            "instrument",
            "-w",
            "-r",
            "-e",
            "class",
            "pl.nightbosman.klisza.CiemniaConformanceTest",
            "-e",
            "t7Scenario",
            scenario,
            "-e",
            "t7Fixture",
            fixture_id,
            "-e",
            "t7Port",
            &port,
        ]);
        let pairing = uri.map(|uri| URL_SAFE_NO_PAD.encode(uri));
        if let Some(pairing) = &pairing {
            command.args(["-e", "t7Pairing", pairing]);
        }
        if scenario == "rejected_type_including_renamed_executable" {
            command.args([
                "-e",
                "t7Executable",
                &URL_SAFE_NO_PAD.encode(executable::executable_payload(128)),
            ]);
        }
        let mut process = command
            .arg(RUNNER)
            .stdout(Stdio::piped())
            .spawn()
            .expect("Starting Android instrumentation");
        let mut log = String::new();
        let mut paused = false;
        for line in BufReader::new(process.stdout.take().unwrap()).lines() {
            let line = line.expect("Reading instrumentation status");
            if line == "INSTRUMENTATION_STATUS: t7Pause=beforeCommit" {
                fixture
                    .server()
                    .set_receiving(false)
                    .expect("Pausing mock-ciemnia with an active file");
                paused = true;
            }
            log.push_str(&line);
            log.push('\n');
        }
        let status = process.wait().expect("Waiting for Android instrumentation");
        let complete = format!("INSTRUMENTATION_STATUS: t7Complete={scenario}");
        assert!(
            status.success()
                && log.lines().any(|line| line == complete)
                && log.contains("OK (1 test)")
                && paused == (scenario == "receiving_disabled_during_transfer"),
            "{scenario} failed: {}",
            pairing.map_or_else(|| log.clone(), |value| log.replace(&value, "[redacted]"))
        );
    }
}

fn pairing_uri(fixture: &Fixture) -> String {
    let server = fixture.server();
    let session = server.begin_pairing(true).unwrap();
    ciemnia_core::server::pairing_uri(
        "Mock Ciemnia",
        &[[10, 0, 2, 2].into()],
        session.address.port(),
        &session.code.token,
        &server.qr_fingerprint,
    )
}

fn assert_received(fixture: &Fixture, folder: &str, name: &str, bytes: &[u8]) {
    assert_eq!(
        fs::read(fixture.directory.join("received").join(folder).join(name)).unwrap(),
        bytes
    );
}

fn run_scenario(emulator: &Emulator, scenario: &str) {
    let mut args = Vec::new();
    match scenario {
        "resume_after_interruption" | "resume_after_ciemnia_restart" => {
            args.extend(["--drop-after", "73"])
        }
        "insufficient_space" => args.extend(["--free-bytes", "1073741824"]),
        "incompatible_protocol_version" => args.extend(["--fail", "E-S3"]),
        "receiving_disabled_during_transfer" => args.extend(["--slow", "600"]),
        _ => {}
    }
    let mut fixture = Fixture::new(&args);
    if scenario == "expired_pairing_code" {
        fixture.pair();
        fixture.restart(|options| options.faults.pairing_lifetime = Some(Duration::ZERO));
    }
    let mut uri = pairing_uri(&fixture);
    if scenario == "mismatched_certificate" {
        let pin = URL_SAFE_NO_PAD.encode(fixture.server().fingerprint);
        uri = uri.replace(&pin, &URL_SAFE_NO_PAD.encode([0; 32]));
    }
    let fixture_id = state::uuid().unwrap();
    emulator.run(&fixture, &fixture_id, scenario, Some(&uri));
    let mut large = PHOTO.to_vec();
    large.resize(LARGE_SIZE, 0);

    match scenario {
        "full_batch_upload" => {
            assert_received(&fixture, "Pierwszy", "łąka.jpg", PHOTO);
            assert_received(&fixture, "Pierwszy", "zdjęcie.jpg", &large);
        }
        "resume_after_ciemnia_restart" => {
            let prefix = fixture.directory.join("received").join(PART);
            assert_eq!(fs::read(&prefix).unwrap(), &large[..73]);
            let original_pin = fixture.server().fingerprint;
            fixture.restart_server(|_| {});
            assert_eq!(fixture.server().fingerprint, original_pin);
            assert_eq!(fs::read(prefix).unwrap(), &large[..73]);
            emulator.run(&fixture, &fixture_id, "resume", None);
            assert_received(&fixture, "Pierwszy", "zdjęcie.jpg", &large);
        }
        "resume_after_interruption" => assert_received(&fixture, "Pierwszy", "zdjęcie.jpg", &large),
        "deduplication_in_same_folder" => {
            assert_received(&fixture, "Pierwszy", "zdjęcie.jpg", PHOTO);
            assert_eq!(
                fs::read_dir(fixture.directory.join("received/Pierwszy"))
                    .unwrap()
                    .count(),
                1
            );
        }
        "local_copy_from_another_folder" => {
            assert_received(&fixture, "Pierwszy", "zdjęcie.jpg", PHOTO);
            assert_received(&fixture, "Drugi", "zdjęcie.jpg", PHOTO);
        }
        "album_folder_rename_and_conflict" => {
            assert!(!fixture.directory.join("received/Pierwszy").exists());
            assert_received(&fixture, "Nowy", "zdjęcie.jpg", PHOTO);
            assert_received(&fixture, "Drugi", "zdjęcie.jpg", PHOTO);
        }
        "receiving_disabled_during_transfer" => {
            assert!(fixture.server().snapshot().unwrap().address.is_none());
            assert!(
                !fixture
                    .directory
                    .join("received/Pierwszy/zdjęcie.jpg")
                    .exists()
            );
            assert_eq!(
                fs::read(fixture.directory.join("received").join(PART)).unwrap(),
                large
            );
        }
        "incompatible_protocol_version" | "mismatched_certificate" => {
            assert!(fixture.server().snapshot().unwrap().pairing_open)
        }
        "expired_pairing_code" => {
            assert!(!fixture.server().snapshot().unwrap().pairing_open);
            assert_eq!(fixture.query(&"0".repeat(64))["items"][0]["known"], false);
        }
        _ => assert!(
            !fixture
                .directory
                .join("received/Pierwszy/zdjęcie.jpg")
                .exists()
        ),
    }
}

#[test]
#[ignore = "requires the Klisza APKs installed on an Android emulator with Wi-Fi"]
fn klisza_android_conformance() {
    let emulator = Emulator::selected();
    let selected = env::var("KLISZA_T7_SCENARIO").ok();
    if let Some(scenario) = &selected {
        assert!(
            SCENARIOS.contains(&scenario.as_str()),
            "Unknown T7 scenario"
        );
    }
    for scenario in SCENARIOS.iter().copied().filter(|scenario| {
        selected
            .as_deref()
            .is_none_or(|selected| selected == *scenario)
    }) {
        run_scenario(&emulator, scenario);
        println!("{scenario}: OK");
    }
}
