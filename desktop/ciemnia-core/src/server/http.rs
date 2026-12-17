use std::{
    convert::Infallible,
    sync::{
        Arc,
        atomic::{AtomicBool, Ordering},
    },
    time::{Duration, Instant},
};

use http_body_util::{BodyExt, Full};
use hyper::{
    Request, Response,
    body::{Bytes, Incoming},
    header::{CONNECTION, CONTENT_TYPE},
};
use serde::{Serialize, de::DeserializeOwned};

use super::{
    CHUNK_MAX_BYTES, MAX_PARALLEL_UPLOADS, ServerEvent, StorageError,
    identity::timestamp,
    runtime::{Shared, close_write_sessions, run_storage},
    validation::{date, hash, uuid_v4},
};
use crate::protocol::*;

type Reply = Response<Full<Bytes>>;
type Result<T> = std::result::Result<T, StorageError>;

pub(crate) async fn handle(
    state: Shared,
    request: Request<Incoming>,
    #[cfg(feature = "test-faults")] disconnect: std::sync::Arc<tokio::sync::Notify>,
) -> std::result::Result<Reply, Infallible> {
    let path: Vec<_> = request.uri().path().split('/').collect();
    let operation = match path.get(2).copied() {
        Some("hello") => "hello",
        Some("pairing") => "pairing",
        Some("status") => "status",
        Some("batches") => "batch",
        Some("files") => "file",
        Some("receipts") => "receipts",
        Some("albums") => "album",
        Some("throughput") => "throughput",
        _ => "unknown",
    };
    let item_id = path
        .get(3)
        .filter(|value| uuid_v4(value))
        .map(|value| value.to_string());
    let file_id = (operation == "file").then(|| item_id.clone()).flatten();
    let batch_id = (operation == "batch").then_some(item_id).flatten();
    #[cfg(feature = "test-faults")]
    let slow = state.borrow().config.test_faults.slow;
    #[cfg(feature = "test-faults")]
    if !slow.is_zero() {
        tokio::time::sleep(slow).await;
    }
    let result = dispatch(
        state.clone(),
        request,
        #[cfg(feature = "test-faults")]
        disconnect,
    )
    .await;
    let (reply, code) = match result {
        Ok(reply) => (reply, None),
        Err(StorageError::Protocol(code)) => (error(code), Some(code)),
        Err(StorageError::Offset(offset)) => (json(409, &OffsetResponse { offset }), None),
    };
    state.borrow().events.emit(ServerEvent::RequestCompleted {
        operation,
        file_id,
        batch_id,
        status: reply.status().as_u16(),
        code,
    });
    Ok(reply)
}

fn json(status: u16, value: &impl Serialize) -> Reply {
    let bytes = serde_json::to_vec(value).expect("protocol response serialization");
    Response::builder()
        .status(status)
        .header(PROTOCOL_HEADER, "1")
        .header(CONTENT_TYPE, JSON_CONTENT_TYPE)
        .body(Full::new(Bytes::from(bytes)))
        .expect("valid response")
}

fn empty(status: u16) -> Reply {
    Response::builder()
        .status(status)
        .header(PROTOCOL_HEADER, "1")
        .body(Full::new(Bytes::new()))
        .expect("valid empty response")
}

fn error(code: ErrorCode) -> Reply {
    let mut reply = json(
        code.info().http_status.unwrap_or(500),
        &ErrorResponse::new(code, Default::default()),
    );
    reply
        .headers_mut()
        .insert(CONNECTION, "close".parse().unwrap());
    reply
}

fn header<'a>(request: &'a Request<Incoming>, name: &str) -> Option<&'a str> {
    let mut values = request.headers().get_all(name).iter();
    let value = values.next()?.to_str().ok()?;
    if values.next().is_some() {
        None
    } else {
        Some(value)
    }
}

fn content_type(request: &Request<Incoming>, expected: &str) -> Result<()> {
    let value = header(request, CONTENT_TYPE.as_str()).unwrap_or("");
    let mut pieces = value.split(';');
    if !pieces
        .next()
        .unwrap_or("")
        .trim()
        .eq_ignore_ascii_case(expected)
        || pieces.any(|part| !part.trim().eq_ignore_ascii_case("charset=utf-8"))
    {
        return Err(ErrorCode::X1.into());
    }
    Ok(())
}

fn length_limit(request: &Request<Incoming>, limit: u64) -> Result<()> {
    if request
        .headers()
        .get(hyper::header::CONTENT_LENGTH)
        .and_then(|value| value.to_str().ok())
        .and_then(|value| value.parse::<u64>().ok())
        .is_some_and(|size| size > limit)
    {
        return Err(ErrorCode::F4.into());
    }
    Ok(())
}

async fn next_data(body: &mut Incoming) -> Result<Option<Bytes>> {
    loop {
        let frame = tokio::time::timeout(Duration::from_secs(30), body.frame())
            .await
            .map_err(|_| ErrorCode::X1)?;
        match frame {
            Some(Ok(frame)) => {
                if let Ok(data) = frame.into_data() {
                    return Ok(Some(data));
                }
            }
            Some(Err(_)) => return Err(ErrorCode::X1.into()),
            None => return Ok(None),
        }
    }
}

async fn next_authorized_data(
    state: &Shared,
    generation: (u64, u64),
    body: &mut Incoming,
) -> Result<Option<Bytes>> {
    let interrupted = state.borrow().interrupted.clone();
    loop {
        authorized(state, generation)?;
        tokio::select! {
            result = next_data(body) => return result,
            _ = interrupted.notified() => {},
        }
    }
}

async fn read_json<T: DeserializeOwned>(request: Request<Incoming>) -> Result<T> {
    content_type(&request, JSON_CONTENT_TYPE)?;
    length_limit(&request, MAX_JSON_BYTES as u64)?;
    let mut body = request.into_body();
    let mut bytes = Vec::new();
    while let Some(data) = next_data(&mut body).await? {
        if bytes.len() + data.len() > MAX_JSON_BYTES {
            return Err(ErrorCode::F4.into());
        }
        bytes.extend_from_slice(&data);
    }
    serde_json::from_slice(&bytes).map_err(|_| ErrorCode::X1.into())
}

async fn no_body(request: Request<Incoming>) -> Result<()> {
    length_limit(&request, 0)?;
    let mut body = request.into_body();
    while let Some(data) = next_data(&mut body).await? {
        if !data.is_empty() {
            return Err(ErrorCode::X1.into());
        }
    }
    Ok(())
}

async fn reject_json_request(request: Request<Incoming>, code: ErrorCode) -> Result<Reply> {
    // Discard bounded input so unread TLS bytes do not hide the authorization error.
    let discard = async {
        length_limit(&request, MAX_JSON_BYTES as u64)?;
        let mut body = request.into_body();
        let mut bytes = 0usize;
        while let Some(data) = next_data(&mut body).await? {
            bytes += data.len();
            if bytes > MAX_JSON_BYTES {
                return Err(ErrorCode::F4.into());
            }
        }
        Ok::<_, StorageError>(())
    };
    let _ = tokio::time::timeout(Duration::from_secs(30), discard).await;
    Err(code.into())
}

fn authorized(state: &Shared, generation: (u64, u64)) -> Result<()> {
    let state = state.borrow();
    if state.generation != generation.0 || state.pairing.device().is_none() {
        return Err(ErrorCode::S2.into());
    }
    if !state.config.receiving || state.receiving_generation != generation.1 {
        return Err(ErrorCode::C1.into());
    }
    Ok(())
}

fn validate_uuid(value: &str) -> Result<()> {
    if uuid_v4(value) {
        Ok(())
    } else {
        Err(ErrorCode::X1.into())
    }
}

async fn dispatch(
    state: Shared,
    request: Request<Incoming>,
    #[cfg(feature = "test-faults")] disconnect: std::sync::Arc<tokio::sync::Notify>,
) -> Result<Reply> {
    if header(&request, PROTOCOL_HEADER) != Some("1") {
        return Err(ErrorCode::S3.into());
    }
    if request.version() != hyper::Version::HTTP_11 {
        return Err(ErrorCode::X1.into());
    }
    let method = request.method().as_str().to_owned();
    let path = request.uri().path().to_owned();
    let query = request.uri().query().map(str::to_owned);
    let public = matches!(
        (method.as_str(), path.as_str()),
        ("GET", "/v1/hello") | ("POST", "/v1/pairing")
    );
    let (generation, rejection) = {
        let state = state.borrow();
        let rejection = if !public {
            let token = header(&request, "Authorization")
                .and_then(|value| value.strip_prefix("Bearer "))
                .unwrap_or("");
            let device = header(&request, DEVICE_HEADER).unwrap_or("");
            if !state.pairing.authorize(device, token) {
                Some(ErrorCode::S2)
            } else if !state.config.receiving {
                Some(ErrorCode::C1)
            } else {
                None
            }
        } else {
            None
        };
        ((state.generation, state.receiving_generation), rejection)
    };
    if let Some(code) = rejection {
        if code == ErrorCode::S2 && content_type(&request, JSON_CONTENT_TYPE).is_ok() {
            return reject_json_request(request, code).await;
        }
        return Err(code.into());
    }
    #[cfg(feature = "test-faults")]
    if let Some(code) = state.borrow().config.test_faults.fail {
        let inject = match code {
            ErrorCode::S3 => true,
            ErrorCode::S4 => false,
            _ => !public,
        };
        if inject {
            return Err(code.into());
        }
    }
    if query.is_some() && !(method == "PUT" && path.ends_with("/content")) {
        return Err(ErrorCode::X1.into());
    }
    match (method.as_str(), path.as_str()) {
        ("GET", "/v1/hello") => {
            no_body(request).await?;
            let state = state.borrow();
            Ok(json(
                200,
                &HelloResponse {
                    protocol_version: PROTOCOL_VERSION,
                    ciemnia_id: state.identity.ciemnia_id.clone(),
                    name: state.config.name.clone(),
                    app_version: state.config.app_version.clone(),
                    pairing_open: state.pairing.is_open(Instant::now()),
                },
            ))
        }
        ("POST", "/v1/pairing") => {
            let request: PairingRequest = read_json(request).await?;
            // An unread JSON body can abort TLS before the injected error reaches Windows.
            #[cfg(feature = "test-faults")]
            if state.borrow().config.test_faults.fail == Some(ErrorCode::S4) {
                return Err(ErrorCode::S4.into());
            }
            let response = {
                let mut state = state.borrow_mut();
                if !state.config.receiving {
                    return Err(ErrorCode::C1.into());
                }
                let was_open = state.pairing.deadline().is_some();
                let result = state.pairing.complete(request, Instant::now());
                if was_open && state.pairing.deadline().is_none() {
                    state.events.emit(ServerEvent::PairingClosed);
                }
                state.changed.notify_one();
                let token = result?;
                state.generation += 1;
                state.interrupted.notify_waiters();
                state.events.emit(ServerEvent::Paired {
                    device_name: state
                        .pairing
                        .device()
                        .expect("paired device")
                        .device_name
                        .clone(),
                });
                PairingResponse {
                    device_token: token,
                    ciemnia_id: state.identity.ciemnia_id.clone(),
                    name: state.config.name.clone(),
                    app_version: state.config.app_version.clone(),
                }
            };
            close_write_sessions(&state).await;
            Ok(json(200, &response))
        }
        ("DELETE", "/v1/pairing") => {
            no_body(request).await?;
            authorized(&state, generation)?;
            {
                let mut state = state.borrow_mut();
                state.pairing.forget()?;
                state.generation += 1;
                state.interrupted.notify_waiters();
                state.events.emit(ServerEvent::DeviceForgotten);
                state.changed.notify_one();
            }
            close_write_sessions(&state).await;
            Ok(empty(204))
        }
        ("GET", "/v1/status") => {
            no_body(request).await?;
            authorized(&state, generation)?;
            let status = run_storage(&state, |storage| storage.status()).await?;
            let state = state.borrow();
            Ok(json(
                200,
                &StatusResponse {
                    receiving: state.config.receiving,
                    save_root_display: status.save_root_display,
                    free_bytes: status.free_bytes,
                    subfolder_layout: status.subfolder_layout,
                    max_file_bytes: state.config.max_file_bytes,
                    max_parallel_uploads: MAX_PARALLEL_UPLOADS,
                    chunk_max_bytes: CHUNK_MAX_BYTES,
                    app_version: state.config.app_version.clone(),
                },
            ))
        }
        ("GET", "/v1/ping") => {
            no_body(request).await?;
            authorized(&state, generation)?;
            Ok(json(
                200,
                &PingResponse {
                    server_time: timestamp(),
                },
            ))
        }
        ("POST", "/v1/diagnostics/throughput") => {
            content_type(&request, FILE_CONTENT_TYPE)?;
            length_limit(&request, MAX_THROUGHPUT_BYTES)?;
            let start = Instant::now();
            let mut bytes = 0;
            let mut body = request.into_body();
            while let Some(data) = next_authorized_data(&state, generation, &mut body).await? {
                authorized(&state, generation)?;
                bytes += data.len() as u64;
                if bytes > MAX_THROUGHPUT_BYTES {
                    return Err(ErrorCode::F4.into());
                }
            }
            authorized(&state, generation)?;
            Ok(json(
                200,
                &ThroughputResponse {
                    bytes,
                    millis: start.elapsed().as_millis() as u64,
                },
            ))
        }
        ("POST", "/v1/batches") => {
            let request: OpenBatchRequest = read_json(request).await?;
            validate_uuid(&request.batch_id)?;
            authorized(&state, generation)?;
            {
                let mut state = state.borrow_mut();
                if let Some(name) = request.device_name.as_deref()
                    && state.pairing.rename(name)
                {
                    let device_name = name.trim().to_string();
                    state
                        .events
                        .emit(ServerEvent::DeviceRenamed { device_name });
                }
            }
            run_storage(&state, move |storage| storage.open_batch(request)).await?;
            Ok(empty(201))
        }
        ("POST", "/v1/files") => {
            let request: DeclareFileRequest = read_json(request).await?;
            validate_uuid(&request.file_id)?;
            validate_uuid(&request.batch_id)?;
            validate_uuid(&request.album.album_id)?;
            if !hash(&request.sha256) || !date(&request.taken_local_date) {
                return Err(ErrorCode::X1.into());
            }
            authorized(&state, generation)?;
            state.borrow().events.emit(ServerEvent::FileDeclared {
                batch_id: request.batch_id.clone(),
                file_id: request.file_id.clone(),
                name: request.file_name.clone(),
                size: request.size,
            });
            if request.size > state.borrow().config.max_file_bytes {
                let (batch_id, file_id) = (request.batch_id, request.file_id);
                run_storage(&state, move |storage| {
                    storage.record_rejection(&batch_id, &file_id, ErrorCode::F4)
                })
                .await?;
                return Err(ErrorCode::F4.into());
            }
            authorized(&state, generation)?;
            if state.borrow().uploads.contains(&request.file_id) {
                return Err(ErrorCode::X1.into());
            }
            let guard = crate::file_guard::FileGuard::new(&request.file_name, &request.mime_type);
            if crate::file_guard::FileGuard::has_multiple_extensions(&request.file_name) {
                state
                    .borrow()
                    .events
                    .emit(ServerEvent::FileNameWithMultipleExtensions {
                        file_id: request.file_id.clone(),
                        rejected: guard.is_err(),
                    });
            }
            if let Err(code) = guard {
                let (batch_id, file_id) = (request.batch_id, request.file_id);
                run_storage(&state, move |storage| {
                    storage.record_rejection(&batch_id, &file_id, code)
                })
                .await?;
                return Err(code.into());
            }
            let response =
                run_storage(&state, move |storage| storage.declare_file(request)).await?;
            if let DeclareFileResponse::AlreadyReceived { receipt }
            | DeclareFileResponse::CopiedOnPc { receipt } = &response
            {
                state
                    .borrow()
                    .events
                    .emit(ServerEvent::FileReceived(receipt.clone()));
            }
            Ok(json(200, &response))
        }
        ("POST", "/v1/receipts/query") => {
            let request: QueryReceiptsRequest = read_json(request).await?;
            if request.sha256.len() > MAX_QUERY_HASHES
                || request.sha256.iter().any(|value| !hash(value))
            {
                return Err(ErrorCode::X1.into());
            }
            authorized(&state, generation)?;
            let response =
                run_storage(&state, move |storage| storage.query_receipts(request)).await?;
            Ok(json(200, &response))
        }
        _ => {
            dispatch_item(
                state,
                request,
                generation,
                &method,
                &path,
                query.as_deref(),
                #[cfg(feature = "test-faults")]
                disconnect,
            )
            .await
        }
    }
}

async fn dispatch_item(
    state: Shared,
    request: Request<Incoming>,
    generation: (u64, u64),
    method: &str,
    path: &str,
    query: Option<&str>,
    #[cfg(feature = "test-faults")] disconnect: std::sync::Arc<tokio::sync::Notify>,
) -> Result<Reply> {
    let segments = path.split('/').collect::<Vec<_>>();
    match (method, segments.as_slice()) {
        ("POST", ["", "v1", "batches", batch_id, "finish"]) => {
            validate_uuid(batch_id)?;
            no_body(request).await?;
            authorized(&state, generation)?;
            let batch_id = (*batch_id).to_owned();
            let response =
                run_storage(&state, move |storage| storage.finish_batch(&batch_id)).await?;
            Ok(json(200, &response))
        }
        ("PUT", ["", "v1", "files", file_id, "content"]) => {
            validate_uuid(file_id)?;
            let offset = query
                .and_then(|query| query.strip_prefix("offset="))
                .filter(|value| {
                    !value.is_empty() && value.bytes().all(|byte| byte.is_ascii_digit())
                })
                .and_then(|value| value.parse::<u64>().ok())
                .ok_or(ErrorCode::X1)?;
            upload(
                state,
                request,
                generation,
                file_id,
                offset,
                #[cfg(feature = "test-faults")]
                disconnect,
            )
            .await
        }
        ("POST", ["", "v1", "files", file_id, "commit"])
        | ("DELETE", ["", "v1", "files", file_id]) => {
            validate_uuid(file_id)?;
            no_body(request).await?;
            authorized(&state, generation)?;
            if state.borrow().uploads.contains(*file_id) {
                return Err(ErrorCode::X1.into());
            }
            let id = (*file_id).to_owned();
            if method == "DELETE" {
                run_storage(&state, move |storage| storage.cancel_file(&id)).await?;
                state.borrow_mut().write_connections.remove(*file_id);
                Ok(empty(204))
            } else {
                let response = run_storage(&state, move |storage| storage.commit_file(&id)).await?;
                state.borrow_mut().write_connections.remove(*file_id);
                state
                    .borrow()
                    .events
                    .emit(ServerEvent::FileReceived(response.receipt.clone()));
                Ok(json(200, &response))
            }
        }
        ("POST", ["", "v1", "albums", album_id, "rename"]) => {
            validate_uuid(album_id)?;
            let request: RenameAlbumRequest = read_json(request).await?;
            // Wait for active chunk PUTs to finish so rename_folder does not drop open writers.
            let wait_deadline = Instant::now() + Duration::from_secs(20);
            loop {
                authorized(&state, generation)?;
                let (empty, uploads_changed, interrupted) = {
                    let state = state.borrow();
                    (
                        state.uploads.is_empty(),
                        state.uploads_changed.clone(),
                        state.interrupted.clone(),
                    )
                };
                if empty {
                    break;
                }
                let remaining = wait_deadline.saturating_duration_since(Instant::now());
                if remaining.is_zero() {
                    return Err(ErrorCode::X1.into());
                }
                tokio::select! {
                    _ = uploads_changed.notified() => {},
                    _ = interrupted.notified() => {},
                    _ = tokio::time::sleep(remaining) => {},
                }
            }
            let id = (*album_id).to_owned();
            let response =
                run_storage(&state, move |storage| storage.rename_album(&id, request)).await?;
            state.borrow_mut().write_connections.clear();
            Ok(json(200, &response))
        }
        _ => Err(ErrorCode::X1.into()),
    }
}

struct UploadGuard {
    state: Shared,
    file_id: String,
    opened: Arc<AtomicBool>,
    cancelled: Arc<AtomicBool>,
    finished: bool,
}

impl Drop for UploadGuard {
    fn drop(&mut self) {
        self.cancelled.store(true, Ordering::SeqCst);
        let mut state = self.state.borrow_mut();
        if !self.finished && self.opened.swap(false, Ordering::SeqCst) {
            let id = self.file_id.clone();
            state.write_connections.remove(&id);
            state.storage.enqueue(move |storage| {
                let _ = storage.close_session(&id);
            });
        }
        state.uploads.remove(&self.file_id);
        state.uploads_changed.notify_waiters();
        if state.uploads.is_empty() {
            state.events.emit(ServerEvent::TransferIdle);
        }
    }
}

async fn upload(
    state: Shared,
    request: Request<Incoming>,
    generation: (u64, u64),
    file_id: &str,
    offset: u64,
    #[cfg(feature = "test-faults")] disconnect: std::sync::Arc<tokio::sync::Notify>,
) -> Result<Reply> {
    content_type(&request, FILE_CONTENT_TYPE)?;
    length_limit(&request, CHUNK_MAX_BYTES)?;
    #[cfg(feature = "resource-profile")]
    let mut profile = crate::resource_profile::Put::default();
    let connection = request
        .extensions()
        .get::<super::runtime::ConnectionId>()
        .copied();
    {
        let mut state = state.borrow_mut();
        if state.uploads.len() >= MAX_PARALLEL_UPLOADS as usize || state.uploads.contains(file_id) {
            return Err(ErrorCode::X1.into());
        }
        state.uploads.insert(file_id.into());
    }
    let opened = Arc::new(AtomicBool::new(false));
    let cancelled = Arc::new(AtomicBool::new(false));
    let mut guard = UploadGuard {
        state: state.clone(),
        file_id: file_id.into(),
        opened: opened.clone(),
        cancelled: cancelled.clone(),
        finished: false,
    };
    let begin_id = file_id.to_owned();
    let opened_flag = opened.clone();
    let cancelled_flag = cancelled.clone();
    #[cfg(feature = "resource-profile")]
    let begin_started = Instant::now();
    let begin_result = run_storage(&state, move |storage| {
        if cancelled_flag.load(Ordering::SeqCst) {
            return Err(ErrorCode::X1.into());
        }
        let result = storage.begin_chunk(&begin_id, offset);
        if result.is_ok() {
            opened_flag.store(true, Ordering::SeqCst);
            if cancelled_flag.load(Ordering::SeqCst) && opened_flag.swap(false, Ordering::SeqCst) {
                let _ = storage.close_session(&begin_id);
                return Err(ErrorCode::X1.into());
            }
        }
        result
    })
    .await;
    #[cfg(feature = "resource-profile")]
    crate::resource_profile::record(
        crate::resource_profile::Metric::BeginPut,
        begin_started.elapsed(),
    );
    let rejection = match begin_result {
        Ok(()) => {
            if let Some(connection) = connection {
                state
                    .borrow_mut()
                    .write_connections
                    .insert(file_id.into(), connection.0);
            }
            None
        }
        Err(error) => Some(error),
    };
    if rejection.is_none() {
        authorized(&state, generation)?;
    }
    let mut bytes = 0;
    let mut offset = offset;
    let mut body = request.into_body();
    if let Some(error) = rejection {
        // Unread content can abort TLS before a rejection reaches the client.
        while let Some(data) = next_authorized_data(&state, generation, &mut body).await? {
            bytes += data.len() as u64;
            if bytes > CHUNK_MAX_BYTES {
                return Err(ErrorCode::F4.into());
            }
        }
        authorized(&state, generation)?;
        return Err(error);
    }
    #[cfg(feature = "test-faults")]
    if state.borrow().config.test_faults.drop_after == Some(0) {
        state.borrow_mut().config.test_faults.drop_after = None;
        disconnect.notify_one();
        return std::future::pending().await;
    }
    loop {
        #[cfg(feature = "resource-profile")]
        let started = std::time::Instant::now();
        let data = next_authorized_data(&state, generation, &mut body).await;
        #[cfg(feature = "resource-profile")]
        crate::resource_profile::record(
            crate::resource_profile::Metric::BodyAwait,
            started.elapsed(),
        );
        let Some(data) = data? else {
            break;
        };
        #[cfg(feature = "resource-profile")]
        profile.bytes(data.len());
        authorized(&state, generation)?;
        bytes += data.len() as u64;
        if bytes > CHUNK_MAX_BYTES {
            return Err(ErrorCode::F4.into());
        }
        #[cfg(feature = "test-faults")]
        let (data, drop_connection) = {
            let mut state = state.borrow_mut();
            match state.config.test_faults.drop_after {
                Some(left) if left <= data.len() as u64 => {
                    state.config.test_faults.drop_after = None;
                    (data.slice(..left as usize), true)
                }
                Some(left) => {
                    state.config.test_faults.drop_after = Some(left - data.len() as u64);
                    (data, false)
                }
                None => (data, false),
            }
        };
        let write_id = file_id.to_owned();
        #[cfg(feature = "resource-profile")]
        let write_started = Instant::now();
        offset = run_storage(&state, move |storage| storage.write_chunk(&write_id, &data)).await?;
        #[cfg(feature = "resource-profile")]
        crate::resource_profile::record(
            crate::resource_profile::Metric::StorageWrite,
            write_started.elapsed(),
        );
        #[cfg(feature = "test-faults")]
        if drop_connection {
            disconnect.notify_one();
            return std::future::pending().await;
        }
    }
    authorized(&state, generation)?;
    let end_id = file_id.to_owned();
    #[cfg(feature = "resource-profile")]
    let end_started = Instant::now();
    run_storage(&state, move |storage| storage.end_chunk(&end_id)).await?;
    #[cfg(feature = "resource-profile")]
    crate::resource_profile::record(
        crate::resource_profile::Metric::EndPut,
        end_started.elapsed(),
    );
    guard.finished = true;
    Ok(json(200, &OffsetResponse { offset }))
}
