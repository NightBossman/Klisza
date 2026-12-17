#[allow(dead_code)]
#[path = "../../mock-phone/src/lib.rs"]
mod phone;
pub use phone::{Result, app, cli, client, invalid, state, transfer};
#[allow(dead_code)]
#[path = "../../../desktop/ciemnia-core/tests/storage_support/mod.rs"]
mod storage_support;

use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ciemnia_core::{protocol::*, server::*, storage::*};
use std::{fs, net::Ipv4Addr, sync::Arc};
use storage_support::*;

fn start(directory: &Directory, port: u16, drop_after: Option<u64>) -> ServerHandle {
    let save = directory.0.join("received");
    fs::create_dir_all(&save).unwrap();
    let disk = DiskStorage::open(
        &save,
        &directory.0.join("storage"),
        Box::new(TestDisk::default()),
        Arc::new(Events::default()),
        SubfolderLayout::ByAlbum,
        DuplicateStrategy::Copy,
        1 << 32,
    )
    .unwrap();
    ServerHandle::spawn(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: port,
            test_faults: TestFaults {
                drop_after,
                ..Default::default()
            },
            ..Default::default()
        },
        Box::new(
            mock_ciemnia::secrets::LocalSecrets::open(directory.0.join("secrets.json")).unwrap(),
        ),
        Box::new(disk),
        Arc::new(Events::default()),
    )
    .unwrap()
}

fn run(directory: &Directory, arguments: &[&str]) -> Result<app::Outcome> {
    let mut values = vec![
        "--state".into(),
        directory.0.join("phone.json").to_str().unwrap().into(),
    ];
    values.extend(arguments.iter().map(|arg| arg.to_string()));
    app::execute(cli::parse(values)?)
}

fn json(directory: &Directory, arguments: &[&str]) -> serde_json::Value {
    match run(directory, arguments).unwrap() {
        app::Outcome::Json(value) => value,
        _ => panic!("unexpected interruption"),
    }
}

fn pair(directory: &Directory, server: &ServerHandle) {
    let session = server.begin_pairing(false).unwrap();
    let pin = URL_SAFE_NO_PAD.encode(server.fingerprint);
    let uri = format!(
        "ciemnia://pair?v=1&h={}&p={}&t={}&f={}&n=Test",
        Ipv4Addr::LOCALHOST,
        session.address.port(),
        session.code.token,
        pin
    );
    json(directory, &["pair", &uri]);
}

#[test]
fn mock_phone_resumes_real_disk_after_server_restart_then_copies_and_deduplicates() {
    let dir = Directory::new();
    let server = start(&dir, 0, Some(73));
    pair(&dir, &server);
    let payload = media::jpeg_payload(100_000);
    let path = dir.0.join("test.jpg");
    fs::write(&path, &payload).unwrap();
    assert!(
        run(
            &dir,
            &["send", path.to_str().unwrap(), "--album", "Pierwszy"]
        )
        .is_err()
    );
    let plan = transfer::load_plan(&transfer::manifest_path(&dir.0.join("phone.json"))).unwrap();
    let file_id = &plan.files[0].request.file_id;
    assert_eq!(
        fs::metadata(dir.0.join(format!("received/.ciemnia/tmp/{file_id}.part")))
            .unwrap()
            .len(),
        73
    );
    assert!(!dir.0.join("received/Pierwszy/test.jpg").exists());
    let port = server.snapshot().unwrap().address.unwrap().port();
    let fingerprint = server.fingerprint;
    drop(server);
    let server = start(&dir, port, None);
    assert_eq!(server.fingerprint, fingerprint);
    let mut client =
        client::Client::paired(&state::State::load(&dir.0.join("phone.json")).unwrap()).unwrap();
    let declaration: DeclareFileResponse = client
        .json("POST", "/v1/files", &plan.files[0].request, 200)
        .unwrap();
    assert_eq!(declaration, DeclareFileResponse::Upload { offset: 73 });
    let response = json(&dir, &["send", "--resume"]);
    assert_eq!(response["receipts"][0]["via"], "UPLOAD");
    assert_eq!(
        fs::read(dir.0.join("received/Pierwszy/test.jpg")).unwrap(),
        payload
    );
    let response = json(&dir, &["send", path.to_str().unwrap(), "--album", "Drugi"]);
    assert_eq!(response["receipts"][0]["via"], "COPY");
    let response = json(&dir, &["send", path.to_str().unwrap(), "--album", "Drugi"]);
    assert_eq!(response["receipts"][0]["via"], "DEDUP");
    assert_eq!(
        fs::read(dir.0.join("received/Drugi/test.jpg")).unwrap(),
        payload
    );
    drop(client);
    drop(server);
}

#[test]
fn disk_storage_rejects_executable_over_https_without_receipt() {
    let dir = Directory::new();
    let server = start(&dir, 0, None);
    pair(&dir, &server);
    let path = dir.0.join("invalid.jpg");
    #[path = "../../demo-media/fixtures/executable_payload.rs"]
    mod executable;
    fs::write(&path, executable::executable_payload(128)).unwrap();
    assert!(run(&dir, &["send", path.to_str().unwrap()]).is_err());
    assert_eq!(
        fs::metadata(dir.0.join("storage/receipts.jsonl"))
            .unwrap()
            .len(),
        0
    );
    assert!(
        fs::read_dir(dir.0.join("received/.ciemnia/tmp"))
            .unwrap()
            .all(|entry| entry.unwrap().path().extension().unwrap() != "part")
    );
    drop(server);
}

#[test]
fn disk_storage_rejects_large_executable_with_f3_instead_of_reset() {
    let dir = Directory::new();
    let server = start(&dir, 0, None);
    pair(&dir, &server);
    let large = dir.0.join("large-invalid.jpg");
    #[path = "../../demo-media/fixtures/executable_payload.rs"]
    mod executable;
    fs::write(&large, executable::executable_payload(1024 * 1024)).unwrap();
    let Err(error) = run(&dir, &["send", large.to_str().unwrap()]) else {
        panic!("expected E-F3 rejection for large executable");
    };
    assert!(
        error.to_string().contains("E-F3"),
        "unexpected error: {error}"
    );
    drop(server);
}
