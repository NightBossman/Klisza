use ciemnia_core::protocol::*;
use mock_phone::{
    Result,
    client::{Client, check_status},
    invalid,
    state::{State, uuid},
    transfer::{file_hash, prepare, validate_receipt},
};
use std::{
    fs::{self, File, OpenOptions},
    io::Write,
    path::PathBuf,
    time::Instant,
};

#[path = "../../demo-media/fixtures/protocol_payload.rs"]
mod media;

fn main() -> Result<()> {
    if cfg!(debug_assertions) {
        return Err(invalid("Resource measurements require a release build"));
    }
    let root = PathBuf::from(
        std::env::args_os()
            .nth(1)
            .ok_or_else(|| invalid("Expected probe directory"))?,
    );
    let root = fs::canonicalize(root)?;
    let local = fs::canonicalize("local")?;
    if !root.starts_with(&local) || root == local {
        return Err(invalid(
            "Resource data must stay in an isolated directory under local/",
        ));
    }
    let mode = std::env::args().nth(2).unwrap_or_else(|| "transfer".into());
    let mut state = State::load(&root.join("phone.json"))?;
    let mut client = Client::paired(&state)?;
    let status: StatusResponse = client.json("GET", "/v1/status", &(), 200)?;
    if !status.receiving || client.hello.pairing_open {
        return Err(invalid(
            "Expected paired, receiving, closed-pairing receiver",
        ));
    }
    if mode == "check" {
        println!("Paired release receiver ready; HTTPS active; pairing closed.");
        return Ok(());
    }
    if mode == "diagnose" {
        return diagnose(&root, &mut client);
    }
    let size = 1024u64 * 1024 * 1024;
    let input = root.join(format!("resource-{}.jpg", uuid()?));
    let mut block = media::jpeg_payload(1024 * 1024);
    block[3..39].copy_from_slice(uuid()?.as_bytes());
    let mut source = File::create(&input)?;
    source.write_all(&block)?;
    source.sync_all()?;
    drop(source);
    let mut plan = prepare(&mut state, vec![input.clone()], "Resource probe".into())?;
    let mut hash = ring::digest::Context::new(&ring::digest::SHA256);
    for _ in 0..1024 {
        hash.update(&block);
    }
    plan.batch.total_bytes = size;
    plan.files[0].request.size = size;
    plan.files[0].request.sha256 = hash
        .finish()
        .as_ref()
        .iter()
        .map(|byte| format!("{byte:02x}"))
        .collect();
    let request = &plan.files[0].request;
    let start = Instant::now();
    let _: serde_json::Value = client.json("POST", "/v1/batches", &plan.batch, 201)?;
    let declared: DeclareFileResponse = client.json("POST", "/v1/files", request, 200)?;
    if !matches!(declared, DeclareFileResponse::Upload { offset: 0 }) {
        return Err(invalid(
            "Measurement requires a fresh upload, without deduplication or copy",
        ));
    }
    let chunk = status.chunk_max_bytes.min(8 * 1024 * 1024) as usize;
    if chunk == 0 {
        return Err(invalid("Invalid chunk limit"));
    }
    let buffer: Vec<_> = block.iter().copied().cycle().take(chunk).collect();
    let content_started = Instant::now();
    let mut offset = 0;
    let mut network_seconds = 0.0;
    while offset < size {
        let count = buffer.len().min((size - offset) as usize);
        let phase = Instant::now();
        let path = format!("/v1/files/{}/content?offset={offset}", request.file_id);
        let (code, body) = client.raw("PUT", &path, FILE_CONTENT_TYPE, &buffer[..count])?;
        network_seconds += phase.elapsed().as_secs_f64();
        check_status(code, 200, &body)?;
        let acknowledged: OffsetResponse = serde_json::from_slice(&body)?;
        offset += count as u64;
        if acknowledged.offset != offset {
            return Err(invalid("Incorrect acknowledged offset"));
        }
    }
    let content_elapsed = content_started.elapsed().as_secs_f64();
    let setup_elapsed = start.elapsed().as_secs_f64() - content_elapsed;
    println!(
        "Batch setup and prepared payload: {setup_elapsed:.3} s; TLS, disk writes and acknowledgements: {network_seconds:.3} s."
    );
    let committed: CommitFileResponse = client.json(
        "POST",
        &format!("/v1/files/{}/commit", request.file_id),
        &(),
        200,
    )?;
    validate_receipt(&committed.receipt, request)?;
    if committed.receipt.via != ReceiptVia::Upload {
        return Err(invalid("Expected upload receipt"));
    }
    let finished: FinishBatchResponse = client.json(
        "POST",
        &format!("/v1/batches/{}/finish", plan.batch.batch_id),
        &(),
        200,
    )?;
    let elapsed = start.elapsed().as_secs_f64();
    println!(
        "Content: {content_elapsed:.3} s; durable commit and batch finish: {:.3} s.",
        elapsed - content_elapsed - setup_elapsed
    );
    if !finished.failed.is_empty() {
        return Err(invalid("Batch reported failures"));
    }
    let received = root
        .join("Pictures/Ciemnia")
        .join(&committed.receipt.relative_path);
    if file_hash(&received)? != (request.sha256.clone(), size) {
        return Err(invalid(
            "Received file failed independent SHA-256 verification",
        ));
    }
    let speed = size as f64 / content_elapsed / 1_000_000.0;
    let durable_speed = size as f64 / elapsed / 1_000_000.0;
    println!(
        "Upload: {size} bytes, content {speed:.3} MB/s, including durable receipt {durable_speed:.3} MB/s ({elapsed:.3} s); independent SHA-256 OK."
    );
    fs::remove_file(input)?;
    fs::remove_file(received)?;
    if speed < 200.0 {
        return Err(invalid("CI-ZASOBY-4: disk upload is below 200 MB/s"));
    }
    Ok(())
}

fn diagnose(root: &std::path::Path, client: &mut Client) -> Result<()> {
    let block = media::jpeg_payload(8 * 1024 * 1024);
    let size = block.len() * 128;
    let started = Instant::now();
    for _ in 0..128 {
        let (code, body) = client.raw(
            "POST",
            "/v1/diagnostics/throughput",
            FILE_CONTENT_TYPE,
            &block,
        )?;
        check_status(code, 200, &body)?;
        let result: ThroughputResponse = serde_json::from_slice(&body)?;
        if result.bytes != block.len() as u64 {
            return Err(invalid("Incorrect diagnostic byte count"));
        }
    }
    println!(
        "TLS without storage: {:.3} MB/s.",
        size as f64 / started.elapsed().as_secs_f64() / 1_000_000.0
    );
    let started = Instant::now();
    let mut hash = ring::digest::Context::new(&ring::digest::SHA256);
    for _ in 0..128 {
        hash.update(&block);
    }
    std::hint::black_box(hash.finish());
    println!(
        "SHA-256 without storage: {:.3} MB/s.",
        size as f64 / started.elapsed().as_secs_f64() / 1_000_000.0
    );
    for reopen in [false, true] {
        let input = root.join(format!("diagnostic-{}.part", uuid()?));
        let mut output = Some(File::create_new(&input)?);
        let started = Instant::now();
        let mut opening_seconds = 0.0;
        let mut hash = ring::digest::Context::new(&ring::digest::SHA256);
        for chunk in 0..128 {
            if reopen && chunk != 0 {
                drop(output.take());
                let opening = Instant::now();
                output = Some(OpenOptions::new().append(true).open(&input)?);
                opening_seconds += opening.elapsed().as_secs_f64();
            }
            for frame in block.chunks(1024 * 1024) {
                output.as_mut().unwrap().write_all(frame)?;
                hash.update(frame);
            }
        }
        let written = started.elapsed().as_secs_f64();
        output.as_ref().unwrap().sync_all()?;
        let durable = started.elapsed().as_secs_f64();
        drop(output);
        let expected: String = hash
            .finish()
            .as_ref()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect();
        if file_hash(&input)? != (expected, size as u64) {
            return Err(invalid(
                "Diagnostic file failed independent SHA-256 or length",
            ));
        }
        let mode = if reopen {
            "reopen every 8 MiB"
        } else {
            "one handle"
        };
        println!(
            "Disk and SHA-256, 1 MiB writes, {mode}: {:.3} MB/s ({written:.3} s); with durable flush: {:.3} MB/s; reopening: {opening_seconds:.3} s; independent SHA-256 and length OK.",
            size as f64 / written / 1_000_000.0,
            size as f64 / durable / 1_000_000.0
        );
        fs::remove_file(input)?;
    }
    Ok(())
}
