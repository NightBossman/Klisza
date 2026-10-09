use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use mock_phone::{
    cli::{self, Command, PairUri},
    client::read_response,
    state,
};
use std::{io::Cursor, path::PathBuf};

fn parse(args: &[&str]) -> mock_phone::Result<cli::Options> {
    cli::parse(args.iter().map(|v| (*v).into()).collect())
}

#[test]
fn all_required_commands_parse_and_keep_unicode() {
    for args in [
        vec!["hello"],
        vec!["throughput"],
        vec!["query", &"a".repeat(64)],
        vec![
            "rename-album",
            "93f04688-509c-4d9b-bf0a-6ebc8281ba17",
            "Zażółć",
        ],
    ] {
        assert!(parse(&args).is_ok());
    }
    assert_eq!(
        parse(&["send", "a.jpg", "--album", "Żółć", "--drop-after", "64"])
            .unwrap()
            .command,
        Command::Send {
            files: vec![PathBuf::from("a.jpg")],
            album: "Żółć".into(),
            drop_after: Some(64),
            resume: false
        }
    );
    assert!(parse(&["send", "--resume"]).is_ok());
}

#[test]
fn malformed_commands_are_rejected() {
    for args in [
        vec!["send"],
        vec!["send", "a.jpg", "--resume"],
        vec!["send", "a.jpg", "--drop-after", "0"],
        vec!["send", "a.jpg", "--drop-after"],
        vec!["query", "bad"],
        vec!["query"],
        vec!["hello", "extra"],
        vec!["rename-album", "bad", "Test"],
        vec!["--address", "127.0.0.1:1", "hello"],
        vec!["--bad", "x", "hello"],
    ] {
        assert!(parse(&args).is_err(), "{args:?}");
    }
    assert!(
        parse(
            &vec!["a".repeat(64); 501]
                .iter()
                .map(String::as_str)
                .chain(std::iter::once("query"))
                .collect::<Vec<_>>()
        )
        .is_err()
    );
}

fn uri() -> String {
    format!(
        "ciemnia://pair?v=1&h=127.0.0.1,192.168.1.1&p=50850&t={}&f={}&n=Za%C5%BC%C3%B3%C5%82%C4%87",
        URL_SAFE_NO_PAD.encode([1; 16]),
        URL_SAFE_NO_PAD.encode([2; 32])
    )
}

#[test]
fn pairing_uri_preserves_order_and_rejects_ambiguous_input() {
    let value = uri();
    let parsed = PairUri::parse(&value).unwrap();
    assert_eq!(parsed.addresses.len(), 2);
    assert_eq!(parsed.addresses[0].ip().to_string(), "127.0.0.1");
    assert!(parse(&["pair", &value]).is_ok());
    for invalid in [
        value.replace("v=1", "v=2"),
        value.replace("p=50850", "p=0"),
        value.replace("127.0.0.1", "8.8.8.8"),
        format!("{value}&v=1"),
        value.replace("n=", "n=%GG"),
        value.replace("ciemnia://pair", "http://pair"),
        value.replace("t=", "t=bad"),
    ] {
        assert!(PairUri::parse(&invalid).is_err());
    }
}

#[test]
fn response_reader_handles_chunking_and_keep_alive() {
    let mut bytes = Cursor::new(b"HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nTransfer-Encoding: chunked\r\n\r\n2\r\n{}\r\n0\r\n\r\nHTTP/1.1 204 No Content\r\nCiemnia-Protocol: 1\r\n\r\n");
    assert_eq!(read_response(&mut bytes).unwrap(), (200, b"{}".to_vec()));
    assert_eq!(read_response(&mut bytes).unwrap(), (204, vec![]));
}

#[test]
fn response_reader_bounds_and_validates_peer_input() {
    for bytes in [
        "HTTP/1.1 200 OK\r\nContent-Length: 0\r\n\r\n".to_string(),
        "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 2\r\nContent-Length: 0\r\n\r\n".into(),
        "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nCiemnia-Protocol: 1\r\nContent-Length: 0\r\n\r\n".into(),
        "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nContent-Length: 1048577\r\n\r\n".into(),
        "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nContent-Length: 0\r\nTransfer-Encoding: chunked\r\n\r\n".into(),
        "HTTP/1.1 200 OK\r\nCiemnia-Protocol: 1\r\nTransfer-Encoding: chunked\r\n\r\n100001\r\n".into(),
        "x".repeat(16385),
    ] { assert!(read_response(&mut Cursor::new(bytes)).is_err()); }
}

#[test]
fn generated_identifiers_and_hash_are_protocol_values() {
    let a = state::uuid().unwrap();
    assert!(cli::uuid_valid(&a));
    assert_ne!(a, state::uuid().unwrap());
    assert_eq!(
        state::hash(b"test"),
        "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08"
    );
}

#[test]
fn oversized_state_cannot_replace_existing_file_and_diagnostics_hide_secrets() {
    let directory =
        std::env::temp_dir().join(format!("mock-phone-limit-{}", state::uuid().unwrap()));
    std::fs::create_dir(&directory).unwrap();
    let path = directory.join("state.json");
    std::fs::write(&path, b"original").unwrap();
    assert!(state::save_json(&path, &"x".repeat(1024 * 1024)).is_err());
    assert_eq!(std::fs::read(&path).unwrap(), b"original");
    assert_eq!(std::fs::read_dir(&directory).unwrap().count(), 1);
    let secret = "DO_NOT_PRINT_THIS_SECRET";
    std::fs::write(&path, serde_json::to_vec(secret).unwrap()).unwrap();
    let error = state::State::load(&path).err().unwrap().to_string();
    assert!(!error.contains(secret));
    let bytes = serde_json::to_vec(&serde_json::json!({"error":{"code": secret}})).unwrap();
    let error = mock_phone::client::check_status(401, 200, &bytes)
        .unwrap_err()
        .to_string();
    assert!(!error.contains(secret));
    std::fs::remove_dir_all(directory).unwrap();
}

#[test]
fn query_limit_is_enforced_at_500_hashes() {
    let mut args = vec!["query".to_owned()];
    args.extend(vec!["a".repeat(64); 500]);
    assert!(cli::parse(args.clone()).is_ok());
    args.push("b".repeat(64));
    assert!(cli::parse(args).is_err());
}
