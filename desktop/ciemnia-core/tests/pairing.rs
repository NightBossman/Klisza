mod support;

use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use ciemnia_core::{
    protocol::{ErrorCode, PairingRequest},
    server::{PAIRING_LIFETIME, Pairing, ServerIdentity},
};
use std::time::{Duration, Instant};
use support::MemorySecrets;

const DEVICE: &str = "93f04688-509c-4d9b-bf0a-6ebc8281ba17";

fn request(token: String) -> PairingRequest {
    PairingRequest {
        pairing_token: token,
        device_id: DEVICE.into(),
        device_name: "Test phone".into(),
        klisza_version: "0.1.0".into(),
    }
}

#[test]
fn certificate_is_generated_once_and_reloaded_without_changing_identity() {
    let mut secrets = MemorySecrets::default();
    let first = ServerIdentity::load_or_create(&mut secrets).unwrap();
    let second = ServerIdentity::load_or_create(&mut secrets).unwrap();
    assert_eq!(first.certificate_der, second.certificate_der);
    assert_eq!(first.fingerprint, second.fingerprint);
    assert_eq!(first.ciemnia_id.len(), 16);
    assert_eq!(
        URL_SAFE_NO_PAD.decode(first.qr_fingerprint()).unwrap(),
        first.fingerprint
    );
    assert_eq!(secrets.0.lock().unwrap().identity_saves, 1);
    assert_ne!(
        first.certificate_der,
        ServerIdentity::load_or_create(&mut MemorySecrets::default())
            .unwrap()
            .certificate_der
    );
}

#[test]
fn corrupted_identity_and_failed_persistence_are_not_replaced_silently() {
    let mut secrets = MemorySecrets::default();
    ServerIdentity::load_or_create(&mut secrets).unwrap();
    secrets
        .0
        .lock()
        .unwrap()
        .identity
        .as_mut()
        .unwrap()
        .certificate_der
        .clear();
    assert!(ServerIdentity::load_or_create(&mut secrets).is_err());
    assert_eq!(secrets.0.lock().unwrap().identity_saves, 1);
    let mut failing = MemorySecrets::default();
    failing.0.lock().unwrap().fail_writes = true;
    assert!(ServerIdentity::load_or_create(&mut failing).is_err());
}

#[test]
fn pairing_is_single_use_persists_only_hash_and_survives_restart() {
    let secrets = MemorySecrets::default();
    let mut pairing = Pairing::load(Box::new(secrets.clone())).unwrap();
    let now = Instant::now();
    let code = pairing.begin(now, false).unwrap();
    assert_eq!(URL_SAFE_NO_PAD.decode(&code.token).unwrap().len(), 16);
    let replay = code.token.clone();
    let token = pairing.complete(request(code.token), now).unwrap();
    assert_eq!(URL_SAFE_NO_PAD.decode(&token).unwrap().len(), 32);
    assert!(!pairing.is_open(now));
    assert_eq!(
        pairing.complete(request(replay), now).err(),
        Some(ErrorCode::S4)
    );
    let saved = secrets.0.lock().unwrap();
    assert!(
        !serde_json::to_string(saved.device.as_ref().unwrap())
            .unwrap()
            .contains(&token)
    );
    drop(saved);
    let mut restarted = Pairing::load(Box::new(secrets)).unwrap();
    assert!(restarted.authorize(DEVICE, &token));
    assert!(!restarted.authorize("wrong", &token));
    assert!(!restarted.authorize(DEVICE, "wrong"));
    restarted.forget().unwrap();
    assert!(!restarted.authorize(DEVICE, &token));
}

#[test]
fn pairing_expires_at_five_minutes_and_closes_on_fifth_failure() {
    let mut pairing = Pairing::load(Box::new(MemorySecrets::default())).unwrap();
    let now = Instant::now();
    let code = pairing.begin(now, false).unwrap();
    assert!(pairing.is_open(now + PAIRING_LIFETIME - Duration::from_nanos(1)));
    assert_eq!(
        pairing
            .complete(request(code.token), now + PAIRING_LIFETIME)
            .err(),
        Some(ErrorCode::S4)
    );
    let code = pairing.begin(now, false).unwrap();
    for index in 1..=5 {
        assert_eq!(
            pairing.complete(request("wrong".into()), now).err(),
            Some(ErrorCode::S4)
        );
        assert_eq!(pairing.is_open(now), index < 5);
    }
    assert_eq!(
        pairing.complete(request(code.token), now).err(),
        Some(ErrorCode::S4)
    );
}

#[test]
fn replacement_requires_confirmation_and_revokes_previous_token_only_on_success() {
    let secrets = MemorySecrets::default();
    let mut pairing = Pairing::load(Box::new(secrets.clone())).unwrap();
    let now = Instant::now();
    let code = pairing.begin(now, false).unwrap();
    let old_token = pairing.complete(request(code.token), now).unwrap();
    assert_eq!(pairing.begin(now, false).err(), Some(ErrorCode::S2));
    let code = pairing.begin(now, true).unwrap();
    secrets.0.lock().unwrap().fail_writes = true;
    assert_eq!(
        pairing.complete(request(code.token.clone()), now).err(),
        Some(ErrorCode::C6)
    );
    assert!(pairing.authorize(DEVICE, &old_token));
    secrets.0.lock().unwrap().fail_writes = false;
    let new_token = pairing.complete(request(code.token), now).unwrap();
    assert!(!pairing.authorize(DEVICE, &old_token));
    assert!(pairing.authorize(DEVICE, &new_token));
}
