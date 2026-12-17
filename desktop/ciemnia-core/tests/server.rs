#[path = "support/discovery.rs"]
mod discovery_support;
#[path = "../../../tools/demo-media/fixtures/protocol_payload.rs"]
mod media;
#[path = "support/network.rs"]
mod network;
mod support;

use ciemnia_core::{protocol::*, server::*};
use network::*;
use serde_json::json;
use std::{
    io::{Read, Write},
    net::{IpAddr, Ipv4Addr, Ipv6Addr, TcpStream},
    sync::{
        Arc,
        atomic::{AtomicUsize, Ordering},
        mpsc,
    },
    time::Duration,
};

#[test]
fn successful_put_keeps_session_and_connection_close_respects_the_latest_writer() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (sender, notices) = mpsc::channel();
    fixture.storage.0.lock().unwrap().session_notices = Some(sender);
    let put = |client: &mut Client, offset: u64| {
        client.send(format!("PUT /v1/files/{FILE}/content?offset={offset} HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
        let (code, reply) = client.response();
        assert_eq!(code, 200);
        assert_eq!(reply["offset"], offset + 4);
        assert_eq!(
            notices.recv_timeout(Duration::from_secs(3)).unwrap(),
            format!("barrier:{FILE}")
        );
    };
    let mut first = fixture.client(address);
    put(&mut first, 0);
    let mut second = fixture.client(address);
    put(&mut second, 4);
    first.0.sock.shutdown(std::net::Shutdown::Both).unwrap();
    drop(first);
    assert!(notices.recv_timeout(Duration::from_millis(300)).is_err());
    put(&mut second, 8);
    drop(second);
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        format!("close:{FILE}")
    );
    assert!(notices.try_recv().is_err());
}

#[test]
fn interrupted_put_closes_without_a_success_barrier_and_resumes_the_offset() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (sender, notices) = mpsc::channel();
    let (calls_sender, calls) = mpsc::channel();
    {
        let mut probe = fixture.storage.0.lock().unwrap();
        probe.session_notices = Some(sender);
        probe.notices = Some(calls_sender);
    }
    let mut client = fixture.client(address);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 8\r\n\r\ntest", Client::auth(&token)).as_bytes());
    assert_eq!(calls.recv_timeout(Duration::from_secs(3)).unwrap(), "begin");
    assert_eq!(calls.recv_timeout(Duration::from_secs(3)).unwrap(), "write");
    drop(client);
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        format!("close:{FILE}")
    );
    assert_eq!(fixture.storage.0.lock().unwrap().offsets[FILE], 4);
    let mut resumed = fixture.client(address);
    resumed.send(format!("PUT /v1/files/{FILE}/content?offset=4 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\nmore", Client::auth(&token)).as_bytes());
    assert_eq!(resumed.response().1["offset"], 8);
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        format!("barrier:{FILE}")
    );
}

#[test]
fn pause_update_revocation_and_shutdown_close_sessions_between_puts() {
    for action in ["pause", "update", "forget", "shutdown"] {
        let fixture = Fixture::new();
        let (address, token) = fixture.pair();
        let (sender, notices) = mpsc::channel();
        fixture.storage.0.lock().unwrap().session_notices = Some(sender);
        let mut client = fixture.client(address);
        client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
        assert_eq!(client.response().0, 200);
        assert_eq!(
            notices.recv_timeout(Duration::from_secs(3)).unwrap(),
            format!("barrier:{FILE}")
        );
        match action {
            "pause" => fixture.server.set_receiving(false).unwrap(),
            "forget" => fixture.server.forget_device().unwrap(),
            "update" => {
                let mut pending = fixture.server.request_prepare_update().unwrap();
                loop {
                    if let ServerEvent::CommandCompleted =
                        fixture.events.recv_timeout(Duration::from_secs(3)).unwrap()
                        && let Some(idle) = pending.try_take().unwrap()
                    {
                        assert!(idle);
                        break;
                    }
                }
            }
            "shutdown" => fixture.server.shutdown_handle().stop(),
            _ => unreachable!(),
        }
        let first = notices.recv_timeout(Duration::from_secs(3)).unwrap();
        assert!(
            first == "close-all" || action == "shutdown" && first == format!("close:{FILE}"),
            "{action}: {first}"
        );
    }
}

#[test]
fn file_metadata_is_guarded_before_storage_and_double_extensions_have_separate_events() {
    for (name, mime, expected, rejected) in [
        ("a.jpg.exe", "image/jpeg", 415, true),
        ("foto.exe.jpg", "image/jpeg", 200, false),
        ("a.jpg", "image/png", 415, true),
    ] {
        let fixture = Fixture::new();
        let (address, token) = fixture.pair();
        let mut request = declaration();
        request["fileName"] = json!(name);
        request["mimeType"] = json!(mime);
        let (status, response) =
            fixture
                .client(address)
                .request("POST", "/v1/files", &token, Some(request));
        assert_eq!(status, expected);
        if rejected {
            assert_eq!(response["error"]["code"], "E-F3");
        }
        let called = fixture
            .storage
            .0
            .lock()
            .unwrap()
            .calls
            .iter()
            .any(|call| call.starts_with("declare"));
        assert_eq!(called, !rejected);
        let events: Vec<_> = fixture
            .events
            .try_iter()
            .filter(|event| matches!(event, ServerEvent::FileNameWithMultipleExtensions { .. }))
            .collect();
        if name.matches('.').count() > 1 {
            assert_eq!(
                events,
                vec![ServerEvent::FileNameWithMultipleExtensions {
                    file_id: FILE.into(),
                    rejected
                }]
            );
        } else {
            assert!(events.is_empty());
        }
    }
}

#[test]
fn update_refuses_a_stalled_upload_then_atomically_closes_idle_listener() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (tx, rx) = mpsc::channel();
    fixture.storage.0.lock().unwrap().notices = Some(tx);
    let mut client = fixture.client(address);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\n", Client::auth(&token)).as_bytes());
    assert_eq!(rx.recv_timeout(Duration::from_secs(2)).unwrap(), "begin");
    let wait = |mut pending: PendingResponse<bool>| {
        let deadline = std::time::Instant::now() + Duration::from_secs(2);
        loop {
            if let Some(idle) = pending.try_take().unwrap() {
                break idle;
            }
            assert!(std::time::Instant::now() < deadline);
            std::thread::sleep(Duration::from_millis(1));
        }
    };
    assert!(!wait(fixture.server.request_prepare_update().unwrap()));
    assert!(fixture.server.snapshot().unwrap().receiving);
    client.send(b"test");
    assert_eq!(client.response().0, 200);
    assert!(wait(fixture.server.request_prepare_update().unwrap()));
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert!(!fixture.server.snapshot().unwrap().receiving);
    assert!(std::net::TcpStream::connect(address).is_err());
}

#[test]
fn tls13_keep_alive_hello_pairing_status_and_ping() {
    let fixture = Fixture::new();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let session = fixture.server.begin_pairing(false).unwrap();
    let mut client = fixture.client(session.address);
    let (status, hello) = client.request("GET", "/v1/hello", "", None);
    assert_eq!(status, 200);
    assert_eq!(hello["pairingOpen"], true);
    assert_eq!(hello["ciemniaId"], fixture.server.ciemnia_id);
    assert_eq!(
        client.0.conn.protocol_version(),
        Some(rustls::ProtocolVersion::TLSv1_3)
    );
    let (status, paired) = client.request(
        "POST",
        "/v1/pairing",
        "",
        Some(
            json!({"pairingToken": session.code.token, "deviceId": DEVICE,
        "deviceName": "Test phone", "kliszaVersion": "0.1.0", "futureField": true}),
        ),
    );
    assert_eq!(status, 200);
    let token = paired["deviceToken"].as_str().unwrap();
    let (status, state) = client.request("GET", "/v1/status", token, None);
    assert_eq!(status, 200);
    assert_eq!(state["maxParallelUploads"], 2);
    assert_eq!(state["chunkMaxBytes"], CHUNK_MAX_BYTES);
    let (status, ping) = client.request("GET", "/v1/ping", token, None);
    assert_eq!(status, 200);
    let timestamp = ping["serverTime"].as_str().unwrap();
    assert_eq!(timestamp.len(), 24);
    assert!(
        time::OffsetDateTime::parse(timestamp, &time::format_description::well_known::Rfc3339)
            .is_ok()
    );
    assert!(
        fixture
            .events
            .try_iter()
            .any(|event| matches!(event, ServerEvent::Paired { .. }))
    );
}

#[test]
fn plaintext_tls12_and_untrusted_certificates_are_rejected() {
    let fixture = Fixture::new();
    let session = fixture.server.begin_pairing(false).unwrap();
    let mut stream = TcpStream::connect(session.address).unwrap();
    stream
        .set_read_timeout(Some(Duration::from_secs(3)))
        .unwrap();
    stream
        .write_all(b"GET /v1/hello HTTP/1.1\r\nHost: ciemnia.local\r\n\r\n")
        .unwrap();
    let mut bytes = [0; 128];
    if let Ok(count) = stream.read(&mut bytes) {
        assert!(!bytes[..count].starts_with(b"HTTP/"));
    }
    let mut old_tls = Client::new(
        session.address,
        &fixture.server.certificate_der,
        &[&rustls::version::TLS12],
    );
    assert!(old_tls.0.conn.complete_io(&mut old_tls.0.sock).is_err());
    let other = Fixture::new();
    let mut wrong_cert = Client::new(
        session.address,
        &other.server.certificate_der,
        &[&rustls::version::TLS13],
    );
    assert!(
        wrong_cert
            .0
            .conn
            .complete_io(&mut wrong_cert.0.sock)
            .is_err()
    );
}

#[test]
fn version_and_authorization_apply_before_body_or_storage() {
    let fixture = Fixture::new();
    let (address, _) = fixture.pair();
    for version in [
        "",
        "Ciemnia-Protocol: 2\r\n",
        "Ciemnia-Protocol: 1\r\nCiemnia-Protocol: 1\r\n",
    ] {
        let mut client = fixture.client(address);
        client.send(
            format!("GET /v1/hello HTTP/1.1\r\nHost: ciemnia.local\r\n{version}\r\n").as_bytes(),
        );
        let (status, body) = client.response();
        assert_eq!(status, 426);
        assert_eq!(body["error"]["code"], "E-S3");
    }
    for (method, path) in [
        ("GET", "/v1/status"),
        ("GET", "/v1/ping"),
        ("POST", "/v1/batches"),
        ("DELETE", "/v1/pairing"),
        ("POST", "/v1/files"),
        ("POST", "/v1/diagnostics/throughput"),
    ] {
        let (status, body) = fixture.client(address).request(method, path, "", None);
        assert_eq!(status, 401);
        assert_eq!(body["error"]["code"], "E-S2");
    }
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
}

#[test]
fn listener_closes_and_existing_connection_reports_pause_or_revocation() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    fixture.server.set_receiving(false).unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let (status, body) = client.request("GET", "/v1/ping", &token, None);
    assert_eq!(status, 503);
    assert_eq!(body["error"]["code"], "E-C1");
    assert!(TcpStream::connect_timeout(&address, Duration::from_millis(200)).is_err());
    fixture.server.set_receiving(true).unwrap();
    let address = fixture.server.snapshot().unwrap().address.unwrap();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    fixture.server.forget_device().unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert_eq!(
        client.request("GET", "/v1/ping", &token, None).1["error"]["code"],
        "E-S2"
    );
    assert!(fixture.secrets.0.lock().unwrap().device.is_none());
}

#[test]
fn delete_pairing_and_fifth_wrong_token_close_listener() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    assert_eq!(
        fixture
            .client(address)
            .request("DELETE", "/v1/pairing", &token, None)
            .0,
        204
    );
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let session = fixture.server.begin_pairing(false).unwrap();
    for _ in 0..5 {
        let (status, body) = fixture.client(session.address).request(
            "POST",
            "/v1/pairing",
            "",
            Some(json!({"pairingToken":"wrong",
            "deviceId": DEVICE, "deviceName":"Test", "kliszaVersion":"0.1.0"})),
        );
        assert_eq!(status, 401);
        assert_eq!(body["error"]["code"], "E-S4");
    }
    assert!(fixture.server.snapshot().unwrap().address.is_none());
}

#[test]
fn all_storage_routes_delegate_and_preserve_protocol_statuses() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(
        client
            .request(
                "POST",
                "/v1/batches",
                &token,
                Some(json!({"batchId":DEVICE,"itemCount":1,"totalBytes":100}))
            )
            .0,
        201
    );
    assert_eq!(
        client
            .request("POST", "/v1/files", &token, Some(declaration()))
            .1["action"],
        "UPLOAD"
    );
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
    assert_eq!(client.response(), (200, json!({"offset":4})));
    assert_eq!(
        client
            .request("POST", &format!("/v1/files/{FILE}/commit"), &token, None)
            .1["receipt"]["fileId"],
        FILE
    );
    assert_eq!(
        client
            .request(
                "POST",
                "/v1/receipts/query",
                &token,
                Some(json!({"sha256":[HASH],"checkPresence":true}))
            )
            .0,
        200
    );
    assert_eq!(
        client
            .request(
                "POST",
                &format!("/v1/albums/{DEVICE}/rename"),
                &token,
                Some(json!({"newName":"Test"}))
            )
            .1["reason"],
        "NOT_MAPPED"
    );
    assert_eq!(
        client
            .request(
                "POST",
                &format!("/v1/batches/{DEVICE}/finish"),
                &token,
                None
            )
            .0,
        200
    );
    assert_eq!(
        client
            .request("DELETE", &format!("/v1/files/{FILE}"), &token, None)
            .0,
        204
    );
    let probe = fixture.storage.0.lock().unwrap();
    assert_eq!(
        probe.calls,
        [
            "open", "declare", "begin", "write", "commit", "query", "rename", "finish", "cancel"
        ]
    );
    assert!(
        probe
            .threads
            .iter()
            .all(|thread| thread == &probe.threads[0])
    );
    assert_ne!(probe.threads[0], std::thread::current().id());
}

#[test]
fn content_offset_conflict_and_storage_error_envelopes() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=99 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 0\r\n\r\n", Client::auth(&token)).as_bytes());
    assert_eq!(client.response(), (409, json!({"offset":0})));
    for code in [
        ErrorCode::C2,
        ErrorCode::C3,
        ErrorCode::C4,
        ErrorCode::C6,
        ErrorCode::F3,
    ] {
        fixture.storage.0.lock().unwrap().failure = Some(code);
        let (status, body) =
            fixture
                .client(address)
                .request("POST", "/v1/files", &token, Some(declaration()));
        assert_eq!(status, code.info().http_status.unwrap());
        let decoded: ErrorResponse = serde_json::from_value(body).unwrap();
        assert_eq!(decoded.error.code, code);
    }
}

#[test]
fn rejected_upload_drains_delayed_content_before_delivering_the_storage_error() {
    for code in [
        ErrorCode::F3,
        ErrorCode::C2,
        ErrorCode::C3,
        ErrorCode::C4,
        ErrorCode::C6,
    ] {
        for chunked in [false, true] {
            let fixture = Fixture::new();
            let (address, token) = fixture.pair();
            let mut client = fixture.client(address);
            let (sender, notices) = mpsc::channel();
            {
                let mut probe = fixture.storage.0.lock().unwrap();
                probe.failure = Some(code);
                probe.notices = Some(sender);
            }
            let body = media::jpeg_payload(128 * 1024);
            let framing = if chunked {
                "Transfer-Encoding: chunked\r\n".into()
            } else {
                format!("Content-Length: {}\r\n", body.len())
            };
            client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\n{framing}\r\n", Client::auth(&token)).as_bytes());
            assert_eq!(
                notices.recv_timeout(Duration::from_secs(3)).unwrap(),
                "begin"
            );
            for part in body.chunks(8192) {
                if chunked {
                    client.send(format!("{:x}\r\n", part.len()).as_bytes());
                }
                client.send(part);
                if chunked {
                    client.send(b"\r\n");
                }
            }
            if chunked {
                client.send(b"0\r\n\r\n");
            }
            let (status, body) = client.response();
            assert_eq!(status, code.info().http_status.unwrap());
            let error: ErrorResponse = serde_json::from_value(body).unwrap();
            assert_eq!(error.error.code, code);
            assert_eq!(error.error.class, code.info().class);
            {
                let mut probe = fixture.storage.0.lock().unwrap();
                assert_eq!(probe.calls, ["begin"]);
                assert!(probe.offsets.is_empty());
                assert!(probe.write_sizes.is_empty());
                probe.failure = None;
            }
            assert_eq!(
                fixture
                    .client(address)
                    .request("GET", "/v1/ping", &token, None)
                    .0,
                200
            );
        }
    }
}

#[test]
fn offset_conflict_drains_a_delayed_body_and_reuses_tls_without_writing_it() {
    for chunked in [false, true] {
        let fixture = Fixture::new();
        let (address, token) = fixture.pair();
        let mut client = fixture.client(address);
        let (sender, notices) = mpsc::channel();
        {
            let mut probe = fixture.storage.0.lock().unwrap();
            probe.offsets.insert(FILE.into(), 3);
            probe.notices = Some(sender);
        }
        let body = media::jpeg_payload(128 * 1024);
        let framing = if chunked {
            "Transfer-Encoding: chunked\r\n".into()
        } else {
            format!("Content-Length: {}\r\n", body.len())
        };
        client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\n{framing}\r\n", Client::auth(&token)).as_bytes());
        assert_eq!(
            notices.recv_timeout(Duration::from_secs(3)).unwrap(),
            "begin"
        );
        for part in body.chunks(8192) {
            if chunked {
                client.send(format!("{:x}\r\n", part.len()).as_bytes());
            }
            client.send(part);
            if chunked {
                client.send(b"\r\n");
            }
        }
        if chunked {
            client.send(b"0\r\n\r\n");
        }
        assert_eq!(client.response(), (409, json!({"offset":3})));
        assert!(fixture.storage.0.lock().unwrap().write_sizes.is_empty());
        client.send(format!("PUT /v1/files/{FILE}/content?offset=3 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
        assert_eq!(client.response(), (200, json!({"offset":7})));
        assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
        let probe = fixture.storage.0.lock().unwrap();
        assert_eq!(probe.offsets[FILE], 7);
        assert_eq!(probe.write_sizes.iter().sum::<usize>(), 4);
    }
}

#[test]
fn draining_a_rejected_upload_stops_on_pause_or_device_revocation() {
    for failure in [None, Some(ErrorCode::F3)] {
        for revoke in [false, true] {
            let fixture = Fixture::new();
            let (address, token) = fixture.pair();
            let mut client = fixture.client(address);
            let (sender, notices) = mpsc::channel();
            {
                let mut probe = fixture.storage.0.lock().unwrap();
                probe.failure = failure;
                probe.notices = Some(sender);
            }
            client.send(format!("PUT /v1/files/{FILE}/content?offset=99 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 32\r\n\r\n", Client::auth(&token)).as_bytes());
            assert_eq!(
                notices.recv_timeout(Duration::from_secs(3)).unwrap(),
                "begin"
            );
            let expected = if revoke {
                fixture.server.forget_device().unwrap();
                ErrorCode::S2
            } else {
                fixture.server.set_receiving(false).unwrap();
                ErrorCode::C1
            };
            let (status, response) = client.response();
            assert_eq!(status, expected.info().http_status.unwrap());
            assert_eq!(response["error"]["code"], expected.as_str());
            let probe = fixture.storage.0.lock().unwrap();
            assert_eq!(
                probe.offsets.get(FILE).copied(),
                failure.is_none().then_some(0)
            );
            assert!(probe.write_sizes.is_empty());
        }
    }
}

#[test]
fn json_metadata_and_receipt_query_limits_are_checked_before_storage() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    for (field, value, code) in [
        ("fileId", json!("../file"), "E-X1"),
        ("sha256", json!("A".repeat(64)), "E-X1"),
        ("takenLocalDate", json!("2026-02-30"), "E-X1"),
        ("size", json!(u64::MAX), "E-F4"),
    ] {
        let mut body = declaration();
        body[field] = value;
        assert_eq!(
            fixture
                .client(address)
                .request("POST", "/v1/files", &token, Some(body))
                .1["error"]["code"],
            code
        );
    }
    assert_eq!(
        fixture
            .client(address)
            .request(
                "POST",
                "/v1/receipts/query",
                &token,
                Some(json!({"sha256":vec![HASH;501],"checkPresence":false}))
            )
            .1["error"]["code"],
        "E-X1"
    );
    let mut client = fixture.client(address);
    client.send(format!("POST /v1/batches HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\nContent-Length: {}\r\n\r\n",Client::auth(&token),MAX_JSON_BYTES+1).as_bytes());
    assert_eq!(client.response().0, 413);
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
}

#[test]
fn throughput_discards_body_counts_bytes_and_checks_streaming_limits() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    client.send(format!("POST /v1/diagnostics/throughput HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nTransfer-Encoding: chunked\r\n\r\n4\r\ntest\r\n3\r\nxyz\r\n0\r\n\r\n",Client::auth(&token)).as_bytes());
    let (status, body) = client.response();
    assert_eq!(status, 200);
    assert_eq!(body["bytes"], 7);
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
    client.send(format!("POST /v1/diagnostics/throughput HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: {}\r\n\r\n",Client::auth(&token),MAX_THROUGHPUT_BYTES+1).as_bytes());
    assert_eq!(client.response().0, 413);
}

#[test]
fn private_ipv4_filter_and_qr_encoding_match_contract() {
    for address in [
        [10, 0, 0, 1],
        [172, 16, 0, 1],
        [172, 31, 255, 254],
        [192, 168, 0, 1],
        [169, 254, 1, 1],
        [127, 0, 0, 1],
    ] {
        assert!(allowed_peer(IpAddr::V4(Ipv4Addr::from(address))));
    }
    for address in [
        [0, 0, 0, 0],
        [172, 15, 0, 1],
        [172, 32, 0, 1],
        [100, 64, 0, 1],
        [192, 0, 2, 1],
        [224, 0, 0, 1],
        [255, 255, 255, 255],
    ] {
        assert!(!allowed_peer(IpAddr::V4(Ipv4Addr::from(address))));
    }
    assert!(!allowed_peer(IpAddr::V6(Ipv6Addr::LOCALHOST)));
    let uri = pairing_uri(
        "Ż & PC",
        &[
            Ipv4Addr::new(10, 0, 0, 1),
            Ipv4Addr::new(192, 168, 1, 1),
            Ipv4Addr::LOCALHOST,
        ],
        50850,
        "token",
        "fingerprint",
    );
    assert!(uri.contains("%C5%BB%20%26%20PC"));
    assert_eq!(
        uri.split("h=")
            .nth(1)
            .unwrap()
            .split('&')
            .next()
            .unwrap()
            .split(',')
            .count(),
        2
    );
}

#[test]
fn channel_delivers_before_waking_ui() {
    let (tx, rx) = mpsc::channel();
    let wakes = Arc::new(AtomicUsize::new(0));
    let count = wakes.clone();
    ChannelEvents::new(tx, move || {
        count.fetch_add(1, Ordering::SeqCst);
    })
    .emit(ServerEvent::PairingClosed);
    assert_eq!(rx.recv().unwrap(), ServerEvent::PairingClosed);
    assert_eq!(wakes.load(Ordering::SeqCst), 1);
}

#[test]
fn two_streaming_uploads_run_together_and_third_or_same_file_is_rejected() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (sender, notices) = mpsc::channel();
    fixture.storage.0.lock().unwrap().notices = Some(sender);
    let mut first = fixture.client(address);
    let mut second = fixture.client(address);
    for (client, file_id) in [(&mut first, FILE), (&mut second, FILE2)] {
        client.send(format!("PUT /v1/files/{file_id}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 8\r\n\r\ntest",Client::auth(&token)).as_bytes());
        assert_eq!(
            notices.recv_timeout(Duration::from_secs(3)).unwrap(),
            "begin"
        );
        assert_eq!(
            notices.recv_timeout(Duration::from_secs(3)).unwrap(),
            "write"
        );
    }
    for file_id in [FILE, FILE3] {
        let mut third = fixture.client(address);
        third.send(format!("PUT /v1/files/{file_id}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 0\r\n\r\n",Client::auth(&token)).as_bytes());
        assert_eq!(third.response().1["error"]["code"], "E-X1");
    }
    assert_eq!(
        fixture
            .client(address)
            .request("DELETE", &format!("/v1/files/{FILE}"), &token, None)
            .1["error"]["code"],
        "E-X1"
    );
    for client in [&mut first, &mut second] {
        client.send(b"more");
        assert_eq!(client.response(), (200, json!({"offset":8})));
    }
    assert_eq!(fixture.storage.0.lock().unwrap().offsets.len(), 2);
}

#[test]
fn authenticated_upload_stops_after_device_is_forgotten() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (sender, notices) = mpsc::channel();
    fixture.storage.0.lock().unwrap().notices = Some(sender);
    let mut client = fixture.client(address);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 8\r\n\r\ntest",Client::auth(&token)).as_bytes());
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        "begin"
    );
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        "write"
    );
    fixture.server.forget_device().unwrap();
    let (status, response) = client.response();
    assert_eq!(status, ErrorCode::S2.info().http_status.unwrap());
    assert_eq!(response["error"]["code"], "E-S2");
    assert_eq!(response["error"]["class"], "PERMANENT");
    assert_eq!(fixture.storage.0.lock().unwrap().offsets[FILE], 4);
}

#[test]
fn json_exact_limit_is_accepted_and_chunked_overflow_is_rejected() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut body = json!({"batchId":DEVICE,"itemCount":1,"totalBytes":100}).to_string();
    body.push_str(&" ".repeat(MAX_JSON_BYTES - body.len()));
    let mut client = fixture.client(address);
    client.send(format!("POST /v1/batches HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\nContent-Length: {}\r\n\r\n{body}",Client::auth(&token),body.len()).as_bytes());
    assert_eq!(client.response().0, 201);
    client.send(format!("POST /v1/batches HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\nTransfer-Encoding: chunked\r\n\r\n{:X}\r\n{body} \r\n0\r\n\r\n",Client::auth(&token),body.len()+1).as_bytes());
    assert_eq!(client.response().0, 413);
    assert_eq!(fixture.storage.0.lock().unwrap().calls, ["open"]);
}

#[test]
fn large_upload_and_throughput_remain_streamed_and_obey_exact_limits() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: {CHUNK_MAX_BYTES}\r\n\r\n",Client::auth(&token)).as_bytes());
    let block = vec![42; 64 * 1024];
    for _ in 0..CHUNK_MAX_BYTES / block.len() as u64 {
        client.send(&block);
    }
    assert_eq!(client.response(), (200, json!({"offset":CHUNK_MAX_BYTES})));
    {
        let probe = fixture.storage.0.lock().unwrap();
        assert!(probe.write_sizes.len() > 1);
        assert!(probe.write_sizes.iter().all(|size| *size <= 64 * 1024));
    }
    client.send(format!("POST /v1/diagnostics/throughput HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nTransfer-Encoding: chunked\r\n\r\n",Client::auth(&token)).as_bytes());
    for _ in 0..MAX_THROUGHPUT_BYTES / block.len() as u64 {
        client.send(b"10000\r\n");
        client.send(&block);
        client.send(b"\r\n");
    }
    client.send(b"0\r\n\r\n");
    assert_eq!(client.response().1["bytes"], MAX_THROUGHPUT_BYTES);
    client.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: {}\r\n\r\n",Client::auth(&token),CHUNK_MAX_BYTES+1).as_bytes());
    assert_eq!(client.response().0, 413);
}

#[test]
fn stopped_server_cancels_incomplete_tls_and_releases_port() {
    let fixture = Fixture::new();
    let session = fixture.server.begin_pairing(false).unwrap();
    let _incomplete = TcpStream::connect(session.address).unwrap();
    let start = std::time::Instant::now();
    drop(fixture);
    assert!(start.elapsed() < Duration::from_secs(2));
    assert!(TcpStream::connect(session.address).is_err());
}

#[test]
fn ui_can_send_without_waiting_and_is_woken_after_reply() {
    let fixture = Fixture::new();
    let (sender, mut receiver) = tokio::sync::oneshot::channel();
    fixture
        .server
        .try_command(ServerCommand::Snapshot(sender))
        .unwrap();
    assert_eq!(
        fixture.events.recv_timeout(Duration::from_secs(3)).unwrap(),
        ServerEvent::CommandCompleted
    );
    assert!(receiver.try_recv().unwrap().address.is_none());
}

#[test]
fn restart_reuses_pairing_and_certificate_then_opens_listener() {
    let fixture = Fixture::new();
    let (_, token) = fixture.pair();
    let secrets = fixture.secrets.clone();
    let certificate = fixture.server.certificate_der.clone();
    drop(fixture);
    let (sender, _) = mpsc::channel();
    let config = ServerConfig {
        bind_address: Ipv4Addr::LOCALHOST,
        preferred_port: 0,
        ..Default::default()
    };
    let server = ServerHandle::spawn(
        config,
        Box::new(secrets),
        Box::new(UnavailableStorage),
        Arc::new(ChannelEvents::new(sender, || {})),
    )
    .unwrap();
    assert_eq!(server.certificate_der, certificate);
    let address = server.snapshot().unwrap().address.unwrap();
    let mut client = Client::new(address, &certificate, &[&rustls::version::TLS13]);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    let (status, body) = client.request("POST", "/v1/files", &token, Some(declaration()));
    assert_eq!(status, 503);
    assert_eq!(body["error"]["code"], "E-C3");
    assert!(body.get("receipt").is_none());
}

#[test]
fn malformed_payloads_wrong_media_type_and_device_header_are_rejected() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    for (content_type, body) in [
        ("application/json", "{"),
        ("text/plain", "{}"),
        ("application/json", "null"),
    ] {
        let mut client = fixture.client(address);
        client.send(format!("POST /v1/files HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: {content_type}\r\nContent-Length: {}\r\n\r\n{body}",Client::auth(&token),body.len()).as_bytes());
        assert_eq!(client.response().1["error"]["code"], "E-X1");
    }
    for device in [
        "",
        "Klisza-Device: invalid\r\n",
        &format!("Klisza-Device: {DEVICE}\r\nKlisza-Device: {DEVICE}\r\n"),
    ] {
        let mut client = fixture.client(address);
        client.send(format!("GET /v1/ping HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\nAuthorization: Bearer {token}\r\n{device}\r\n").as_bytes());
        assert_eq!(client.response().1["error"]["code"], "E-S2");
    }
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
}

fn reserve_ports() -> Vec<std::net::TcpListener> {
    use std::net::TcpListener;
    let mut reserved = Vec::new();
    // Ephemeral ports may be fragmented by concurrent tests and TIME_WAIT sockets.
    for port in (10_000u16..30_000).step_by(20) {
        let Ok(first) = TcpListener::bind((Ipv4Addr::LOCALHOST, port)) else {
            continue;
        };
        let mut attempt = vec![first];
        for offset in 1..20 {
            match TcpListener::bind((Ipv4Addr::LOCALHOST, port + offset)) {
                Ok(listener) => attempt.push(listener),
                Err(_) => break,
            }
        }
        if attempt.len() == 20 {
            reserved = attempt;
            break;
        }
    }
    assert_eq!(reserved.len(), 20);
    reserved
}

#[test]
fn listener_skips_busy_port_and_reports_exhausted_port_range() {
    let mut reserved = reserve_ports();
    let port = reserved[0].local_addr().unwrap().port();
    let (sender, events) = mpsc::channel();
    let config = ServerConfig {
        bind_address: Ipv4Addr::LOCALHOST,
        preferred_port: port,
        ..Default::default()
    };
    let probe = discovery_support::Probe::default();
    let server = ServerHandle::spawn_with_discovery(
        config,
        Box::new(support::MemorySecrets::default()),
        Box::new(UnavailableStorage),
        Arc::new(ChannelEvents::new(sender, || {})),
        Box::new(probe.clone()),
    )
    .unwrap();
    assert!(matches!(server.begin_pairing(false), Err(ErrorCode::X1)));
    assert!(server.snapshot().unwrap().address.is_none());
    assert_eq!(
        server.snapshot().unwrap().failure,
        Some(ListenerFailure::PortUnavailable)
    );
    assert_eq!(
        events
            .try_iter()
            .filter(|event| *event == ServerEvent::ListenerFailed(ListenerFailure::PortUnavailable))
            .count(),
        1
    );
    assert!(probe.published.lock().unwrap().history.is_empty());
    reserved.truncate(1);
    let session = server.begin_pairing(false).unwrap();
    assert!(session.address.port() > port && session.address.port() <= port + 19);
    assert_eq!(
        probe
            .published
            .lock()
            .unwrap()
            .current
            .as_ref()
            .unwrap()
            .port,
        session.address.port()
    );
    assert!(server.snapshot().unwrap().failure.is_none());
    server.cancel_pairing().unwrap();
    assert!(server.snapshot().unwrap().address.is_none());
}

#[test]
fn paired_startup_port_failure_keeps_controller_alive_and_state_readable() {
    let (fixture, _) = discovered_fixture(true);
    fixture.pair();
    let secrets = fixture.secrets.clone();
    drop(fixture);
    let reserved = reserve_ports();
    let probe = discovery_support::Probe::default();
    let fixture = Fixture::with_discovery(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: reserved[0].local_addr().unwrap().port(),
            ..Default::default()
        },
        secrets,
        Box::new(probe.clone()),
    );
    let state = fixture.server.snapshot().unwrap();
    assert!(state.address.is_none());
    assert_eq!(state.failure, Some(ListenerFailure::PortUnavailable));
    assert!(state.device_name.is_some());
    assert!(probe.published.lock().unwrap().history.is_empty());
    drop(reserved);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    fixture.server.set_receiving(true).unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_some());
    assert!(fixture.server.snapshot().unwrap().failure.is_none());
}

#[test]
fn fifth_invalid_pairing_token_withdraws_advertisement() {
    let (fixture, probe) = discovered_fixture(true);
    let session = fixture.server.begin_pairing(false).unwrap();
    for _ in 0..5 {
        assert_eq!(fixture.client(session.address).request("POST", "/v1/pairing", "", Some(json!({
            "pairingToken":"wrong", "deviceId":DEVICE, "deviceName":"Test", "kliszaVersion":"0.2.0"
        }))).0, 401);
    }
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert_eq!(probe.published.lock().unwrap().withdrawals, 1);
}

#[cfg(feature = "test-faults")]
#[test]
fn injected_pairing_error_reads_delayed_json_before_closing_tls() {
    for chunked in [false, true] {
        let fixture = Fixture::with_discovery(
            ServerConfig {
                bind_address: Ipv4Addr::LOCALHOST,
                preferred_port: 0,
                test_faults: TestFaults {
                    fail: Some(ErrorCode::S4),
                    ..Default::default()
                },
                ..Default::default()
            },
            support::MemorySecrets::default(),
            Box::new(ciemnia_core::discovery::NoDiscovery),
        );
        let session = fixture.server.begin_pairing(false).unwrap();
        let mut client = fixture.client(session.address);
        let body = json!({
            "pairingToken": session.code.token,
            "deviceId": DEVICE,
            "deviceName": "Test phone",
            "kliszaVersion": "0.2.0"
        })
        .to_string();
        let framing = if chunked {
            "Transfer-Encoding: chunked\r\n".into()
        } else {
            format!("Content-Length: {}\r\n", body.len())
        };
        client.send(format!("POST /v1/pairing HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\nContent-Type: application/json\r\n{framing}\r\n").as_bytes());
        std::thread::sleep(Duration::from_millis(100));
        if chunked {
            client.send(format!("{:x}\r\n{body}\r\n0\r\n\r\n", body.len()).as_bytes());
        } else {
            client.send(body.as_bytes());
        }
        let (status, body) = client.response();
        assert_eq!(status, ErrorCode::S4.info().http_status.unwrap());
        let error: ErrorResponse = serde_json::from_value(body).unwrap();
        assert_eq!(error.error.code, ErrorCode::S4);
        let snapshot = fixture.server.snapshot().unwrap();
        assert!(snapshot.pairing_open);
        assert!(snapshot.device_name.is_none());
    }
}

#[test]
fn forgotten_device_error_waits_for_delayed_json_without_touching_storage() {
    for chunked in [false, true] {
        let fixture = Fixture::new();
        let (_, token) = fixture.pair();
        fixture.server.forget_device().unwrap();
        let session = fixture.server.begin_pairing(false).unwrap();
        let mut client = fixture.client(session.address);
        let body = json!({"sha256": [HASH], "checkPresence": true}).to_string();
        let framing = if chunked {
            "Transfer-Encoding: chunked\r\n".into()
        } else {
            format!("Content-Length: {}\r\n", body.len())
        };
        client.send(format!("POST /v1/receipts/query HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\n{framing}\r\n", Client::auth(&token)).as_bytes());
        std::thread::sleep(Duration::from_millis(100));
        if chunked {
            client.send(format!("{:x}\r\n{body}\r\n0\r\n\r\n", body.len()).as_bytes());
        } else {
            client.send(body.as_bytes());
        }
        let (status, error) = client.response();
        assert_eq!(status, 401);
        assert_eq!(error["error"]["code"], "E-S2");
        assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
        assert!(fixture.server.snapshot().unwrap().device_name.is_none());
    }
}

#[test]
fn paused_receiver_error_does_not_wait_for_json_body_or_execute_query() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/hello", "", None).0, 200);
    fixture.server.set_receiving(false).unwrap();
    client.send(format!("POST /v1/receipts/query HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\nContent-Length: 2\r\n\r\n", Client::auth(&token)).as_bytes());
    let (status, error) = client.response();
    assert_eq!(status, 503);
    assert_eq!(error["error"]["code"], "E-C1");
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
}

#[test]
fn oversized_unauthorized_body_is_rejected_without_waiting_for_content() {
    let fixture = Fixture::new();
    let (_, token) = fixture.pair();
    fixture.server.forget_device().unwrap();
    let session = fixture.server.begin_pairing(false).unwrap();
    let mut client = fixture.client(session.address);
    client.send(format!("POST /v1/receipts/query HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/json\r\nContent-Length: {}\r\n\r\n", Client::auth(&token), MAX_JSON_BYTES + 1).as_bytes());
    let (status, error) = client.response();
    assert_eq!(status, 401);
    assert_eq!(error["error"]["code"], "E-S2");
    assert!(fixture.storage.0.lock().unwrap().calls.is_empty());
}

#[cfg(feature = "test-faults")]
#[test]
fn pairing_expiration_withdraws_advertisement_without_polling() {
    let probe = discovery_support::Probe::default();
    let fixture = Fixture::with_discovery(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            test_faults: TestFaults {
                pairing_lifetime: Some(Duration::from_millis(150)),
                ..Default::default()
            },
            ..Default::default()
        },
        support::MemorySecrets::default(),
        Box::new(probe.clone()),
    );
    fixture.server.begin_pairing(false).unwrap();
    loop {
        if fixture.events.recv_timeout(Duration::from_secs(2)).unwrap()
            == ServerEvent::Listening(None)
        {
            break;
        }
    }
    assert!(probe.published.lock().unwrap().current.is_none());
    assert_eq!(probe.published.lock().unwrap().withdrawals, 1);
}

fn discovered_fixture(receiving: bool) -> (Fixture, discovery_support::Probe) {
    let probe = discovery_support::Probe::default();
    let fixture = Fixture::with_discovery(
        ServerConfig {
            name: "Test computer".into(),
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            receiving,
            ..Default::default()
        },
        support::MemorySecrets::default(),
        Box::new(probe.clone()),
    );
    (fixture, probe)
}

#[test]
fn advertisement_follows_receiving_pairing_and_forgetting_conditions() {
    let (fixture, probe) = discovered_fixture(false);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert!(probe.published.lock().unwrap().history.is_empty());
    assert!(matches!(
        fixture.server.begin_pairing(false),
        Err(ErrorCode::C1)
    ));
    fixture.server.set_receiving(true).unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let session = fixture.server.begin_pairing(false).unwrap();
    let advertisement = probe.published.lock().unwrap().current.clone().unwrap();
    assert_eq!(advertisement.name, "Test computer");
    assert_eq!(advertisement.ciemnia_id, fixture.server.ciemnia_id);
    assert_eq!(advertisement.port, session.address.port());
    fixture.server.cancel_pairing().unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert!(probe.published.lock().unwrap().current.is_none());
    let (address, token) = fixture.pair();
    fixture.server.cancel_pairing().unwrap();
    assert_eq!(fixture.server.snapshot().unwrap().address, Some(address));
    assert_eq!(probe.published.lock().unwrap().history.len(), 2);
    fixture.server.set_receiving(false).unwrap();
    assert!(probe.published.lock().unwrap().current.is_none());
    fixture.server.set_receiving(true).unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_some());
    let address = fixture.server.snapshot().unwrap().address.unwrap();
    assert_eq!(
        fixture
            .client(address)
            .request("GET", "/v1/ping", &token, None)
            .0,
        200
    );
    fixture.server.forget_device().unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let published = probe.published.lock().unwrap();
    assert!(published.current.is_none());
    assert_eq!(published.withdrawals, 3);
}

#[test]
fn pairing_cancellation_by_http_and_server_shutdown_withdraw_advertisement() {
    let (fixture, probe) = discovered_fixture(true);
    let (address, token) = fixture.pair();
    assert_eq!(
        fixture
            .client(address)
            .request("DELETE", "/v1/pairing", &token, None)
            .0,
        204
    );
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert_eq!(probe.published.lock().unwrap().withdrawals, 1);
    fixture.server.begin_pairing(false).unwrap();
    drop(fixture);
    assert!(probe.published.lock().unwrap().current.is_none());
    assert_eq!(probe.published.lock().unwrap().withdrawals, 2);
}

#[test]
fn advertisement_failure_closes_port_persists_error_and_allows_explicit_retry() {
    use std::sync::atomic::Ordering;
    let (fixture, probe) = discovered_fixture(true);
    probe.fail_publish.store(true, Ordering::SeqCst);
    assert!(matches!(
        fixture.server.begin_pairing(false),
        Err(ErrorCode::X1)
    ));
    let state = fixture.server.snapshot().unwrap();
    assert!(state.address.is_none());
    assert!(!state.pairing_open);
    assert_eq!(state.failure, Some(ListenerFailure::DiscoveryUnavailable));
    assert!(
        fixture.events.try_iter().any(
            |event| event == ServerEvent::ListenerFailed(ListenerFailure::DiscoveryUnavailable)
        )
    );
    probe.fail_publish.store(false, Ordering::SeqCst);
    fixture.server.begin_pairing(false).unwrap();
    assert!(fixture.server.snapshot().unwrap().failure.is_none());
    assert!(probe.published.lock().unwrap().current.is_some());
}

#[test]
fn asynchronous_daemon_failure_withdraws_and_closes_listener() {
    let (fixture, probe) = discovered_fixture(true);
    fixture.server.begin_pairing(false).unwrap();
    fixture.events.try_iter().for_each(drop);
    probe.raise_error();
    loop {
        if fixture.events.recv_timeout(Duration::from_secs(2)).unwrap()
            == ServerEvent::ListenerFailed(ListenerFailure::DiscoveryUnavailable)
        {
            break;
        }
    }
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert_eq!(probe.published.lock().unwrap().withdrawals, 1);
    fixture.server.set_receiving(true).unwrap();
    assert!(fixture.server.snapshot().unwrap().address.is_some());
    assert!(fixture.server.snapshot().unwrap().failure.is_none());
}

#[test]
fn cancelling_replacement_pairing_after_listener_failure_keeps_the_reported_failure() {
    let (fixture, probe) = discovered_fixture(true);
    fixture.pair();
    fixture.server.begin_pairing(true).unwrap();
    fixture.events.try_iter().for_each(drop);
    probe.raise_error();
    loop {
        if fixture.events.recv_timeout(Duration::from_secs(2)).unwrap()
            == ServerEvent::ListenerFailed(ListenerFailure::DiscoveryUnavailable)
        {
            break;
        }
    }
    assert_eq!(fixture.server.cancel_pairing(), Ok(()));
    let state = fixture.server.snapshot().unwrap();
    assert!(!state.pairing_open);
    assert!(state.address.is_none());
    assert_eq!(state.failure, Some(ListenerFailure::DiscoveryUnavailable));
}

#[cfg(feature = "test-faults")]
#[test]
fn pairing_code_expired_before_listening_is_rejected_without_stopping_the_server() {
    let fixture = Fixture::with_discovery(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            test_faults: TestFaults {
                pairing_lifetime: Some(Duration::ZERO),
                ..Default::default()
            },
            ..Default::default()
        },
        support::MemorySecrets::default(),
        Box::new(ciemnia_core::discovery::NoDiscovery),
    );
    assert!(matches!(
        fixture.server.begin_pairing(false),
        Err(ErrorCode::X1)
    ));
    let state = fixture.server.snapshot().unwrap();
    assert!(!state.pairing_open);
    assert!(state.address.is_none());
    assert_eq!(fixture.server.cancel_pairing(), Ok(()));
}

#[test]
fn withdrawal_failure_does_not_leave_tcp_port_open() {
    let (fixture, probe) = discovered_fixture(true);
    let session = fixture.server.begin_pairing(false).unwrap();
    probe
        .fail_withdraw
        .store(true, std::sync::atomic::Ordering::SeqCst);
    assert!(matches!(
        fixture.server.set_receiving(false),
        Err(ErrorCode::X1)
    ));
    assert_eq!(
        fixture.server.snapshot().unwrap().failure,
        Some(ListenerFailure::DiscoveryUnavailable)
    );
    assert!(TcpStream::connect_timeout(&session.address, Duration::from_millis(200)).is_err());
}

#[test]
fn paired_restart_listens_on_ipv4_wildcard_and_publishes_actual_port() {
    let (fixture, _) = discovered_fixture(true);
    fixture.pair();
    let secrets = fixture.secrets.clone();
    drop(fixture);
    let probe = discovery_support::Probe::default();
    let fixture = Fixture::with_discovery(
        ServerConfig {
            preferred_port: 0,
            ..Default::default()
        },
        secrets,
        Box::new(probe.clone()),
    );
    let state = fixture.server.snapshot().unwrap();
    assert_eq!(state.address.unwrap().ip(), Ipv4Addr::UNSPECIFIED);
    assert!(!state.pairing_open);
    assert!(state.device_name.is_some());
    assert_eq!(
        probe
            .published
            .lock()
            .unwrap()
            .current
            .as_ref()
            .unwrap()
            .port,
        state.address.unwrap().port()
    );
    assert_eq!(MAX_PARALLEL_UPLOADS, 2);
}

#[test]
fn disabling_receiving_closes_idle_keep_alive_connection_within_two_seconds() {
    let (fixture, _) = discovered_fixture(true);
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    let started = std::time::Instant::now();
    fixture.server.set_receiving(false).unwrap();
    client
        .0
        .sock
        .set_read_timeout(Some(Duration::from_millis(2300)))
        .unwrap();
    let mut byte = [0];
    match client.0.read(&mut byte) {
        Ok(0) => {}
        Err(error) => assert!(
            !matches!(
                error.kind(),
                std::io::ErrorKind::TimedOut | std::io::ErrorKind::WouldBlock
            ),
            "{error}"
        ),
        result => panic!("connection remained open: {result:?}"),
    }
    assert!(started.elapsed() < Duration::from_millis(2300));
    assert!(fixture.server.snapshot().unwrap().address.is_none());
}

fn wait_network_refresh(fixture: &Fixture) {
    let deadline = std::time::Instant::now() + Duration::from_secs(4);
    loop {
        if fixture
            .events
            .recv_timeout(deadline.saturating_duration_since(std::time::Instant::now()))
            .unwrap()
            == ServerEvent::NetworkRefreshed
        {
            break;
        }
    }
}

#[test]
fn network_refresh_republishes_same_port_without_interrupting_tls_or_pairing() {
    let (fixture, probe) = discovered_fixture(true);
    let session = fixture.server.begin_pairing(false).unwrap();
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().pairing_open);
    assert_eq!(
        fixture.server.snapshot().unwrap().address,
        Some(session.address)
    );
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    let before = probe.published.lock().unwrap().history.len();
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    let state = fixture.server.snapshot().unwrap();
    assert_eq!(state.address, Some(address));
    assert!(state.failure.is_none());
    let published = probe.published.lock().unwrap();
    assert_eq!(published.history.len(), before + 1);
    assert_eq!(published.withdrawals, 2);
    assert!(
        published
            .history
            .iter()
            .all(|item| item.port == address.port())
    );
    assert!(
        fixture
            .events
            .try_iter()
            .all(|event| event != ServerEvent::Listening(None))
    );
}

#[test]
fn network_refresh_respects_receiving_and_device_conditions() {
    let (fixture, probe) = discovered_fixture(true);
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert!(probe.published.lock().unwrap().history.is_empty());
    fixture.pair();
    fixture.server.set_receiving(false).unwrap();
    let before = probe.published.lock().unwrap().history.len();
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert_eq!(probe.published.lock().unwrap().history.len(), before);
    fixture.server.set_receiving(true).unwrap();
    fixture.server.forget_device().unwrap();
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    assert!(probe.published.lock().unwrap().current.is_none());
}

#[test]
fn network_refresh_retries_busy_ports_and_clears_failure_after_recovery() {
    let (fixture, _) = discovered_fixture(true);
    fixture.pair();
    let secrets = fixture.secrets.clone();
    drop(fixture);
    let mut reserved = reserve_ports();
    let port = reserved[0].local_addr().unwrap().port();
    let probe = discovery_support::Probe::default();
    let fixture = Fixture::with_discovery(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: port,
            ..Default::default()
        },
        secrets,
        Box::new(probe.clone()),
    );
    assert_eq!(
        fixture.server.snapshot().unwrap().failure,
        Some(ListenerFailure::PortUnavailable)
    );
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    reserved.truncate(1);
    fixture.server.network_refresh().request();
    wait_network_refresh(&fixture);
    let state = fixture.server.snapshot().unwrap();
    let address = state.address.unwrap();
    assert!(address.port() > port && address.port() <= port + 19);
    assert!(state.failure.is_none());
    assert_eq!(
        probe
            .published
            .lock()
            .unwrap()
            .current
            .as_ref()
            .unwrap()
            .port,
        address.port()
    );
}

#[test]
fn network_refresh_closes_listener_on_mdns_failure_and_recovers_on_next_event() {
    use std::sync::atomic::Ordering;
    for withdrawal in [false, true] {
        let (fixture, probe) = discovered_fixture(true);
        let (address, _) = fixture.pair();
        let fault = if withdrawal {
            &probe.fail_withdraw
        } else {
            &probe.fail_publish
        };
        fault.store(true, Ordering::SeqCst);
        fixture.server.network_refresh().request();
        wait_network_refresh(&fixture);
        let state = fixture.server.snapshot().unwrap();
        assert!(state.address.is_none());
        assert_eq!(state.failure, Some(ListenerFailure::DiscoveryUnavailable));
        assert!(TcpStream::connect_timeout(&address, Duration::from_millis(100)).is_err());
        assert!(probe.published.lock().unwrap().current.is_none());
        fault.store(false, Ordering::SeqCst);
        assert!(fixture.server.snapshot().unwrap().address.is_none());
        fixture.server.network_refresh().request();
        wait_network_refresh(&fixture);
        assert!(fixture.server.snapshot().unwrap().address.is_some());
        assert!(fixture.server.snapshot().unwrap().failure.is_none());
    }
}

#[test]
fn network_refresh_coalesces_bursts_even_when_command_queue_is_full() {
    let (fixture, probe) = discovered_fixture(true);
    fixture.pair();
    let entered = probe.pause_withdrawal();
    let refresh = fixture.server.network_refresh();
    refresh.request();
    entered.recv_timeout(Duration::from_secs(2)).unwrap();
    for _ in 0..16 {
        let (tx, _) = tokio::sync::oneshot::channel();
        fixture
            .server
            .try_command(ServerCommand::Snapshot(tx))
            .unwrap();
    }
    let (tx, _) = tokio::sync::oneshot::channel();
    assert_eq!(
        fixture.server.try_command(ServerCommand::Snapshot(tx)),
        Err(ErrorCode::X1)
    );
    for _ in 0..1000 {
        refresh.request();
    }
    probe.resume_withdrawal();
    wait_network_refresh(&fixture);
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_some());
    let published = probe.published.lock().unwrap();
    assert_eq!(published.history.len(), 3);
    assert_eq!(published.withdrawals, 2);
}

#[test]
fn network_refresh_does_not_republish_after_device_is_forgotten_during_withdrawal() {
    let (fixture, probe) = discovered_fixture(true);
    let (address, token) = fixture.pair();
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    let entered = probe.pause_withdrawal();
    fixture.server.network_refresh().request();
    entered.recv_timeout(Duration::from_secs(2)).unwrap();
    assert_eq!(client.request("DELETE", "/v1/pairing", &token, None).0, 204);
    probe.resume_withdrawal();
    wait_network_refresh(&fixture);
    assert!(fixture.server.snapshot().unwrap().address.is_none());
    let published = probe.published.lock().unwrap();
    assert!(published.current.is_none());
    assert_eq!(published.history.len(), 1);
    assert_eq!(published.withdrawals, 1);
}

struct BlockingCommitStorage {
    entered: mpsc::Sender<()>,
    release: Arc<(std::sync::Mutex<bool>, std::sync::Condvar)>,
}

impl Storage for BlockingCommitStorage {
    fn status(&mut self) -> StorageResult<StorageStatus> {
        Ok(StorageStatus {
            save_root_display: "Blocking".into(),
            free_bytes: 1_000_000_000,
            subfolder_layout: SubfolderLayout::ByAlbum,
        })
    }
    fn open_batch(&mut self, _: OpenBatchRequest) -> StorageResult<()> {
        Ok(())
    }
    fn finish_batch(&mut self, _: &str) -> StorageResult<FinishBatchResponse> {
        Ok(FinishBatchResponse {
            received: 0,
            deduplicated: 0,
            failed: vec![],
        })
    }
    fn declare_file(&mut self, _: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        Ok(DeclareFileResponse::Upload { offset: 0 })
    }
    fn begin_chunk(&mut self, _: &str, _: u64) -> StorageResult<()> {
        Ok(())
    }
    fn write_chunk(&mut self, _: &str, bytes: &[u8]) -> StorageResult<u64> {
        Ok(bytes.len() as u64)
    }
    fn commit_file(&mut self, file_id: &str) -> StorageResult<CommitFileResponse> {
        let _ = self.entered.send(());
        let (lock, condvar) = &*self.release;
        let mut done = lock.lock().unwrap();
        while !*done {
            done = condvar.wait(done).unwrap();
        }
        Ok(CommitFileResponse {
            receipt: Receipt {
                file_id: file_id.into(),
                sha256: HASH.into(),
                relative_path: "Test/test.jpg".into(),
                received_at: "2026-10-09T12:00:00.000Z".into(),
                via: ReceiptVia::Upload,
            },
        })
    }
    fn cancel_file(&mut self, _: &str) -> StorageResult<()> {
        Ok(())
    }
    fn query_receipts(&mut self, _: QueryReceiptsRequest) -> StorageResult<QueryReceiptsResponse> {
        Ok(QueryReceiptsResponse { items: vec![] })
    }
    fn rename_album(
        &mut self,
        _: &str,
        _: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        Ok(RenameAlbumResponse::NotMapped)
    }
}

#[test]
fn ping_stays_responsive_while_storage_commit_blocks() {
    let (entered_tx, entered_rx) = mpsc::channel();
    let release = Arc::new((std::sync::Mutex::new(false), std::sync::Condvar::new()));
    let (event_tx, _) = mpsc::channel();
    let server = ServerHandle::spawn(
        ServerConfig {
            bind_address: Ipv4Addr::LOCALHOST,
            preferred_port: 0,
            ..Default::default()
        },
        Box::new(support::MemorySecrets::default()),
        Box::new(BlockingCommitStorage {
            entered: entered_tx,
            release: release.clone(),
        }),
        Arc::new(ChannelEvents::new(event_tx, || {})),
    )
    .unwrap();
    let session = server.begin_pairing(false).unwrap();
    let mut pair_client = Client::new(
        session.address,
        &server.certificate_der,
        &[&rustls::version::TLS13],
    );
    let (_, reply) = pair_client.request(
        "POST",
        "/v1/pairing",
        "",
        Some(json!({ "pairingToken": session.code.token,
            "deviceId": DEVICE, "deviceName": "Test phone", "kliszaVersion": "0.1.0" })),
    );
    let token = reply["deviceToken"].as_str().unwrap().to_owned();
    let mut commit_client = Client::new(
        session.address,
        &server.certificate_der,
        &[&rustls::version::TLS13],
    );
    let commit_token = token.clone();
    let commit_thread = std::thread::spawn(move || {
        commit_client.request(
            "POST",
            &format!("/v1/files/{FILE}/commit"),
            &commit_token,
            None,
        )
    });
    entered_rx.recv_timeout(Duration::from_secs(3)).unwrap();
    let mut ping_client = Client::new(
        session.address,
        &server.certificate_der,
        &[&rustls::version::TLS13],
    );
    assert_eq!(ping_client.request("GET", "/v1/ping", &token, None).0, 200);
    {
        let (lock, condvar) = &*release;
        *lock.lock().unwrap() = true;
        condvar.notify_all();
    }
    assert_eq!(commit_thread.join().unwrap().0, 200);
}

#[test]
fn rename_album_waits_for_active_chunk_upload_and_409_keeps_warm_session() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let (sender, notices) = mpsc::channel();
    let (calls_tx, calls) = mpsc::channel();
    {
        let mut probe = fixture.storage.0.lock().unwrap();
        probe.session_notices = Some(sender);
        probe.notices = Some(calls_tx);
    }
    let mut first = fixture.client(address);
    first.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
    assert_eq!(first.response().0, 200);
    assert_eq!(
        notices.recv_timeout(Duration::from_secs(3)).unwrap(),
        format!("barrier:{FILE}")
    );
    while calls.try_recv().is_ok() {}

    let mut conflict = fixture.client(address);
    conflict.send(format!("PUT /v1/files/{FILE}/content?offset=0 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 4\r\n\r\ntest", Client::auth(&token)).as_bytes());
    assert_eq!(conflict.response(), (409, json!({"offset": 4})));
    assert!(notices.recv_timeout(Duration::from_millis(150)).is_err());

    first.send(format!("PUT /v1/files/{FILE}/content?offset=4 HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: 8\r\n\r\ntest", Client::auth(&token)).as_bytes());
    while calls.recv_timeout(Duration::from_secs(3)).unwrap() != "write" {}
    let mut renamer = fixture.client(address);
    let rename_token = token.clone();
    let rename_thread = std::thread::spawn(move || {
        renamer.request(
            "POST",
            &format!("/v1/albums/{DEVICE}/rename"),
            &rename_token,
            Some(json!({"newName": "Renamed"})),
        )
    });
    assert!(calls.recv_timeout(Duration::from_millis(150)).is_err());
    first.send(b"more");
    assert_eq!(first.response().0, 200);
    assert_eq!(rename_thread.join().unwrap().0, 200);
}

#[test]
fn idle_pre_auth_sockets_cannot_starve_paired_client_and_throughput_logs_operation() {
    let fixture = Fixture::new();
    let (address, token) = fixture.pair();
    let _idle: Vec<_> = (0..10)
        .map(|_| TcpStream::connect_timeout(&address, Duration::from_secs(3)).unwrap())
        .collect();
    std::thread::sleep(Duration::from_millis(50));
    let mut client = fixture.client(address);
    assert_eq!(client.request("GET", "/v1/ping", &token, None).0, 200);
    fixture.events.try_iter().for_each(drop);
    client.send(format!("POST /v1/diagnostics/throughput HTTP/1.1\r\nHost: ciemnia.local\r\nCiemnia-Protocol: 1\r\n{}Content-Type: application/octet-stream\r\nContent-Length: {}\r\n\r\n", Client::auth(&token), MAX_THROUGHPUT_BYTES + 1).as_bytes());
    assert_eq!(client.response().0, 413);
    let mut logged = false;
    let deadline = std::time::Instant::now() + Duration::from_secs(2);
    while let Ok(event) = fixture
        .events
        .recv_timeout(deadline.saturating_duration_since(std::time::Instant::now()))
    {
        if let ServerEvent::RequestCompleted {
            operation,
            status: 413,
            ..
        } = event
        {
            assert_eq!(operation, "throughput");
            logged = true;
            break;
        }
    }
    assert!(logged);
}

#[test]
fn interface_change_burst_debounces_into_one_refresh() {
    let (fixture, probe) = discovered_fixture(true);
    fixture.pair();
    fixture.events.try_iter().for_each(drop);
    let refresh = fixture.server.network_refresh();
    for _ in 0..100 {
        refresh.request_interface_change();
    }
    wait_network_refresh(&fixture);
    assert!(
        fixture
            .events
            .recv_timeout(Duration::from_millis(350))
            .is_err()
    );
    let published = probe.published.lock().unwrap();
    assert_eq!(published.history.len(), 2);
    assert_eq!(published.withdrawals, 1);
}
