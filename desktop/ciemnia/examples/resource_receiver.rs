#![cfg_attr(windows, windows_subsystem = "windows")]

#[cfg(windows)]
fn main() -> Result<(), Box<dyn std::error::Error>> {
    use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
    use ciemnia::{
        app_data::{AppData, AppPaths, mark_welcome_sent},
        lifecycle::NamedMutex,
        runtime::Runtime,
    };
    use ciemnia_core::server::{PairedDevice, SecretStore, ServerIdentity};
    use ring::{
        digest,
        rand::{SecureRandom, SystemRandom},
    };
    use std::{
        fs,
        net::{Ipv4Addr, SocketAddrV4},
    };

    if cfg!(debug_assertions) {
        return Err("Resource measurements require a release build".into());
    }
    if std::env::args().nth(1).as_deref() == Some("--stop") {
        let id: u32 = std::env::args()
            .nth(2)
            .ok_or("Expected probe process ID")?
            .parse()?;
        ciemnia::lifecycle::request_stop(&format!("Ciemnia.ResourceProbe.{id}"))?;
        return Ok(());
    }
    let root = std::env::args_os()
        .nth(1)
        .ok_or("Expected an isolated directory under local/")?;
    let local = fs::canonicalize("local")?;
    let requested = std::path::PathBuf::from(root);
    let parent = fs::canonicalize(requested.parent().ok_or("Expected a probe subdirectory")?)?;
    if !parent.starts_with(&local) {
        return Err("Resource data must stay in an isolated directory under local/".into());
    }
    let requested = parent.join(
        requested
            .file_name()
            .ok_or("Expected a probe subdirectory")?,
    );
    if !requested.exists() {
        fs::create_dir(&requested)?;
    }
    let root = fs::canonicalize(requested)?;
    if !root.starts_with(&local) || root == local {
        return Err("Resource data must stay in an isolated directory under local/".into());
    }
    let paths = AppPaths {
        install_root: root.join("install"),
        data_root: root.join("data"),
        pictures_root: root.join("Pictures"),
        one_drive_roots: vec![],
    };
    let mut data = AppData::open(paths.clone())?;
    let mut token = [0; 32];
    SystemRandom::new()
        .fill(&mut token)
        .map_err(|_| "Random unavailable")?;
    let token = URL_SAFE_NO_PAD.encode(token);
    let device_id = "00000000-0000-4000-8000-000000000008";
    data.secrets.save_device(Some(&PairedDevice {
        device_id: device_id.into(),
        device_name: "Resource probe".into(),
        paired_at: "2026-10-12T00:00:00Z".into(),
        token_hash: digest::digest(&digest::SHA256, token.as_bytes())
            .as_ref()
            .try_into()?,
    }))?;
    let identity = ServerIdentity::load_or_create(&mut data.secrets)?;
    let pin = identity.qr_fingerprint();
    drop(identity);
    let mut config = data.loaded_config.config.clone();
    config.receiving = true;
    config.preferred_port = std::env::args()
        .nth(2)
        .map(|port| port.parse())
        .transpose()?
        .unwrap_or(50980);
    data.config_store.save(&config)?;
    mark_welcome_sent(&paths.data_root)?;
    drop(data);
    if std::env::args().nth(3).as_deref() == Some("100000") {
        use ciemnia_core::protocol::*;
        use std::io::{BufWriter, Write};
        let mut journal = BufWriter::new(fs::File::create_new(
            paths.data_root.join("receipts.jsonl"),
        )?);
        for number in 0..100_000u64 {
            let hash = format!("{number:064x}");
            let request = DeclareFileRequest {
                file_id: format!("00000000-0000-4000-8000-{number:012}"),
                batch_id: "10000000-0000-4000-8000-000000000000".into(),
                album: Album {
                    album_id: "20000000-0000-4000-8000-000000000000".into(),
                    name: "History".into(),
                },
                file_name: "demo.jpg".into(),
                mime_type: "image/jpeg".into(),
                sha256: hash.clone(),
                size: 128,
                mtime_ms: 0,
                taken_local_date: "2026-10-12".into(),
            };
            let entry = serde_json::json!({
                "fileId": request.file_id, "sha256": hash, "relativePath": "History/demo.jpg",
                "receivedAt": "2026-10-12T00:00:00.000Z", "via": ReceiptVia::Upload,
                "size": 128, "albumId": request.album.album_id,
                "saveRoot": config.save_root, "request": request,
            });
            serde_json::to_writer(&mut journal, &entry)?;
            journal.write_all(b"\n")?;
        }
        journal.flush()?;
        journal.get_ref().sync_all()?;
    }
    let name = format!("Ciemnia.ResourceProbe.{}", std::process::id());
    let _instance =
        NamedMutex::acquire(&format!("Local\\{name}"), 0)?.ok_or("Probe already running")?;
    let mut runtime = Runtime::new(paths)?;
    runtime.attach_system_lifecycle(&name)?;
    let port = runtime
        .listening_address()
        .map_err(|_| "Listener snapshot failed")?
        .ok_or("Probe listener unavailable")?
        .port();
    let state = serde_json::json!({
        "address": SocketAddrV4::new(Ipv4Addr::LOCALHOST, port),
        "fingerprint": pin,
        "device_id": device_id,
        "device_token": token,
        "albums": {}
    });
    fs::write(root.join("phone.json"), serde_json::to_vec(&state)?)?;
    fs::write(root.join("ready"), std::process::id().to_string())?;
    runtime.run()?;
    #[cfg(feature = "resource-profile")]
    fs::write(
        root.join("profile.json"),
        serde_json::to_vec_pretty(&ciemnia_core::resource_profile::report())?,
    )?;
    Ok(())
}

#[cfg(not(windows))]
fn main() {
    eprintln!("Resource measurements require Windows");
    std::process::exit(2);
}
