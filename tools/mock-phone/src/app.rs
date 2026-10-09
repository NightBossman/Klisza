use crate::{
    Result,
    cli::{Command, Options, PairUri},
    client::{Client, check_status},
    invalid,
    state::{State, save_json, uuid},
    transfer::{self, SendOutcome},
};
use ciemnia_core::protocol::*;
use ring::rand::{SecureRandom, SystemRandom};
use serde_json::{Value, json};
use std::collections::BTreeMap;
use std::fs;

pub enum Outcome {
    Json(Value),
    Interrupted,
}

pub fn execute(options: Options) -> Result<Outcome> {
    if let Command::Pair(uri) = &options.command {
        return pair(&options, uri);
    }
    let mut state = if let Some(address) = options
        .address
        .filter(|_| options.command == Command::Hello)
    {
        State {
            address,
            fingerprint: options.fingerprint.clone().unwrap(),
            device_id: uuid()?,
            device_token: String::new(),
            albums: BTreeMap::new(),
        }
    } else {
        State::load(&options.state)?
    };
    if let Some(address) = options.address {
        if options.fingerprint.as_ref() != Some(&state.fingerprint) {
            return Err(invalid("E-S1: override cannot change pinned certificate"));
        }
        state.address = address;
    }
    let mut client = Client::paired(&state)?;
    let result = match options.command {
        Command::Hello => serde_json::to_value(&client.hello)?,
        Command::Query(sha256) => {
            let result: QueryReceiptsResponse = client.json(
                "POST",
                "/v1/receipts/query",
                &QueryReceiptsRequest {
                    sha256,
                    check_presence: true,
                },
                200,
            )?;
            serde_json::to_value(result)?
        }
        Command::Rename(id, name) => {
            if state
                .albums
                .get(&name)
                .is_some_and(|existing| existing != &id)
            {
                return Err(invalid("album name belongs to another ID"));
            }
            let result: RenameAlbumResponse = client.json(
                "POST",
                &format!("/v1/albums/{id}/rename"),
                &RenameAlbumRequest {
                    new_name: name.clone(),
                },
                200,
            )?;
            if let Some(old_name) = state
                .albums
                .iter()
                .find(|(_, value)| **value == id)
                .map(|(key, _)| key.clone())
            {
                state.albums.remove(&old_name);
                state.albums.insert(name, id);
                state.save(&options.state)?;
            }
            serde_json::to_value(result)?
        }
        Command::Throughput => {
            let mut bytes = vec![0; 1024 * 1024];
            SystemRandom::new()
                .fill(&mut bytes)
                .map_err(|_| invalid("random unavailable"))?;
            let (code, bytes) = client.raw(
                "POST",
                "/v1/diagnostics/throughput",
                FILE_CONTENT_TYPE,
                &bytes,
            )?;
            check_status(code, 200, &bytes)?;
            let result: ThroughputResponse = serde_json::from_slice(&bytes)?;
            if result.bytes != 1024 * 1024 {
                return Err(invalid("invalid throughput byte count"));
            }
            serde_json::to_value(result)?
        }
        Command::Send {
            files,
            album,
            drop_after,
            resume,
        } => {
            let manifest = transfer::manifest_path(&options.state);
            let mut plan = if resume {
                transfer::load_plan(&manifest)?
            } else {
                if manifest.exists() && !transfer::load_plan(&manifest)?.finished {
                    return Err(invalid("unfinished batch exists; use send --resume"));
                }
                let mut plan = transfer::prepare(&mut state, files, album)?;
                plan.ciemnia_id = client.hello.ciemnia_id.clone();
                state.save(&options.state)?;
                save_json(&manifest, &plan)?;
                plan
            };
            return Ok(
                match transfer::send(&mut client, &state, &mut plan, &manifest, drop_after)? {
                    SendOutcome::Complete(value) => Outcome::Json(value),
                    SendOutcome::Interrupted => Outcome::Interrupted,
                },
            );
        }
        Command::Pair(_) | Command::Help => return Err(invalid("invalid execution mode")),
    };
    Ok(Outcome::Json(result))
}

fn pair(options: &Options, uri: &str) -> Result<Outcome> {
    let pairing = PairUri::parse(uri)?;
    let device_id = uuid()?;
    let mut last_error = invalid("pairing URI has no addresses");
    for address in pairing.addresses {
        let mut client = match Client::connect(address, &pairing.fingerprint, &device_id, "") {
            Ok(client) => client,
            Err(error) => {
                if error.to_string().contains("E-S1") || error.to_string().contains("E-S3") {
                    return Err(error);
                }
                last_error = error;
                continue;
            }
        };
        let result: PairingResponse = client.json(
            "POST",
            "/v1/pairing",
            &PairingRequest {
                pairing_token: pairing.token.clone(),
                device_id: device_id.clone(),
                device_name: "mock-phone".into(),
                klisza_version: env!("CARGO_PKG_VERSION").into(),
            },
            200,
        )?;
        if result.ciemnia_id != client.hello.ciemnia_id {
            return Err(invalid("E-S1: pairing identity mismatch"));
        }
        use base64::Engine;
        if base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(&result.device_token)?
            .len()
            != 32
        {
            return Err(invalid("invalid device token"));
        }
        State {
            address,
            fingerprint: pairing.fingerprint,
            device_id,
            device_token: result.device_token,
            albums: BTreeMap::new(),
        }
        .save(&options.state)?;
        let manifest = transfer::manifest_path(&options.state);
        if manifest.exists() {
            fs::remove_file(manifest)?;
        }
        return Ok(Outcome::Json(
            json!({"paired": true, "ciemniaId": result.ciemnia_id,
            "name": result.name, "appVersion": result.app_version}),
        ));
    }
    Err(last_error)
}
