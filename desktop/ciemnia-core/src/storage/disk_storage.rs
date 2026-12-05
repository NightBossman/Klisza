use super::{
    AlbumFolders, DiskOps,
    journal::{Entry, Journal},
    platform::*,
};
use crate::{
    file_guard::{FileGuard, SignatureGuard},
    protocol::*,
    server::{validation, *},
};
use ring::digest::{Context, SHA256};
use serde::{Deserialize, Serialize};
use std::{
    collections::{HashMap, HashSet},
    fs::{self, File, OpenOptions},
    io::{Read, Write},
    path::{Path, PathBuf},
    sync::Arc,
    time::{Duration, SystemTime},
};

const SPACE_RESERVE: u64 = 1 << 30;
const RETENTION: Duration = Duration::from_secs(7 * 24 * 60 * 60);

#[path = "chunk_output.rs"]
mod chunk_output;
#[path = "rename.rs"]
mod rename;
use chunk_output::ChunkOutput;

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DuplicateStrategy {
    #[default]
    Copy,
    HardLink,
}

#[derive(Clone, Serialize, Deserialize)]
struct Metadata {
    request: DeclareFileRequest,
    folder: String,
    publishing: Option<Receipt>,
    failure: Option<ErrorCode>,
    #[serde(default)]
    last_error: Option<ErrorCode>,
    #[serde(default = "upload_via")]
    via: ReceiptVia,
}

struct ActiveFile {
    root: PathBuf,
    metadata: Metadata,
    hash: Context,
    signature: SignatureGuard,
    offset: u64,
    needs_reload: bool,
}

#[derive(Clone, Serialize, Deserialize)]
struct Rejection {
    batch_id: String,
    code: ErrorCode,
}

impl ActiveFile {
    fn part(&self) -> PathBuf {
        self.root
            .join(".ciemnia/tmp")
            .join(format!("{}.part", self.metadata.request.file_id))
    }
    fn sidecar(&self) -> PathBuf {
        self.part().with_extension("json")
    }
    fn save(&self, disk: &dyn DiskOps) -> StorageResult<()> {
        atomic_json(disk, &self.sidecar(), &self.metadata)
    }
    fn reload_prefix(&mut self) -> StorageResult<()> {
        self.needs_reload = true;
        self.hash = Context::new(&SHA256);
        self.signature = FileGuard::new(
            &self.metadata.request.file_name,
            &self.metadata.request.mime_type,
        )?
        .signature_guard();
        self.offset = 0;
        let mut input = File::open(self.part()).map_err(io_error)?;
        let mut buffer = [0; 64 * 1024];
        loop {
            let count = input.read(&mut buffer).map_err(io_error)?;
            if count == 0 {
                break;
            }
            self.signature.push(&buffer[..count])?;
            self.hash.update(&buffer[..count]);
            self.offset += count as u64;
        }
        self.needs_reload = false;
        Ok(())
    }
}

pub struct DiskStorage {
    disk: Box<dyn DiskOps>,
    events: Arc<dyn EventSink>,
    root: PathBuf,
    data_root: PathBuf,
    roots: Vec<PathBuf>,
    layout: SubfolderLayout,
    strategy: DuplicateStrategy,
    max_file_bytes: u64,
    albums: AlbumFolders,
    journal: Journal,
    batches: HashMap<String, OpenBatchRequest>,
    batch_received: HashMap<String, u64>,
    rejections: HashMap<String, Rejection>,
    files: HashMap<String, ActiveFile>,
    chunk_outputs: HashMap<String, ChunkOutput>,
    active_chunks: HashSet<String>,
}

impl DiskStorage {
    pub fn batch_progress(&self, batch_id: &str) -> Option<(u64, u64)> {
        self.batches.get(batch_id).map(|batch| {
            (
                self.batch_received.get(batch_id).copied().unwrap_or(0),
                batch.item_count,
            )
        })
    }
    pub fn set_max_file_bytes(&mut self, limit: u64) {
        self.max_file_bytes = limit;
    }
    fn try_existing(&mut self, file: &mut ActiveFile) -> StorageResult<Option<Receipt>> {
        let request = &file.metadata.request;
        let expected_type = FileGuard::new(&request.file_name, &request.mime_type)?.file_type;
        let mut invalid_type = false;
        let mut same_folder = None;
        let mut source = None;
        self.journal.for_hash(&request.sha256, |entry| {
            if entry.size != request.size
                || FileGuard::new(&entry.request.file_name, &entry.request.mime_type)
                    .map_or(true, |guard| guard.file_type != expected_type)
            {
                invalid_type = true;
                return Ok(());
            }
            if !safe_relative(&entry.receipt.relative_path, false) {
                return Ok(());
            }
            let source_path = entry.save_root.join(&entry.receipt.relative_path);
            if check_parents(&entry.save_root, &entry.receipt.relative_path).is_err()
                || verify(&source_path, request).is_err()
            {
                return Ok(());
            }
            let parent = entry
                .receipt
                .relative_path
                .rsplit_once('/')
                .map_or("", |(parent, _)| parent);
            if entry.save_root == file.root && parent == file.metadata.folder {
                same_folder = Some(entry.clone());
            }
            source = Some(entry);
            Ok(())
        })?;
        if invalid_type {
            return Err(ErrorCode::F3.into());
        }
        if let Some(entry) = same_folder {
            file.metadata.publishing = Some(Receipt {
                file_id: request.file_id.clone(),
                sha256: request.sha256.clone(),
                relative_path: entry.receipt.relative_path,
                received_at: timestamp()?,
                via: ReceiptVia::Dedup,
            });
            file.save(self.disk.as_ref())?;
            return self.finalize(file).map(Some);
        }
        let Some(entry) = source else {
            return Ok(None);
        };
        self.space(&file.root, request.size, None)?;
        file.metadata.via = ReceiptVia::Copy;
        file.save(self.disk.as_ref())?;
        let source = entry.save_root.join(entry.receipt.relative_path);
        let result = match self.strategy {
            DuplicateStrategy::Copy => self.disk.copy_file(&source, &file.part()),
            DuplicateStrategy::HardLink => self.disk.hard_link(&source, &file.part()),
        };
        if let Err(error) = result {
            remove_if_exists(&file.part())?;
            remove_if_exists(&file.sidecar())?;
            file.metadata.via = ReceiptVia::Upload;
            if error.kind() == std::io::ErrorKind::NotFound {
                return Ok(None);
            }
            return Err(io_error(error));
        }
        if let Err(error) = verify(&file.part(), request) {
            remove_if_exists(&file.part())?;
            remove_if_exists(&file.sidecar())?;
            file.metadata.via = ReceiptVia::Upload;
            return match error {
                StorageError::Protocol(ErrorCode::F2 | ErrorCode::F3) => Ok(None),
                other => Err(other),
            };
        }
        file.signature = FileGuard::new(&request.file_name, &request.mime_type)?.signature_guard();
        let mut input = File::open(file.part()).map_err(io_error)?;
        let mut buffer = [0; 64 * 1024];
        loop {
            let count = input.read(&mut buffer).map_err(io_error)?;
            if count == 0 {
                break;
            }
            file.hash.update(&buffer[..count]);
            file.signature.push(&buffer[..count])?;
            file.offset += count as u64;
        }
        drop(input);
        self.finalize(file).map(Some)
    }

    pub fn open(
        root: &Path,
        data_root: &Path,
        disk: Box<dyn DiskOps>,
        events: Arc<dyn EventSink>,
        layout: SubfolderLayout,
        strategy: DuplicateStrategy,
        max_file_bytes: u64,
    ) -> StorageResult<Self> {
        fs::create_dir_all(data_root).map_err(io_error)?;
        let root = fs::canonicalize(root).map_err(io_error)?;
        let roots_path = data_root.join("storage-roots.json");
        let roots = read_json_or(&roots_path, Vec::<PathBuf>::new())?;
        let batches = read_json_or(&data_root.join("batches.json"), HashMap::new())?;
        let mut storage = Self {
            disk,
            events,
            root: root.clone(),
            data_root: data_root.to_path_buf(),
            roots,
            layout,
            strategy,
            max_file_bytes,
            journal: Journal::open(data_root)?,
            albums: AlbumFolders::open(data_root)?,
            batches,
            batch_received: HashMap::new(),
            rejections: read_json_or(&data_root.join("batch-rejections.json"), HashMap::new())?,
            files: HashMap::new(),
            chunk_outputs: HashMap::new(),
            active_chunks: HashSet::new(),
        };
        if storage.rejections.len() > 4096 {
            return Err(ErrorCode::C6.into());
        }
        storage
            .rejections
            .retain(|_, rejection| storage.batches.contains_key(&rejection.batch_id));
        storage.set_destination(&root, layout, strategy)?;
        storage.finish_rename()?;
        storage.recover()?;
        storage.batch_received.clear();
        storage.journal.find(|entry| {
            if storage.batches.contains_key(&entry.request.batch_id) {
                *storage
                    .batch_received
                    .entry(entry.request.batch_id.clone())
                    .or_default() += 1;
            }
            false
        })?;
        Ok(storage)
    }

    pub fn set_destination(
        &mut self,
        root: &Path,
        layout: SubfolderLayout,
        strategy: DuplicateStrategy,
    ) -> StorageResult<()> {
        self.close_sessions()?;
        self.finish_rename()?;
        let root = fs::canonicalize(root).map_err(io_error)?;
        ensure_folder(&root, ".ciemnia/tmp")?;
        self.disk
            .hide_directory(&root.join(".ciemnia"))
            .map_err(io_error)?;
        self.disk
            .hide_directory(&root.join(".ciemnia/tmp"))
            .map_err(io_error)?;
        self.disk.free_bytes(&root).map_err(io_error)?;
        let mut roots = self.roots.clone();
        if !roots.contains(&root) {
            roots.push(root.clone());
        }
        atomic_json(
            self.disk.as_ref(),
            &self.data_root.join("storage-roots.json"),
            &roots,
        )?;
        self.roots = roots;
        self.root = root;
        self.layout = layout;
        self.strategy = strategy;
        Ok(())
    }

    fn recover(&mut self) -> StorageResult<()> {
        for root in &self.roots {
            let temporary = root.join(".ciemnia/tmp");
            reject_link(&root.join(".ciemnia"))?;
            reject_link(&temporary)?;
            let entries = match fs::read_dir(&temporary) {
                Ok(entries) => entries,
                Err(error) if error.kind() == std::io::ErrorKind::NotFound => continue,
                Err(error) => return Err(io_error(error)),
            };
            for entry in entries {
                let path = entry.map_err(io_error)?.path();
                if path.extension().is_none_or(|extension| extension != "json") {
                    continue;
                }
                reject_link(&path)?;
                let metadata: Metadata = read_json_or(&path, None)?.ok_or(ErrorCode::C6)?;
                validate(&metadata.request, u64::MAX)?;
                if path.file_stem().and_then(|s| s.to_str()) != Some(&metadata.request.file_id)
                    || !safe_relative(&metadata.folder, true)
                {
                    return Err(ErrorCode::C6.into());
                }
                if metadata.publishing.as_ref().is_some_and(|r| {
                    !safe_relative(&r.relative_path, false)
                        || r.file_id != metadata.request.file_id
                        || r.sha256 != metadata.request.sha256
                }) {
                    return Err(ErrorCode::C6.into());
                }
                let part = path.with_extension("part");
                reject_link(&part)?;
                if self
                    .journal
                    .find(|entry| entry.receipt.file_id == metadata.request.file_id)?
                    .is_some()
                {
                    remove_if_exists(&part)?;
                    fs::remove_file(&path).map_err(io_error)?;
                    continue;
                }
                if metadata.publishing.is_none() && stale(&part).unwrap_or(stale(&path)?) {
                    remove_if_exists(&part)?;
                    fs::remove_file(&path).map_err(io_error)?;
                    continue;
                }
                let mut active = ActiveFile {
                    root: root.clone(),
                    signature: FileGuard::new(
                        &metadata.request.file_name,
                        &metadata.request.mime_type,
                    )?
                    .signature_guard(),
                    metadata,
                    hash: Context::new(&SHA256),
                    offset: 0,
                    needs_reload: false,
                };
                if part.exists() {
                    let mut input = File::open(&part).map_err(io_error)?;
                    let mut buffer = [0; 64 * 1024];
                    loop {
                        let count = input.read(&mut buffer).map_err(io_error)?;
                        if count == 0 {
                            break;
                        }
                        active.hash.update(&buffer[..count]);
                        if let Err(code) = active.signature.push(&buffer[..count]) {
                            active.metadata.failure = Some(code);
                        }
                        active.offset += count as u64;
                    }
                    if active.offset > active.metadata.request.size {
                        active.metadata.failure = Some(ErrorCode::F4);
                    }
                    if active.metadata.failure.is_some() {
                        drop(input);
                        remove_if_exists(&part)?;
                        active.save(self.disk.as_ref())?;
                    }
                } else if active.metadata.publishing.is_none() && active.metadata.failure.is_none()
                {
                    File::create_new(&part).map_err(io_error)?;
                }
                if self
                    .files
                    .insert(active.metadata.request.file_id.clone(), active)
                    .is_some()
                {
                    return Err(ErrorCode::C6.into());
                }
            }
            for entry in fs::read_dir(&temporary).map_err(io_error)? {
                let path = entry.map_err(io_error)?.path();
                if path.extension().is_some_and(|e| e == "part")
                    && !path.with_extension("json").exists()
                    && stale(&path)?
                {
                    reject_link(&path)?;
                    fs::remove_file(path).map_err(io_error)?;
                }
            }
        }
        Ok(())
    }

    fn space(&self, root: &Path, needed: u64, exclude: Option<&str>) -> StorageResult<()> {
        let reserved = self
            .files
            .values()
            .filter(|f| {
                f.root == root
                    && f.metadata.failure.is_none()
                    && Some(f.metadata.request.file_id.as_str()) != exclude
            })
            .fold(0u64, |total, f| {
                total.saturating_add(f.metadata.request.size.saturating_sub(f.offset))
            });
        if self
            .disk
            .free_bytes(root)
            .map_err(io_error)?
            .saturating_sub(reserved)
            < needed.saturating_add(SPACE_RESERVE)
        {
            return Err(ErrorCode::C2.into());
        }
        Ok(())
    }

    fn finalize(&mut self, file: &mut ActiveFile) -> StorageResult<Receipt> {
        if file.needs_reload {
            file.reload_prefix()?;
        }
        let request = &file.metadata.request;
        if let Some(code) = file.metadata.failure {
            return Err(code.into());
        }
        ensure_folder(&file.root, &file.metadata.folder)?;
        if file.metadata.publishing.is_none() {
            if file.offset != request.size
                || fs::metadata(file.part()).map_err(io_error)?.len() != request.size
            {
                if file.metadata.via == ReceiptVia::Copy {
                    reset_upload(file, self.disk.as_ref())?;
                }
                return Err(ErrorCode::F2.into());
            }
            if hash_hex(file.hash.clone()) != request.sha256 {
                reset_upload(file, self.disk.as_ref())?;
                return Err(ErrorCode::F2.into());
            }
            if let Err(code) = file.signature.finish() {
                file.metadata.failure = Some(code);
                file.save(self.disk.as_ref())?;
                remove_if_exists(&file.part())?;
                return Err(code.into());
            }
            OpenOptions::new()
                .write(true)
                .open(file.part())
                .map_err(io_error)?
                .sync_all()
                .map_err(io_error)?;
        }
        loop {
            let receipt = match &file.metadata.publishing {
                Some(receipt) => receipt.clone(),
                None => self.destination(file)?,
            };
            file.metadata.publishing = Some(receipt.clone());
            file.save(self.disk.as_ref())?;
            let target = file.root.join(&receipt.relative_path);
            reject_link(&target)?;
            if receipt.via == ReceiptVia::Dedup {
                verify(&target, &file.metadata.request)?;
            } else if file.part().exists() {
                match self.disk.move_file(&file.part(), &target, false) {
                    Ok(()) => (),
                    Err(error) if error.kind() == std::io::ErrorKind::AlreadyExists => {
                        file.metadata.publishing = None;
                        file.save(self.disk.as_ref())?;
                        continue;
                    }
                    Err(error) => return Err(io_error(error)),
                }
            } else {
                verify(&target, &file.metadata.request)?;
            }
            self.disk
                .set_times(&target, file.metadata.request.mtime_ms)
                .map_err(io_error)?;
            let appended = self.journal.append(&Entry {
                receipt: receipt.clone(),
                size: file.metadata.request.size,
                album_id: file.metadata.request.album.album_id.clone(),
                save_root: file.root.clone(),
                request: file.metadata.request.clone(),
            })?;
            if appended && self.batches.contains_key(&file.metadata.request.batch_id) {
                *self
                    .batch_received
                    .entry(file.metadata.request.batch_id.clone())
                    .or_default() += 1;
            }
            remove_if_exists(&file.part())?;
            remove_if_exists(&file.sidecar())?;
            return Ok(receipt);
        }
    }

    fn destination(&self, file: &ActiveFile) -> StorageResult<Receipt> {
        let request = &file.metadata.request;
        let safe = FileGuard::new(&request.file_name, &request.mime_type)?.file_name;
        for number in 1..=100_000 {
            let name = if number == 1 {
                safe.clone()
            } else {
                suffixed_name(&safe, number, true)
            };
            let relative = if file.metadata.folder.is_empty() {
                name
            } else {
                format!("{}/{name}", file.metadata.folder)
            };
            let target = file.root.join(&relative);
            reject_link(&target)?;
            let via = match fs::metadata(&target) {
                Ok(metadata) if metadata.is_file() && metadata.len() == request.size => {
                    match verify(&target, request) {
                        Ok(()) => ReceiptVia::Dedup,
                        Err(StorageError::Protocol(ErrorCode::F2 | ErrorCode::F3)) => continue,
                        Err(error) => return Err(error),
                    }
                }
                Ok(_) => continue,
                Err(error) if error.kind() == std::io::ErrorKind::NotFound => file.metadata.via,
                Err(error) => return Err(io_error(error)),
            };
            return Ok(Receipt {
                file_id: request.file_id.clone(),
                sha256: request.sha256.clone(),
                relative_path: relative,
                received_at: timestamp()?,
                via,
            });
        }
        Err(ErrorCode::C6.into())
    }
}

impl Storage for DiskStorage {
    fn record_rejection(
        &mut self,
        batch_id: &str,
        file_id: &str,
        code: ErrorCode,
    ) -> StorageResult<()> {
        if !self.batches.contains_key(batch_id) {
            return Ok(());
        }
        if !validation::uuid_v4(file_id) {
            return Err(ErrorCode::X1.into());
        }
        if let Some(previous) = self.rejections.get(file_id) {
            if previous.batch_id != batch_id {
                return Err(ErrorCode::X1.into());
            }
            if previous.code == code {
                return Ok(());
            }
        } else if self.rejections.len() >= 4096 {
            return Err(ErrorCode::X1.into());
        }
        let mut rejections = self.rejections.clone();
        rejections.insert(
            file_id.into(),
            Rejection {
                batch_id: batch_id.into(),
                code,
            },
        );
        atomic_json(
            self.disk.as_ref(),
            &self.data_root.join("batch-rejections.json"),
            &rejections,
        )?;
        self.rejections = rejections;
        Ok(())
    }
    fn status(&self) -> StorageResult<StorageStatus> {
        Ok(StorageStatus {
            save_root_display: display_path(&self.root),
            free_bytes: self.disk.free_bytes(&self.root).map_err(io_error)?,
            subfolder_layout: self.layout,
        })
    }
    fn open_batch(&mut self, request: OpenBatchRequest) -> StorageResult<()> {
        self.finish_rename()?;
        if !validation::uuid_v4(&request.batch_id) {
            return Err(ErrorCode::X1.into());
        }
        if let Some(previous) = self.batches.get(&request.batch_id) {
            return if previous.same_batch(&request) {
                Ok(())
            } else {
                Err(ErrorCode::X1.into())
            };
        }
        if self.batches.len() >= 256 {
            return Err(ErrorCode::X1.into());
        }
        let mut batches = self.batches.clone();
        let (item_count, video_count) = (request.item_count, request.video_count);
        batches.insert(request.batch_id.clone(), request);
        atomic_json(
            self.disk.as_ref(),
            &self.data_root.join("batches.json"),
            &batches,
        )?;
        self.batches = batches;
        self.events.emit(ServerEvent::BatchStarted {
            item_count,
            video_count,
        });
        Ok(())
    }
    fn finish_batch(&mut self, batch_id: &str) -> StorageResult<FinishBatchResponse> {
        self.finish_rename()?;
        if !self.batches.contains_key(batch_id) {
            return Err(ErrorCode::X1.into());
        }
        let mut response = FinishBatchResponse {
            received: 0,
            deduplicated: 0,
            failed: vec![],
        };
        let mut received_bytes = 0u64;
        let mut received_videos = 0u64;
        let mut common_folder = None;
        let mut mixed_folders = false;
        let mut rejected: HashMap<_, _> = self
            .rejections
            .iter()
            .filter(|(_, rejection)| rejection.batch_id == batch_id)
            .map(|(id, rejection)| (id.clone(), rejection.code))
            .collect();
        self.journal.find(|entry| {
            if entry.request.batch_id == batch_id {
                rejected.remove(&entry.receipt.file_id);
                if entry.receipt.via == ReceiptVia::Dedup {
                    response.deduplicated += 1;
                } else {
                    response.received += 1;
                    received_bytes = received_bytes.saturating_add(entry.size);
                    if entry.request.mime_type.starts_with("video/") {
                        received_videos += 1;
                    }
                }
                let path = entry.save_root.join(&entry.receipt.relative_path);
                let folder = path.parent().unwrap_or(&entry.save_root).to_path_buf();
                if let Some(previous) = &common_folder {
                    mixed_folders |= previous != &folder;
                } else {
                    common_folder = Some(folder);
                }
            }
            false
        })?;
        for file in self
            .files
            .values()
            .filter(|f| f.metadata.request.batch_id == batch_id)
        {
            rejected.remove(&file.metadata.request.file_id);
            response.failed.push(FailedFile {
                file_name: file.metadata.request.file_name.clone(),
                code: file
                    .metadata
                    .failure
                    .or(file.metadata.last_error)
                    .unwrap_or(ErrorCode::X1),
            });
        }
        response
            .failed
            .sort_by(|a, b| a.file_name.cmp(&b.file_name));
        let mut batches = self.batches.clone();
        batches.remove(batch_id);
        atomic_json(
            self.disk.as_ref(),
            &self.data_root.join("batches.json"),
            &batches,
        )?;
        self.batches = batches;
        self.batch_received.remove(batch_id);
        self.rejections
            .retain(|_, rejection| rejection.batch_id != batch_id);
        let mut rejection_counts = vec![];
        for code in rejected.values() {
            if let Some((_, count)) = rejection_counts.iter_mut().find(|(value, _)| value == code) {
                *count += 1;
            } else {
                rejection_counts.push((*code, 1));
            }
        }
        rejection_counts.sort_by_key(|(code, _)| format!("{code:?}"));
        self.events.emit(ServerEvent::BatchFinished {
            result: response.clone(),
            rejected: rejection_counts,
            received_bytes,
            received_videos,
            folder: if mixed_folders {
                self.root.clone()
            } else {
                common_folder.unwrap_or_else(|| self.root.clone())
            },
        });
        Ok(response)
    }
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        self.finish_rename()?;
        validate(&request, self.max_file_bytes)?;
        if !self.batches.contains_key(&request.batch_id) {
            return Err(ErrorCode::X1.into());
        }
        if let Some(entry) = self
            .journal
            .find(|e| e.receipt.file_id == request.file_id)?
        {
            if entry.request != request {
                return Err(ErrorCode::X1.into());
            }
            check_parents(&entry.save_root, &entry.receipt.relative_path)?;
            verify(
                &entry.save_root.join(&entry.receipt.relative_path),
                &request,
            )?;
            return Ok(DeclareFileResponse::AlreadyReceived {
                receipt: self.commit_file(&request.file_id)?.receipt,
            });
        }
        if let Some(file) = self.files.get_mut(&request.file_id)
            && file.needs_reload
        {
            file.reload_prefix()?;
        }
        if let Some(file) = self.files.get(&request.file_id) {
            if file.metadata.request != request {
                return Err(ErrorCode::X1.into());
            }
            if let Some(code) = file.metadata.failure {
                return Err(code.into());
            }
            if file.metadata.publishing.is_some() || file.metadata.via == ReceiptVia::Copy {
                return Ok(DeclareFileResponse::AlreadyReceived {
                    receipt: self.commit_file(&request.file_id)?.receipt,
                });
            }
            self.space(
                &file.root,
                request.size.saturating_sub(file.offset),
                Some(&request.file_id),
            )?;
            return Ok(DeclareFileResponse::Upload {
                offset: file.offset,
            });
        }
        if self.files.len() >= 4096 {
            return Err(ErrorCode::X1.into());
        }
        let folder = self.albums.folder(
            self.disk.as_ref(),
            self.events.as_ref(),
            &self.root,
            self.layout,
            &request,
        )?;
        let mut file = ActiveFile {
            root: self.root.clone(),
            signature: FileGuard::new(&request.file_name, &request.mime_type)?.signature_guard(),
            metadata: Metadata {
                request,
                folder,
                publishing: None,
                failure: None,
                last_error: None,
                via: ReceiptVia::Upload,
            },
            hash: Context::new(&SHA256),
            offset: 0,
            needs_reload: false,
        };
        match self.try_existing(&mut file) {
            Ok(Some(receipt)) => {
                return Ok(if receipt.via == ReceiptVia::Dedup {
                    DeclareFileResponse::AlreadyReceived { receipt }
                } else {
                    DeclareFileResponse::CopiedOnPc { receipt }
                });
            }
            Ok(None) => (),
            Err(error) => {
                if file.sidecar().exists() {
                    self.files
                        .insert(file.metadata.request.file_id.clone(), file);
                }
                return Err(error);
            }
        }
        self.space(&file.root, file.metadata.request.size, None)?;
        check_parents(
            &file.root,
            &format!(".ciemnia/tmp/{}.part", file.metadata.request.file_id),
        )?;
        remove_if_exists(&file.part())?;
        File::create_new(file.part())
            .map_err(io_error)?
            .sync_all()
            .map_err(io_error)?;
        if let Err(error) = file.save(self.disk.as_ref()) {
            remove_if_exists(&file.part())?;
            return Err(error);
        }
        self.files
            .insert(file.metadata.request.file_id.clone(), file);
        Ok(DeclareFileResponse::Upload { offset: 0 })
    }
    fn begin_chunk(&mut self, file_id: &str, offset: u64) -> StorageResult<()> {
        if self.active_chunks.contains(file_id) {
            return Err(ErrorCode::X1.into());
        }
        if !self.chunk_outputs.contains_key(file_id) {
            self.finish_rename()?;
        }
        let file = self.files.get_mut(file_id).ok_or(ErrorCode::X1)?;
        if file.needs_reload {
            file.reload_prefix()?;
        }
        if let Some(code) = file.metadata.failure {
            return Err(code.into());
        }
        if file.metadata.publishing.is_some() || file.metadata.via == ReceiptVia::Copy {
            return Err(ErrorCode::X1.into());
        }
        if offset != file.offset {
            return Err(StorageError::Offset(file.offset));
        }
        if self.chunk_outputs.contains_key(file_id) {
            self.active_chunks.insert(file_id.into());
            return Ok(());
        }
        if self.chunk_outputs.len() >= MAX_PARALLEL_UPLOADS as usize {
            let idle = self
                .chunk_outputs
                .keys()
                .filter(|id| !self.active_chunks.contains(*id))
                .min()
                .cloned()
                .ok_or(ErrorCode::X1)?;
            self.close_session(&idle)?;
        }
        let file = self.files.get(file_id).ok_or(ErrorCode::X1)?;
        check_parents(&file.root, &format!(".ciemnia/tmp/{file_id}.part"))?;
        let output = OpenOptions::new()
            .append(true)
            .open(file.part())
            .map_err(io_error)?;
        self.chunk_outputs.insert(
            file_id.into(),
            ChunkOutput::new(output, file.hash.clone()).map_err(io_error)?,
        );
        self.active_chunks.insert(file_id.into());
        Ok(())
    }
    fn end_chunk(&mut self, file_id: &str) -> StorageResult<()> {
        self.active_chunks.remove(file_id);
        if let Some(output) = self.chunk_outputs.get_mut(file_id)
            && let Err(error) = output.barrier()
        {
            let output = self
                .chunk_outputs
                .remove(file_id)
                .expect("existing session");
            let error = output.failure(error);
            self.files
                .get_mut(file_id)
                .ok_or(ErrorCode::X1)?
                .reload_prefix()?;
            return Err(io_error(error));
        }
        Ok(())
    }
    fn close_session(&mut self, file_id: &str) -> StorageResult<()> {
        self.active_chunks.remove(file_id);
        if let Some(mut output) = self.chunk_outputs.remove(file_id) {
            let file = self.files.get_mut(file_id).ok_or(ErrorCode::X1)?;
            match output.finish() {
                Ok(hash) => file.hash = hash,
                Err(error) => {
                    file.reload_prefix()?;
                    return Err(io_error(error));
                }
            }
        }
        Ok(())
    }
    fn close_sessions(&mut self) -> StorageResult<()> {
        let mut result = Ok(());
        for id in self.chunk_outputs.keys().cloned().collect::<Vec<_>>() {
            if let Err(error) = self.close_session(&id) {
                result = Err(error);
            }
        }
        result
    }
    fn write_chunk(&mut self, file_id: &str, bytes: &[u8]) -> StorageResult<u64> {
        if !self.chunk_outputs.contains_key(file_id) {
            self.finish_rename()?;
        }
        let file = self.files.get_mut(file_id).ok_or(ErrorCode::X1)?;
        if file.needs_reload {
            file.reload_prefix()?;
        }
        if let Some(code) = file.metadata.failure {
            return Err(code.into());
        }
        if file.metadata.publishing.is_some() || file.metadata.via == ReceiptVia::Copy {
            return Err(ErrorCode::X1.into());
        }
        if bytes.len() as u64 > file.metadata.request.size.saturating_sub(file.offset) {
            self.close_session(file_id)?;
            return Err(ErrorCode::F4.into());
        }
        let mut uncached = if self.chunk_outputs.contains_key(file_id) {
            None
        } else {
            check_parents(&file.root, &format!(".ciemnia/tmp/{file_id}.part"))?;
            Some(
                OpenOptions::new()
                    .append(true)
                    .open(file.part())
                    .map_err(io_error)?,
            )
        };
        if let Err(code) = crate::resource_time!(Signature, file.signature.push(bytes)) {
            file.metadata.failure = Some(code);
            file.save(self.disk.as_ref())?;
            self.chunk_outputs.remove(file_id);
            self.active_chunks.remove(file_id);
            drop(uncached);
            remove_if_exists(&file.part())?;
            return Err(code.into());
        }
        // A session keeps the validated handle across requests and TLS frames.
        let queued = self.chunk_outputs.contains_key(file_id);
        let result = if let Some(output) = self.chunk_outputs.get_mut(file_id) {
            output.write(bytes, file.offset < 64 * 1024)
        } else {
            uncached.as_mut().expect("opened output").write_all(bytes)
        };
        if let Err(error) = result {
            self.active_chunks.remove(file_id);
            let error = if let Some(output) = self.chunk_outputs.remove(file_id) {
                output.failure(error)
            } else {
                error
            };
            drop(uncached);
            file.reload_prefix()?;
            return Err(io_error(error));
        }
        if !queued {
            file.hash.update(bytes);
        }
        file.offset += bytes.len() as u64;
        Ok(file.offset)
    }
    fn commit_file(&mut self, file_id: &str) -> StorageResult<CommitFileResponse> {
        self.close_session(file_id)?;
        self.finish_rename()?;
        if let Some(entry) = self
            .journal
            .find(|entry| entry.receipt.file_id == file_id)?
        {
            check_parents(&entry.save_root, &entry.receipt.relative_path)?;
            verify(
                &entry.save_root.join(&entry.receipt.relative_path),
                &entry.request,
            )?;
            if let Some(file) = self.files.get(file_id) {
                remove_if_exists(&file.part())?;
                remove_if_exists(&file.sidecar())?;
            }
            self.files.remove(file_id);
            return Ok(CommitFileResponse {
                receipt: entry.receipt,
            });
        }
        let mut file = self.files.remove(file_id).ok_or(ErrorCode::X1)?;
        let result = self.finalize(&mut file);
        if let Err(StorageError::Protocol(code)) = &result {
            file.metadata.last_error = Some(*code);
            if let Err(error) = file.save(self.disk.as_ref()) {
                self.files.insert(file_id.into(), file);
                return Err(error);
            }
        }
        if result.is_err() {
            self.files.insert(file_id.into(), file);
        }
        result.map(|receipt| CommitFileResponse { receipt })
    }
    fn cancel_file(&mut self, file_id: &str) -> StorageResult<()> {
        let _ = self.close_session(file_id);
        self.finish_rename()?;
        if let Some(file) = self.files.get(file_id)
            && let Some(code) = file.metadata.failure.or(file.metadata.last_error)
        {
            let batch_id = file.metadata.request.batch_id.clone();
            self.record_rejection(&batch_id, file_id, code)?;
        }
        if let Some(file) = self.files.get(file_id) {
            remove_if_exists(&file.part())?;
            remove_if_exists(&file.sidecar())?;
        }
        self.files.remove(file_id);
        Ok(())
    }
    fn query_receipts(
        &mut self,
        request: QueryReceiptsRequest,
    ) -> StorageResult<QueryReceiptsResponse> {
        self.finish_rename()?;
        if request.sha256.len() > 500 || request.sha256.iter().any(|hash| !validation::hash(hash)) {
            return Err(ErrorCode::X1.into());
        }
        let mut items = Vec::with_capacity(request.sha256.len());
        for hash in request.sha256 {
            let mut item = ReceiptPresence {
                sha256: hash.clone(),
                known: false,
                relative_paths: Vec::new(),
                present: false,
            };
            self.journal.for_hash(&hash, |entry| {
                item.known = true;
                item.relative_paths
                    .push(entry.receipt.relative_path.clone());
                if request.check_presence {
                    item.present |= check_parents(&entry.save_root, &entry.receipt.relative_path)
                        .is_ok()
                        && fs::metadata(entry.save_root.join(&entry.receipt.relative_path))
                            .is_ok_and(|metadata| {
                                metadata.is_file() && metadata.len() == entry.size
                            });
                }
                Ok(())
            })?;
            item.relative_paths.sort();
            item.relative_paths.dedup();
            if !request.check_presence {
                item.present = item.known;
            }
            items.push(item);
        }
        Ok(QueryReceiptsResponse { items })
    }
    fn rename_album(
        &mut self,
        album_id: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        self.rename_folder(album_id, request)
    }
}

fn validate(request: &DeclareFileRequest, max_file_bytes: u64) -> StorageResult<()> {
    if !validation::uuid_v4(&request.file_id)
        || !validation::uuid_v4(&request.batch_id)
        || !validation::uuid_v4(&request.album.album_id)
        || !validation::hash(&request.sha256)
        || !validation::date(&request.taken_local_date)
    {
        return Err(ErrorCode::X1.into());
    }
    FileGuard::new(&request.file_name, &request.mime_type)?;
    if request.size > max_file_bytes {
        return Err(ErrorCode::F4.into());
    }
    Ok(())
}

fn upload_via() -> ReceiptVia {
    ReceiptVia::Upload
}

fn reset_upload(file: &mut ActiveFile, disk: &dyn DiskOps) -> StorageResult<()> {
    // Unlink first: a local copy may share its data with the original through a hard link.
    remove_if_exists(&file.part())?;
    File::create_new(file.part()).map_err(io_error)?;
    file.hash = Context::new(&SHA256);
    file.signature = FileGuard::new(
        &file.metadata.request.file_name,
        &file.metadata.request.mime_type,
    )?
    .signature_guard();
    file.offset = 0;
    file.metadata.via = ReceiptVia::Upload;
    file.save(disk)
}

fn check_parents(root: &Path, relative: &str) -> StorageResult<()> {
    let mut path = root.to_path_buf();
    for segment in relative.split('/') {
        if !safe_segment(segment) {
            return Err(ErrorCode::C4.into());
        }
        path.push(segment);
        reject_link(&path)?;
    }
    Ok(())
}

fn read_json_or<T: serde::de::DeserializeOwned>(path: &Path, default: T) -> StorageResult<T> {
    reject_link(path)?;
    match fs::read(path) {
        Ok(bytes) => serde_json::from_slice(&bytes).map_err(|_| ErrorCode::C6.into()),
        Err(error) if error.kind() == std::io::ErrorKind::NotFound => Ok(default),
        Err(error) => Err(io_error(error)),
    }
}

fn safe_relative(path: &str, empty: bool) -> bool {
    (empty && path.is_empty()) || (!path.is_empty() && path.split('/').all(safe_segment))
}

fn remove_if_exists(path: &Path) -> StorageResult<()> {
    match fs::remove_file(path) {
        Ok(()) => Ok(()),
        Err(error) if error.kind() == std::io::ErrorKind::NotFound => Ok(()),
        Err(error) => Err(io_error(error)),
    }
}

fn stale(path: &Path) -> StorageResult<bool> {
    let modified = fs::metadata(path)
        .map_err(io_error)?
        .modified()
        .map_err(io_error)?;
    Ok(SystemTime::now()
        .duration_since(modified)
        .unwrap_or_default()
        > RETENTION)
}

fn hash_hex(context: Context) -> String {
    context
        .finish()
        .as_ref()
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect()
}

fn verify(path: &Path, request: &DeclareFileRequest) -> StorageResult<()> {
    reject_link(path)?;
    let mut file = File::open(path).map_err(io_error)?;
    let metadata = file.metadata().map_err(io_error)?;
    if !metadata.is_file() || metadata.len() != request.size {
        return Err(ErrorCode::F2.into());
    }
    let mut signature = FileGuard::new(&request.file_name, &request.mime_type)?.signature_guard();
    let mut hash = Context::new(&SHA256);
    let mut buffer = [0; 64 * 1024];
    loop {
        let count = file.read(&mut buffer).map_err(io_error)?;
        if count == 0 {
            break;
        }
        signature.push(&buffer[..count])?;
        hash.update(&buffer[..count]);
    }
    signature.finish()?;
    if hash_hex(hash) != request.sha256 {
        return Err(ErrorCode::F2.into());
    }
    Ok(())
}

fn timestamp() -> StorageResult<String> {
    time::OffsetDateTime::now_utc()
        .format(
            &time::format_description::parse_borrowed::<2>(
                "[year]-[month]-[day]T[hour]:[minute]:[second].[subsecond digits:3]Z",
            )
            .map_err(|_| ErrorCode::C6)?,
        )
        .map_err(|_| ErrorCode::C6.into())
}
