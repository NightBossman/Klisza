#[allow(dead_code)]
#[path = "../../mock-phone/src/lib.rs"]
mod phone;
pub use phone::{Result, app, cli, client, invalid, state, transfer};

mod conformance_support;
use ciemnia_core::protocol::*;
use conformance_support::*;
use std::time::{Duration, Instant};

#[path = "../../demo-media/fixtures/guard_payload.rs"]
mod guard_media;

fn upload_guarded(fixture: &Fixture, request: &DeclareFileRequest, payload: &[u8]) -> Receipt {
    fixture.open(request);
    assert_eq!(fixture.offset(request), 0);
    let path = format!("/v1/files/{}/content?offset=0", request.file_id);
    assert_eq!(
        fixture
            .client()
            .raw("PUT", &path, FILE_CONTENT_TYPE, payload)
            .unwrap()
            .0,
        200
    );
    let response: CommitFileResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/files/{}/commit", request.file_id),
            &(),
            200,
        )
        .unwrap();
    response.receipt
}

#[test]
#[cfg(windows)]
fn native_write_sessions_release_handles_after_connection_and_server_teardown() {
    use std::{fs, os::windows::fs::OpenOptionsExt};
    for action in [
        "disconnect",
        "pause",
        "shutdown",
        "interrupt",
        "last-writer",
    ] {
        let mut fixture = Fixture::new(&[]);
        fixture.pair();
        let bytes = media::jpeg_payload(2 * 1024 * 1024 + 211);
        let request = fixture.declare(&bytes);
        let part = fixture
            .directory
            .join(format!("received/.ciemnia/tmp/{}.part", request.file_id));
        let held = fixture.directory.join("handle-check.part");
        fs::hard_link(&part, &held).unwrap();
        let mut client = Some(fixture.client());
        let mut prefix = 1280 * 1024;
        let path = format!("/v1/files/{}/content?offset=0", request.file_id);
        if action == "interrupt" {
            client
                .as_mut()
                .unwrap()
                .interrupt(&path, &bytes[..prefix], bytes.len() as u64)
                .unwrap();
        } else {
            assert_eq!(
                client
                    .as_mut()
                    .unwrap()
                    .raw("PUT", &path, FILE_CONTENT_TYPE, &bytes[..prefix])
                    .unwrap()
                    .0,
                200
            );
            assert!(
                fs::OpenOptions::new()
                    .read(true)
                    .share_mode(0)
                    .open(&held)
                    .is_err()
            );
        }
        match action {
            "pause" => fixture.server().set_receiving(false).unwrap(),
            "shutdown" => fixture.server().shutdown_handle().stop(),
            "last-writer" => {
                let mut latest = fixture.client();
                let path = format!("/v1/files/{}/content?offset={prefix}", request.file_id);
                assert_eq!(
                    latest
                        .raw("PUT", &path, FILE_CONTENT_TYPE, &bytes[prefix..prefix + 73])
                        .unwrap()
                        .0,
                    200
                );
                prefix += 73;
                drop(client.take());
                std::thread::sleep(Duration::from_millis(300));
                assert!(
                    fs::OpenOptions::new()
                        .read(true)
                        .share_mode(0)
                        .open(&held)
                        .is_err()
                );
                let _: StatusResponse = latest.json("GET", "/v1/status", &(), 200).unwrap();
                drop(latest);
            }
            "disconnect" | "interrupt" => {
                drop(client.take());
            }
            _ => unreachable!(),
        }
        let deadline = Instant::now() + Duration::from_secs(3);
        loop {
            if let Ok(file) = fs::OpenOptions::new().read(true).share_mode(0).open(&held)
                && file.metadata().unwrap().len() == prefix as u64
            {
                break;
            }
            assert!(
                Instant::now() < deadline,
                "{action}: handle or prefix was not released"
            );
            std::thread::sleep(Duration::from_millis(5));
        }
        assert_eq!(fs::read(&held).unwrap(), bytes[..prefix], "{action}");
        drop(client);
        if action == "shutdown" {
            fixture.restart(|_| {});
        } else if action == "pause" {
            fixture.server().set_receiving(true).unwrap();
            fixture.refresh_address();
        }
        assert_eq!(fixture.offset(&request), prefix as u64);
        let mut resumed = fixture.client();
        let path = format!("/v1/files/{}/content?offset={prefix}", request.file_id);
        assert_eq!(
            resumed
                .raw("PUT", &path, FILE_CONTENT_TYPE, &bytes[prefix..])
                .unwrap()
                .0,
            200
        );
        let committed: CommitFileResponse = resumed
            .json(
                "POST",
                &format!("/v1/files/{}/commit", request.file_id),
                &(),
                200,
            )
            .unwrap();
        assert_eq!(committed.receipt.sha256, request.sha256);
        assert_eq!(
            fs::read(
                fixture
                    .directory
                    .join("received")
                    .join(committed.receipt.relative_path)
            )
            .unwrap(),
            bytes
        );
    }
}

#[test]
fn all_guarded_types_are_received_over_https() {
    for (extension, mime, payload) in guard_media::signature_cases() {
        let fixture = Fixture::new(&[]);
        fixture.pair();
        let mut request = fixture.request(&payload);
        request.file_name = format!("a.{extension}");
        request.mime_type = mime.into();
        let receipt = upload_guarded(&fixture, &request, &payload);
        assert_eq!(receipt.relative_path, format!("Test/a.{extension}"));
    }
}

#[test]
fn receipts_use_safe_file_and_album_names() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let payload = media::jpeg_payload(128);
    let mut request = fixture.request(&payload);
    request.file_name = "..\\..\\Windows\\CON. .JPG. ".into();
    request.album.name = "../a\u{328}e\u{328}\u{202e}<>".into();
    let receipt = upload_guarded(&fixture, &request, &payload);
    assert_eq!(receipt.relative_path, "ąę__/CON_.JPG");
    let rename: RenameAlbumResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/albums/{}/rename", request.album.album_id),
            &RenameAlbumRequest {
                new_name: "..\\NUL. ".into(),
            },
            200,
        )
        .unwrap();
    assert_eq!(
        rename,
        RenameAlbumResponse::Renamed {
            relative_folder: "NUL_".into()
        }
    );
}

#[test]
fn dedup_and_local_copy_cannot_bypass_content_type() {
    for same_album in [false, true] {
        let fixture = Fixture::new(&[]);
        fixture.pair();
        let payload = media::jpeg_payload(128);
        let first = fixture.request(&payload);
        upload_guarded(&fixture, &first, &payload);
        let mut second = fixture.request(&payload);
        if same_album {
            second.album = first.album.clone();
        }
        second.file_name = "disguised.png".into();
        second.mime_type = "image/png".into();
        fixture.open(&second);
        expect_error(
            fixture
                .client()
                .raw(
                    "POST",
                    "/v1/files",
                    JSON_CONTENT_TYPE,
                    &serde_json::to_vec(&second).unwrap(),
                )
                .unwrap(),
            ErrorCode::F3,
        );
    }
}

#[test]
fn incomplete_signature_has_no_receipt_and_failure_is_permanent() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let payload = &guard_media::signature_cases()[0].2[..2];
    let request = fixture.declare(payload);
    let path = format!("/v1/files/{}/content?offset=0", request.file_id);
    assert_eq!(
        fixture
            .client()
            .raw("PUT", &path, FILE_CONTENT_TYPE, payload)
            .unwrap()
            .0,
        200
    );
    let commit = format!("/v1/files/{}/commit", request.file_id);
    for _ in 0..2 {
        expect_error(
            fixture
                .client()
                .raw("POST", &commit, JSON_CONTENT_TYPE, b"")
                .unwrap(),
            ErrorCode::F3,
        );
    }
    expect_error(
        fixture
            .client()
            .raw("PUT", &path, FILE_CONTENT_TYPE, payload)
            .unwrap(),
        ErrorCode::F3,
    );
    assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
    let result: FinishBatchResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/batches/{}/finish", request.batch_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!(result.received, 0);
    assert_eq!(result.failed[0].code, ErrorCode::F3);
}

#[test]
fn receiving_disabled_during_transfer() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let payload = media::jpeg_payload(1024);
    let request = fixture.declare(&payload);
    let mut wire = fixture.wire();
    wire.begin_upload(&fixture.state(), &request, &payload[..64]);
    fixture.wait_prefix(64);
    let started = Instant::now();
    fixture.server().set_receiving(false).unwrap();
    assert!(fixture.server().snapshot().unwrap().address.is_none());
    expect_error(wire.response(), ErrorCode::C1);
    assert!(started.elapsed() < Duration::from_secs(2));
    fixture.server().set_receiving(true).unwrap();
    fixture.refresh_address();
    assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
    assert_eq!(fixture.offset(&request), 64);
}

#[test]
fn full_batch_upload() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let first = fixture.media("łąka.jpg", 128);
    let second = fixture.media(
        "film-frame.jpg",
        ciemnia_core::server::CHUNK_MAX_BYTES as usize + 73,
    );
    let result = fixture.ok(&[
        "send",
        first.to_str().unwrap(),
        second.to_str().unwrap(),
        "--album",
        "Łąka",
    ]);
    assert_eq!(result["result"]["received"], 2);
    assert_eq!(result["result"]["deduplicated"], 0);
    assert_eq!(result["result"]["failed"], serde_json::json!([]));
    let plan = fixture.plan();
    assert!(plan.finished);
    for file in &plan.files {
        let receipt = file.receipt.as_ref().unwrap();
        transfer::validate_receipt(receipt, &file.request).unwrap();
        assert_eq!(receipt.via, ReceiptVia::Upload);
        assert_eq!(
            receipt.relative_path,
            format!("Łąka/{}", file.request.file_name)
        );
        assert_eq!(
            fixture.query(&file.request.sha256)["items"][0]["present"],
            true
        );
        assert_eq!(
            std::fs::read(
                fixture
                    .directory
                    .join("received")
                    .join(&receipt.relative_path)
            )
            .unwrap(),
            std::fs::read(&file.path).unwrap()
        );
    }
}

#[test]
fn resume_after_interruption() {
    for server_drop in [false, true] {
        let fixture = Fixture::new(if server_drop {
            &["--drop-after", "73"]
        } else {
            &[]
        });
        fixture.pair();
        let file = fixture.media("resume.jpg", 100_000);
        let args = if server_drop {
            vec!["send", file.to_str().unwrap()]
        } else {
            vec!["send", file.to_str().unwrap(), "--drop-after", "73"]
        };
        let result = fixture.run(&args);
        if server_drop {
            assert!(result.is_err());
        } else {
            assert!(matches!(result.unwrap(), app::Outcome::Interrupted));
        }
        fixture.wait_prefix(73);
        let plan = fixture.plan();
        assert!(!plan.finished && plan.files[0].receipt.is_none());
        assert_eq!(fixture.offset(&plan.files[0].request), 73);
        assert_eq!(
            fixture.query(&plan.files[0].request.sha256)["items"][0]["known"],
            false
        );
        let result = fixture.ok(&["send", "--resume"]);
        assert_eq!(result["batchId"], plan.batch.batch_id);
        assert_eq!(
            result["receipts"][0]["fileId"],
            plan.files[0].request.file_id
        );
        assert_eq!(
            result["receipts"][0]["sha256"],
            plan.files[0].request.sha256
        );
        assert!(fixture.plan().finished);
    }
}

#[test]
fn resume_after_ciemnia_restart() {
    let mut fixture = Fixture::new(&["--drop-after", "73"]);
    fixture.pair();
    let file = fixture.media("restart.jpg", 100_000);
    assert!(fixture.run(&["send", file.to_str().unwrap()]).is_err());
    fixture.wait_prefix(73);
    let plan = fixture.plan();
    let fingerprint = fixture.server().fingerprint;
    fixture.restart(|_| {});
    assert_eq!(fixture.server().fingerprint, fingerprint);
    assert_eq!(fixture.offset(&plan.files[0].request), 73);
    let result = fixture.ok(&["send", "--resume"]);
    assert_eq!(result["batchId"], plan.batch.batch_id);
    assert_eq!(
        result["receipts"][0]["sha256"],
        plan.files[0].request.sha256
    );
    assert_eq!(
        fixture.query(&plan.files[0].request.sha256)["items"][0]["present"],
        true
    );
}

#[test]
fn mismatched_hash() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let payload = media::jpeg_payload(128);
    let mut request = fixture.request(&payload);
    request.sha256 = "0".repeat(64);
    fixture.open(&request);
    let _: DeclareFileResponse = fixture
        .client()
        .json("POST", "/v1/files", &request, 200)
        .unwrap();
    let path = format!("/v1/files/{}/content?offset=0", request.file_id);
    assert_eq!(
        fixture
            .client()
            .raw("PUT", &path, FILE_CONTENT_TYPE, &payload)
            .unwrap()
            .0,
        200
    );
    let path = format!("/v1/files/{}/commit", request.file_id);
    expect_error(
        fixture
            .client()
            .raw("POST", &path, JSON_CONTENT_TYPE, b"")
            .unwrap(),
        ErrorCode::F2,
    );
    assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
    assert_eq!(
        fixture.query(&state::hash(&payload))["items"][0]["known"],
        false
    );
    let result: FinishBatchResponse = fixture
        .client()
        .json(
            "POST",
            &format!("/v1/batches/{}/finish", request.batch_id),
            &(),
            200,
        )
        .unwrap();
    assert_eq!(result.received, 0);
    assert_eq!(result.failed[0].code, ErrorCode::F2);
}

#[test]
fn rejected_type_including_renamed_executable() {
    for disguised in [false, true] {
        let fixture = Fixture::new(&[]);
        fixture.pair();
        let payload = executable::executable_payload(128);
        let mut request = fixture.request(&payload);
        if !disguised {
            request.file_name = "setup.exe".into();
            request.mime_type = "application/octet-stream".into();
        }
        fixture.open(&request);
        let response = fixture
            .client()
            .raw(
                "POST",
                "/v1/files",
                JSON_CONTENT_TYPE,
                &serde_json::to_vec(&request).unwrap(),
            )
            .unwrap();
        if disguised {
            assert_eq!(response.0, 200);
            let path = format!("/v1/files/{}/content?offset=0", request.file_id);
            expect_error(
                fixture
                    .client()
                    .raw("PUT", &path, FILE_CONTENT_TYPE, &payload[..64])
                    .unwrap(),
                ErrorCode::F3,
            );
        } else {
            expect_error(response, ErrorCode::F3);
        }
        assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
    }
}

#[test]
fn oversized_file() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let mut request = fixture.request(&media::jpeg_payload(128));
    let status: StatusResponse = fixture
        .client()
        .json("GET", "/v1/status", &(), 200)
        .unwrap();
    request.size = status.max_file_bytes + 1;
    fixture.open(&request);
    expect_error(
        fixture
            .client()
            .raw(
                "POST",
                "/v1/files",
                JSON_CONTENT_TYPE,
                &serde_json::to_vec(&request).unwrap(),
            )
            .unwrap(),
        ErrorCode::F4,
    );
    assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
}

#[test]
fn insufficient_space() {
    let reserve = 1024 * 1024 * 1024;
    for free in [reserve + 127, reserve + 128] {
        let fixture = Fixture::new(&["--free-bytes", &free.to_string()]);
        fixture.pair();
        let file = fixture.media("space.jpg", 128);
        let result = fixture.run(&["send", file.to_str().unwrap()]);
        if free == reserve + 127 {
            assert!(result.err().unwrap().to_string().contains("E-C2"));
            let plan = fixture.plan();
            assert!(plan.files[0].receipt.is_none());
            assert_eq!(
                fixture.query(&plan.files[0].request.sha256)["items"][0]["known"],
                false
            );
        } else {
            assert!(matches!(result.unwrap(), app::Outcome::Json(_)));
            assert_eq!(
                fixture.plan().files[0].receipt.as_ref().unwrap().via,
                ReceiptVia::Upload
            );
        }
    }
}

#[test]
fn deduplication_in_same_folder() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("same.jpg", 128);
    let first = fixture.ok(&["send", file.to_str().unwrap(), "--album", "First"]);
    let first_status: StatusResponse = fixture
        .client()
        .json("GET", "/v1/status", &(), 200)
        .unwrap();
    let second = fixture.ok(&["send", file.to_str().unwrap(), "--album", "First"]);
    assert_eq!(second["receipts"][0]["via"], "DEDUP");
    assert_eq!(
        second["receipts"][0]["relativePath"],
        first["receipts"][0]["relativePath"]
    );
    assert_eq!(second["result"]["deduplicated"], 1);
    assert_eq!(second["result"]["received"], 0);
    let second_status: StatusResponse = fixture
        .client()
        .json("GET", "/v1/status", &(), 200)
        .unwrap();
    assert_eq!(first_status.free_bytes, second_status.free_bytes);
}

#[test]
fn local_copy_from_another_folder() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("copy.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap(), "--album", "First"]);
    let copy = fixture.ok(&["send", file.to_str().unwrap(), "--album", "Second"]);
    assert_eq!(copy["receipts"][0]["via"], "COPY");
    assert_eq!(copy["receipts"][0]["relativePath"], "Second/copy.jpg");
    assert_eq!(copy["result"]["received"], 1);
    let presence = fixture.query(copy["receipts"][0]["sha256"].as_str().unwrap());
    assert_eq!(
        presence["items"][0]["relativePaths"],
        serde_json::json!(["First/copy.jpg", "Second/copy.jpg"])
    );
}

#[test]
fn album_folder_rename_and_conflict() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let file = fixture.media("rename.jpg", 128);
    fixture.ok(&["send", file.to_str().unwrap(), "--album", "First"]);
    fixture.ok(&["send", file.to_str().unwrap(), "--album", "Second"]);
    let saved = fixture.state();
    let id = &saved.albums["First"];
    assert_eq!(
        fixture.ok(&["rename-album", id, "Renamed"])["relativeFolder"],
        "Renamed"
    );
    assert_eq!(fixture.state().albums["Renamed"], *id);
    let path = format!("/v1/albums/{id}/rename");
    expect_error(
        fixture
            .client()
            .raw("POST", &path, JSON_CONTENT_TYPE, br#"{"newName":"Second"}"#)
            .unwrap(),
        ErrorCode::C5,
    );
    let plan = fixture.plan();
    assert_eq!(
        fixture.query(&plan.files[0].request.sha256)["items"][0]["relativePaths"],
        serde_json::json!(["Renamed/rename.jpg", "Second/rename.jpg"])
    );
}

#[test]
fn incompatible_protocol_version() {
    let fixture = Fixture::new(&[]);
    let mut wire = fixture.wire();
    wire.send(b"GET /v1/hello HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 2\r\nContent-Length: 0\r\n\r\n");
    let response = wire.response();
    expect_error((response.0, response.1.clone()), ErrorCode::S3);
    assert!(
        client::check_status(response.0, 200, &response.1)
            .unwrap_err()
            .to_string()
            .contains("E-S3")
    );
    let fixture = Fixture::new(&["--fail", "E-S3"]);
    let value: serde_json::Value =
        serde_json::from_slice(&std::fs::read(fixture.directory.join("pairing.json")).unwrap())
            .unwrap();
    assert!(
        fixture
            .run(&["pair", value["uri"].as_str().unwrap()])
            .err()
            .unwrap()
            .to_string()
            .contains("E-S3")
    );
    assert!(!fixture.state_path().exists());
}

#[test]
fn mismatched_certificate() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let mut saved = fixture.state();
    saved.fingerprint =
        base64::Engine::encode(&base64::engine::general_purpose::URL_SAFE_NO_PAD, [0; 32]);
    saved.save(&fixture.state_path()).unwrap();
    assert!(
        fixture
            .run(&["hello"])
            .err()
            .unwrap()
            .to_string()
            .contains("E-S1")
    );
    assert!(!fixture.server().snapshot().unwrap().pairing_open);
}

#[test]
fn expired_pairing_code() {
    let mut fixture = Fixture::new(&[]);
    fixture.pair();
    let before = std::fs::read(fixture.state_path()).unwrap();
    fixture.restart(|options| options.faults.pairing_lifetime = Some(Duration::ZERO));
    let session = fixture.server().begin_pairing(true).unwrap();
    assert!(session.code.expires_at <= Instant::now());
    let uri = fixture.pairing_uri(&session.code.token);
    let request = PairingRequest {
        pairing_token: session.code.token,
        device_id: state::uuid().unwrap(),
        device_name: "Expired test".into(),
        klisza_version: "0.2.0".into(),
    };
    expect_error(
        fixture
            .client()
            .raw(
                "POST",
                "/v1/pairing",
                JSON_CONTENT_TYPE,
                &serde_json::to_vec(&request).unwrap(),
            )
            .unwrap(),
        ErrorCode::S4,
    );
    let refreshed = std::fs::read(fixture.state_path()).unwrap();
    assert!(
        fixture
            .run(&["pair", &uri])
            .err()
            .unwrap()
            .to_string()
            .contains("E-S4")
    );
    assert_eq!(std::fs::read(fixture.state_path()).unwrap(), refreshed);
    assert_eq!(
        fixture.state().device_token,
        serde_json::from_slice::<state::State>(&before)
            .unwrap()
            .device_token
    );
    assert!(!fixture.server().snapshot().unwrap().pairing_open);
    assert!(fixture.run(&["throughput"]).is_ok());
}

#[test]
fn receiving_reenabled_keeps_old_upload_cancelled() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let payload = media::jpeg_payload(1024);
    let request = fixture.declare(&payload);
    let mut wire = fixture.wire();
    wire.begin_upload(&fixture.state(), &request, &payload[..64]);
    fixture.wait_prefix(64);
    fixture.server().set_receiving(false).unwrap();
    fixture.server().set_receiving(true).unwrap();
    expect_error(wire.response(), ErrorCode::C1);
    fixture.refresh_address();
    assert_eq!(fixture.offset(&request), 64);
    assert_eq!(fixture.query(&request.sha256)["items"][0]["known"], false);
}

#[test]
fn receiving_disabled_interrupts_stalled_throughput() {
    let fixture = Fixture::new(&[]);
    fixture.pair();
    let saved = fixture.state();
    let mut wire = fixture.wire();
    wire.send(format!("POST /v1/diagnostics/throughput HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\nAuthorization: Bearer {}\r\nKlisza-Device: {}\r\nContent-Type: application/octet-stream\r\nContent-Length: 1024\r\n\r\n", saved.device_token, saved.device_id).as_bytes());
    wire.send(&[0; 64]);
    fixture.server().set_receiving(false).unwrap();
    expect_error(wire.response(), ErrorCode::C1);
}

#[test]
fn scenario_inventory_matches_protocol() {
    let protocol = include_str!("../../../docs/PROTOCOL.md");
    let scenarios: Vec<_> = protocol
        .split("- **PR-TEST-3**")
        .nth(1)
        .unwrap()
        .lines()
        .filter_map(|line| line.strip_prefix("  - "))
        .map(|line| line.trim_end_matches([';', '.']))
        .collect();
    let coverage = include_str!("../../../docs/TESTY-PROTOKOLU.md");
    let rows: Vec<_> = coverage
        .lines()
        .filter(|line| line.starts_with("| "))
        .skip(1)
        .map(|line| line.split('|').map(str::trim).collect::<Vec<_>>())
        .collect();
    assert_eq!(rows.iter().map(|row| row[1]).collect::<Vec<_>>(), scenarios);
    let source = include_str!("conformance.rs");
    for row in rows {
        assert_eq!(source.matches(&format!("fn {}()", row[2])).count(), 1);
        let pending = row[3].starts_with("Oczekuje");
        let prefix = source.split(&format!("fn {}()", row[2])).next().unwrap();
        let attributes = prefix.rsplit("#[test]").next().unwrap();
        assert_eq!(attributes.contains("#[ignore ="), pending, "{}", row[2]);
    }
}
