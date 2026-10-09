use std::collections::{BTreeMap, HashSet};

use ciemnia_core::protocol::*;
use serde::{Serialize, de::DeserializeOwned};
use serde_json::{Value, json};

const PROTOCOL: &str = include_str!("../../../docs/PROTOCOL.md");
type Check = fn(Value);

fn round_trip<T: Serialize + DeserializeOwned>(expected: Value) {
    let text = serde_json::to_vec(&expected).unwrap();
    let parsed: T = serde_json::from_slice(&text).unwrap();
    assert_eq!(serde_json::to_value(parsed).unwrap(), expected);
    let mut extended = expected.clone();
    add_unknown_fields(&mut extended);
    let parsed: T = serde_json::from_value(extended).unwrap();
    assert_eq!(serde_json::to_value(parsed).unwrap(), expected);
}

fn add_unknown_fields(value: &mut Value) {
    match value {
        Value::Object(fields) => {
            for (key, child) in fields.iter_mut() {
                if key != "details" {
                    add_unknown_fields(child);
                }
            }
            fields.insert("futureField".into(), json!({"nested": [1, true]}));
        }
        Value::Array(items) => items.iter_mut().for_each(add_unknown_fields),
        _ => {}
    }
}

fn json_blocks() -> Vec<Value> {
    PROTOCOL
        .split("```json")
        .skip(1)
        .map(|part| {
            let text = part.split("```").next().unwrap();
            serde_json::from_str(text).expect("documented JSON must remain valid")
        })
        .collect()
}

#[test]
fn all_fenced_protocol_examples_round_trip() {
    let checks: &[Check] = &[
        round_trip::<ErrorResponse>,
        round_trip::<HelloResponse>,
        round_trip::<PairingRequest>,
        round_trip::<StatusResponse>,
        round_trip::<OpenBatchRequest>,
        round_trip::<FinishBatchResponse>,
        round_trip::<DeclareFileRequest>,
        round_trip::<Receipt>,
        round_trip::<QueryReceiptsRequest>,
        round_trip::<QueryReceiptsResponse>,
    ];
    let examples = json_blocks();
    assert_eq!(
        examples.len(),
        checks.len(),
        "map every documented JSON block to a type"
    );
    for (check, example) in checks.iter().zip(examples) {
        check(example);
    }
}

#[test]
fn all_inline_protocol_examples_round_trip() {
    let receipt = json_blocks()
        .into_iter()
        .find(|value| value.get("via").is_some())
        .unwrap();
    let receipt = serde_json::to_string(&receipt).unwrap();
    let examples: Vec<Value> = PROTOCOL
        .lines()
        .flat_map(|line| line.split('`').skip(1).step_by(2))
        .filter(|text| text.starts_with('{') && text.ends_with('}'))
        .map(|text| {
            let expanded = text
                .replace("{…}", &receipt)
                .replace("<nowa długość>", "8388608")
                .replace("<faktyczna długość>", "4194304");
            serde_json::from_str(&expanded).expect("expand only documented JSON placeholders")
        })
        .collect();
    let checks: &[Check] = &[
        round_trip::<PairingResponse>,
        round_trip::<PingResponse>,
        round_trip::<ThroughputResponse>,
        round_trip::<DeclareFileResponse>,
        round_trip::<DeclareFileResponse>,
        round_trip::<DeclareFileResponse>,
        round_trip::<OffsetResponse>,
        round_trip::<OffsetResponse>,
        round_trip::<CommitFileResponse>,
        round_trip::<RenameAlbumRequest>,
        round_trip::<RenameAlbumResponse>,
        round_trip::<RenameAlbumResponse>,
    ];
    assert_eq!(
        examples.len(),
        checks.len(),
        "map every inline example to a type"
    );
    for (check, example) in checks.iter().zip(examples) {
        check(example);
    }
}

#[test]
fn error_catalog_matches_every_documented_row() {
    let mut seen = HashSet::new();
    for line in PROTOCOL.lines().filter(|line| line.starts_with("| E-")) {
        let cells: Vec<_> = line.split('|').map(str::trim).collect();
        let code: ErrorCode = serde_json::from_value(json!(cells[1])).unwrap();
        assert!(seen.insert(code), "duplicate catalog code");
        let entry = code.info();
        assert_eq!(entry.title, cells[2]);
        let detector = match cells[3] {
            "K" => ErrorDetector::Klisza,
            "C" => ErrorDetector::Ciemnia,
            "K, C" => ErrorDetector::Both,
            other => panic!("unknown detector: {other}"),
        };
        assert_eq!(entry.detector, detector);
        let class = cells[4].split_whitespace().next().unwrap();
        assert_eq!(serde_json::to_value(entry.class).unwrap(), class);
        assert_eq!(
            entry.transient_attempts,
            cells[4].contains("3×").then_some(3)
        );
        assert_eq!(entry.advice, cells[6]);
    }
    assert_eq!(seen.len(), 23);
    assert_eq!(seen.len(), ERROR_CATALOG.len());
    assert!(ERROR_CATALOG.iter().all(|entry| seen.contains(&entry.code)));
}

#[test]
fn error_http_mapping_matches_document_and_excludes_client_only_errors() {
    let table = PROTOCOL
        .split("**Mapowanie HTTP:**")
        .nth(1)
        .unwrap()
        .split("## 10.")
        .next()
        .unwrap();
    let mut documented = BTreeMap::new();
    for line in table.lines().filter(|line| line.starts_with("| ")) {
        let cells: Vec<_> = line.split('|').map(str::trim).collect();
        let Ok(status) = cells[1].parse::<u16>() else {
            continue;
        };
        for code in cells[2].split(|ch: char| !ch.is_ascii_alphanumeric() && ch != '-') {
            if code.starts_with("E-") {
                assert!(documented.insert(code.to_owned(), status).is_none());
            }
        }
    }
    let actual: BTreeMap<_, _> = ERROR_CATALOG
        .iter()
        .filter_map(|entry| {
            entry
                .http_status
                .map(|status| (entry.code.as_str().to_owned(), status))
        })
        .collect();
    assert_eq!(documented.len(), 13);
    assert_eq!(actual, documented);
    for entry in ERROR_CATALOG {
        assert_eq!(
            entry.http_status.is_none(),
            entry.detector == ErrorDetector::Klisza
        );
    }
}

#[test]
fn version_and_limits_match_the_contract() {
    assert!(PROTOCOL.contains(&format!("**Wersja protokołu: {PROTOCOL_VERSION}**")));
    assert!(PROTOCOL.contains(&format!("`{PROTOCOL_HEADER}: {PROTOCOL_VERSION}`")));
    assert!(PROTOCOL.contains(&format!("`{DEVICE_HEADER}: <deviceId>`")));
    let hello: HelloResponse = serde_json::from_value(json_blocks()[1].clone()).unwrap();
    assert_eq!(hello.protocol_version, PROTOCOL_VERSION);
    assert_eq!(MAX_JSON_BYTES, 1_048_576);
    assert_eq!(MAX_THROUGHPUT_BYTES, 16_777_216);
    assert_eq!(MAX_QUERY_HASHES, 500);
    assert!(PROTOCOL.contains("Treść JSON ma najwyżej 1 MiB"));
    assert!(PROTOCOL.contains("najwyżej 16 MiB"));
    assert!(PROTOCOL.contains(&format!("najwyżej {MAX_QUERY_HASHES} skrótów")));
    assert_eq!(JSON_CONTENT_TYPE, "application/json");
    assert_eq!(FILE_CONTENT_TYPE, "application/octet-stream");
}

#[test]
fn enum_spellings_match_documented_values() {
    for layout in ["NONE", "YEAR_MONTH", "YEAR_MONTH_DAY", "BY_ALBUM"] {
        assert!(PROTOCOL.contains(&format!("`{layout}`")));
        round_trip::<SubfolderLayout>(json!(layout));
    }
    for via in ["UPLOAD", "DEDUP", "COPY"] {
        assert!(PROTOCOL.contains(&format!("`{via}`")));
        round_trip::<ReceiptVia>(json!(via));
    }
    for invalid in ["upload", "BY-ALBUM", "UNKNOWN"] {
        assert!(serde_json::from_value::<ReceiptVia>(json!(invalid)).is_err());
        assert!(serde_json::from_value::<SubfolderLayout>(json!(invalid)).is_err());
    }
}

#[test]
fn file_declaration_requires_album_and_retains_wire_strings() {
    let original = json_blocks()[6].clone();
    let parsed: DeclareFileRequest = serde_json::from_value(original.clone()).unwrap();
    assert_eq!(parsed.taken_local_date, "2026-10-03");
    assert_eq!(parsed.mtime_ms, 1_759_493_722_000);
    let mut missing_album = original;
    missing_album.as_object_mut().unwrap().remove("album");
    assert!(serde_json::from_value::<DeclareFileRequest>(missing_album).is_err());
    let receipt: Receipt = serde_json::from_value(json_blocks()[7].clone()).unwrap();
    assert_eq!(receipt.received_at, "2026-10-04T12:30:01.456Z");
    assert!(!receipt.relative_path.contains('\\'));
    assert!(!receipt.relative_path.starts_with('/'));
}

#[test]
fn numeric_fields_do_not_truncate_large_sizes() {
    let mut value = json_blocks()[3].clone();
    for field in ["freeBytes", "maxFileBytes", "chunkMaxBytes"] {
        value[field] = json!(u64::MAX);
    }
    round_trip::<StatusResponse>(value.clone());
    for field in [
        "freeBytes",
        "maxFileBytes",
        "maxParallelUploads",
        "chunkMaxBytes",
    ] {
        for bad in [json!(-1), json!(1.5), json!("4294967296")] {
            let mut invalid = value.clone();
            invalid[field] = bad;
            assert!(serde_json::from_value::<StatusResponse>(invalid).is_err());
        }
    }
    value["maxParallelUploads"] = json!(u64::MAX);
    assert!(serde_json::from_value::<StatusResponse>(value).is_err());
}
