use ciemnia_core::protocol::*;
use serde::{Serialize, de::DeserializeOwned};
use serde_json::{Value, json};

fn round_trip<T: Serialize + DeserializeOwned>(value: Value) {
    let parsed: T = serde_json::from_value(value.clone()).unwrap();
    assert_eq!(serde_json::to_value(parsed).unwrap(), value);
}

#[test]
fn tagged_file_actions_preserve_receipts_and_large_offsets() {
    round_trip::<DeclareFileResponse>(json!({"action": "UPLOAD", "offset": 5_000_000_000u64}));
    for action in ["ALREADY_RECEIVED", "COPIED_ON_PC"] {
        for via in ["UPLOAD", "DEDUP", "COPY"] {
            round_trip::<DeclareFileResponse>(json!({"action": action, "receipt": {
                "fileId": "synthetic-id", "sha256": "synthetic-hash",
                "relativePath": "Album/fixture.jpg", "receivedAt": "2026-10-04T12:30:01.456Z",
                "via": via
            }}));
        }
    }
    for invalid in [
        json!({"action": "UPLOAD"}),
        json!({"action": "UPLOAD", "offset": -1}),
        json!({"action": "ALREADY_RECEIVED", "offset": 0}),
        json!({"action": "COPIED_ON_PC", "receipt": {}}),
        json!({"action": "UNKNOWN", "offset": 0}),
    ] {
        assert!(serde_json::from_value::<DeclareFileResponse>(invalid).is_err());
    }
}

#[test]
fn rename_responses_are_unambiguous() {
    round_trip::<RenameAlbumResponse>(json!({"renamed": true, "relativeFolder": "Album"}));
    round_trip::<RenameAlbumResponse>(json!({"renamed": false, "reason": "NOT_MAPPED"}));
    for invalid in [
        json!({"renamed": true}),
        json!({"renamed": false}),
        json!({"renamed": false, "reason": "OTHER"}),
        json!({"renamed": true, "relativeFolder": "Album", "reason": "NOT_MAPPED"}),
        json!({"renamed": false, "relativeFolder": "Album", "reason": "NOT_MAPPED"}),
    ] {
        assert!(serde_json::from_value::<RenameAlbumResponse>(invalid).is_err());
    }
}

#[test]
fn unknown_fields_are_ignored_including_nested_objects() {
    let value = json!({"error": {"code": "E-C2", "message": "Brak miejsca na dysku",
        "class": "PERMANENT", "details": {"futureDetail": 1}, "futureField": true},
        "futureEnvelope": true});
    let parsed: ErrorResponse = serde_json::from_value(value).unwrap();
    assert_eq!(parsed.error.details["futureDetail"], 1);
    assert!(
        !serde_json::to_value(parsed).unwrap()["error"]
            .as_object()
            .unwrap()
            .contains_key("futureField")
    );
    let renamed: RenameAlbumResponse = serde_json::from_value(json!({
        "renamed": false, "reason": "NOT_MAPPED", "future": true
    }))
    .unwrap();
    assert_eq!(renamed, RenameAlbumResponse::NotMapped);
}

#[test]
fn offset_conflict_is_not_an_error_envelope() {
    round_trip::<OffsetResponse>(json!({"offset": 8_388_608}));
    assert!(serde_json::from_value::<ErrorResponse>(json!({"offset": 0})).is_err());
    assert!(serde_json::from_value::<OffsetResponse>(json!({"offset": 0.5})).is_err());
}

#[test]
fn bounded_errors_become_permanent_after_three_failures() {
    for entry in ERROR_CATALOG {
        assert_eq!(entry.code.class_after_attempts(0), entry.class);
        assert_eq!(entry.code.class_after_attempts(2), entry.class);
        let expected = if [ErrorCode::C6, ErrorCode::F2, ErrorCode::X1].contains(&entry.code) {
            ErrorClass::Permanent
        } else {
            entry.class
        };
        assert_eq!(entry.code.class_after_attempts(3), expected);
        assert_eq!(entry.code.class_after_attempts(u32::MAX), expected);
    }
}

#[test]
fn errors_use_wire_codes_and_catalog_titles() {
    for entry in ERROR_CATALOG {
        let response = ErrorResponse::new(entry.code, Default::default());
        let json = serde_json::to_value(&response).unwrap();
        assert_eq!(json["error"]["code"], entry.code.as_str());
        assert_eq!(json["error"]["message"], entry.title);
        assert_eq!(entry.code.to_string(), entry.code.as_str());
        assert_eq!(
            serde_json::from_value::<ErrorResponse>(json).unwrap(),
            response
        );
    }
}
