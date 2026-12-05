use crate::{
    Result,
    client::{Client, check_status},
    invalid,
    state::{State, save_json, uuid},
};
use ciemnia_core::protocol::*;
use ring::digest::{Context, SHA256};
use serde::{Deserialize, Serialize};
use serde_json::{Value, json};
use std::{
    fs::{self, File},
    io::{Read, Seek, SeekFrom},
    path::{Path, PathBuf},
    time::UNIX_EPOCH,
};

#[derive(Serialize, Deserialize)]
pub struct PlannedFile {
    pub path: PathBuf,
    pub request: DeclareFileRequest,
    pub receipt: Option<Receipt>,
}

#[derive(Serialize, Deserialize)]
pub struct BatchPlan {
    pub device_id: String,
    pub ciemnia_id: String,
    pub batch: OpenBatchRequest,
    pub files: Vec<PlannedFile>,
    pub opened: bool,
    pub finished: bool,
}

pub fn manifest_path(state_path: &Path) -> PathBuf {
    state_path.with_extension("batch.json")
}

pub fn file_hash(path: &Path) -> Result<(String, u64)> {
    let mut file = File::open(path)?;
    let mut digest = Context::new(&SHA256);
    let mut buffer = [0; 64 * 1024];
    let mut size = 0;
    loop {
        let count = file.read(&mut buffer)?;
        if count == 0 {
            break;
        }
        digest.update(&buffer[..count]);
        size += count as u64;
    }
    Ok((
        digest
            .finish()
            .as_ref()
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect(),
        size,
    ))
}

pub fn prepare(state: &mut State, paths: Vec<PathBuf>, album_name: String) -> Result<BatchPlan> {
    let album_id = match state.albums.get(&album_name) {
        Some(id) => id.clone(),
        None => {
            let id = uuid()?;
            state.albums.insert(album_name.clone(), id.clone());
            id
        }
    };
    let batch_id = uuid()?;
    let mut files = Vec::new();
    let mut total_bytes = 0u64;
    for path in paths {
        let path = fs::canonicalize(path)?;
        let metadata = fs::metadata(&path)?;
        if !metadata.is_file() {
            return Err(invalid("input is not a regular file"));
        }
        let (sha256, size) = file_hash(&path)?;
        let modified = metadata.modified()?.duration_since(UNIX_EPOCH)?;
        let mtime_ms = i64::try_from(modified.as_millis())?;
        let date = time::OffsetDateTime::from_unix_timestamp(modified.as_secs().try_into()?)?
            .date()
            .to_string();
        let file_name = path
            .file_name()
            .and_then(|v| v.to_str())
            .ok_or_else(|| invalid("file name is not UTF-8"))?
            .to_owned();
        let mime_type = mime(&path).into();
        total_bytes = total_bytes
            .checked_add(size)
            .ok_or_else(|| invalid("batch size overflow"))?;
        files.push(PlannedFile {
            path,
            request: DeclareFileRequest {
                file_id: uuid()?,
                batch_id: batch_id.clone(),
                sha256,
                size,
                file_name,
                mime_type,
                mtime_ms,
                taken_local_date: date,
                album: Album {
                    album_id: album_id.clone(),
                    name: album_name.clone(),
                },
            },
            receipt: None,
        });
    }
    Ok(BatchPlan {
        device_id: state.device_id.clone(),
        ciemnia_id: String::new(),
        batch: OpenBatchRequest {
            batch_id,
            item_count: files.len() as u64,
            total_bytes,
            video_count: None,
            device_name: None,
        },
        files,
        opened: false,
        finished: false,
    })
}

pub fn load_plan(path: &Path) -> Result<BatchPlan> {
    let mut bytes = Vec::new();
    File::open(path)?
        .take(MAX_JSON_BYTES as u64 + 1)
        .read_to_end(&mut bytes)?;
    if bytes.len() > MAX_JSON_BYTES {
        return Err(invalid("manifest exceeds 1 MiB"));
    }
    serde_json::from_slice(&bytes).map_err(|_| invalid("invalid manifest JSON"))
}

#[derive(Debug, PartialEq, Eq)]
pub enum SendOutcome {
    Complete(Value),
    Interrupted,
}

pub fn send(
    client: &mut Client,
    state: &State,
    plan: &mut BatchPlan,
    manifest: &Path,
    drop_after: Option<u64>,
) -> Result<SendOutcome> {
    if plan.device_id != state.device_id || plan.ciemnia_id != client.hello.ciemnia_id {
        return Err(invalid("manifest belongs to another paired device"));
    }
    if plan.finished {
        return Err(invalid("batch is already finished"));
    }
    let pending_bytes = plan
        .files
        .iter()
        .filter(|file| file.receipt.is_none())
        .try_fold(0u64, |sum, file| sum.checked_add(file.request.size))
        .ok_or_else(|| invalid("batch size overflow"))?;
    if drop_after.is_some_and(|drop| drop >= pending_bytes) {
        return Err(invalid(
            "drop threshold must leave at least one unsent byte",
        ));
    }
    for file in &plan.files {
        if file.receipt.is_none()
            && file_hash(&file.path)? != (file.request.sha256.clone(), file.request.size)
        {
            return Err(invalid("source file changed; refusing to resume"));
        }
    }
    let status: StatusResponse = client.json("GET", "/v1/status", &(), 200)?;
    if !status.receiving {
        return Err(invalid("E-C1: receiving disabled"));
    }
    let chunk_max = status.chunk_max_bytes.min(8 * 1024 * 1024);
    if chunk_max == 0 {
        return Err(invalid("invalid chunk limit"));
    }
    if !plan.opened {
        let _: Value = client.json("POST", "/v1/batches", &plan.batch, 201)?;
        plan.opened = true;
        save_json(manifest, plan)?;
    }
    let mut remaining_drop = drop_after;
    for index in 0..plan.files.len() {
        if plan.files[index].receipt.is_some() {
            continue;
        }
        let request = plan.files[index].request.clone();
        let response: DeclareFileResponse = client.json("POST", "/v1/files", &request, 200)?;
        let receipt = match response {
            DeclareFileResponse::AlreadyReceived { receipt }
            | DeclareFileResponse::CopiedOnPc { receipt } => receipt,
            DeclareFileResponse::Upload { mut offset } => {
                if offset > request.size {
                    return Err(invalid("server offset exceeds file size"));
                }
                let mut file = File::open(&plan.files[index].path)?;
                let mut conflicts = 0;
                while offset < request.size {
                    let size = chunk_max.min(request.size - offset) as usize;
                    let mut bytes = vec![0; size];
                    file.seek(SeekFrom::Start(offset))?;
                    file.read_exact(&mut bytes)?;
                    let path = format!("/v1/files/{}/content?offset={offset}", request.file_id);
                    if let Some(drop) = remaining_drop.filter(|drop| *drop < size as u64) {
                        client.interrupt(&path, &bytes[..drop as usize], size as u64)?;
                        return Ok(SendOutcome::Interrupted);
                    }
                    let (code, bytes_response) =
                        client.raw("PUT", &path, FILE_CONTENT_TYPE, &bytes)?;
                    if code == 409 {
                        let actual: OffsetResponse = serde_json::from_slice(&bytes_response)?;
                        if actual.offset > request.size || conflicts >= 3 {
                            return Err(invalid("invalid or repeated offset conflict"));
                        }
                        offset = actual.offset;
                        conflicts += 1;
                    } else {
                        check_status(code, 200, &bytes_response)?;
                        let actual: OffsetResponse = serde_json::from_slice(&bytes_response)?;
                        if actual.offset != offset + size as u64 {
                            return Err(invalid("server acknowledged an incorrect offset"));
                        }
                        offset = actual.offset;
                        conflicts = 0;
                        remaining_drop = remaining_drop.map(|drop| drop - size as u64);
                    }
                }
                let committed: CommitFileResponse = client.json(
                    "POST",
                    &format!("/v1/files/{}/commit", request.file_id),
                    &(),
                    200,
                )?;
                committed.receipt
            }
        };
        validate_receipt(&receipt, &request)?;
        plan.files[index].receipt = Some(receipt);
        save_json(manifest, plan)?;
    }
    if drop_after.is_some() {
        return Err(invalid(
            "drop threshold was not reached; batch remains open for --resume",
        ));
    }
    let finished: FinishBatchResponse = client.json(
        "POST",
        &format!("/v1/batches/{}/finish", plan.batch.batch_id),
        &(),
        200,
    )?;
    if !finished.failed.is_empty() {
        return Err(invalid("server reported failed files"));
    }
    plan.finished = true;
    save_json(manifest, plan)?;
    Ok(SendOutcome::Complete(
        json!({ "batchId": plan.batch.batch_id, "result": finished,
        "receipts": plan.files.iter().filter_map(|file| file.receipt.as_ref()).collect::<Vec<_>>() }),
    ))
}

pub fn validate_receipt(receipt: &Receipt, request: &DeclareFileRequest) -> Result<()> {
    let path = &receipt.relative_path;
    if receipt.file_id != request.file_id
        || receipt.sha256 != request.sha256
        || path.is_empty()
        || path.starts_with('/')
        || path.contains(['\\', ':'])
        || path
            .split('/')
            .any(|part| part.is_empty() || part == "." || part == "..")
    {
        return Err(invalid("E-F2: invalid receipt"));
    }
    Ok(())
}

fn mime(path: &Path) -> &'static str {
    match path
        .extension()
        .and_then(|v| v.to_str())
        .unwrap_or("")
        .to_ascii_lowercase()
        .as_str()
    {
        "jpg" | "jpeg" => "image/jpeg",
        "png" => "image/png",
        "gif" => "image/gif",
        "webp" => "image/webp",
        "bmp" => "image/bmp",
        "heic" => "image/heic",
        "heif" => "image/heif",
        "avif" => "image/avif",
        "dng" => "image/x-adobe-dng",
        "tif" | "tiff" => "image/tiff",
        "jxl" => "image/jxl",
        "mp4" | "m4v" => "video/mp4",
        "mov" => "video/quicktime",
        "3gp" => "video/3gpp",
        "mkv" => "video/x-matroska",
        "webm" => "video/webm",
        _ => "application/octet-stream",
    }
}
