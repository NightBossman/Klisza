use crate::MEMORY_LIMIT;
use ciemnia_core::file_guard::{FileGuard, SignatureGuard, sanitize_album_name};
use ciemnia_core::{protocol::*, server::*};
use ring::digest::{Context, SHA256};
use std::collections::HashMap;
use time::{OffsetDateTime, format_description};

const SPACE_RESERVE: u64 = 1024 * 1024 * 1024;
const MAX_FILES: usize = 4096;
const MAX_BATCHES: usize = 256;

struct File {
    request: DeclareFileRequest,
    guard: FileGuard,
    signature: SignatureGuard,
    bytes: Vec<u8>,
    hash: Context,
    receipt: Option<Receipt>,
    failure: Option<ErrorCode>,
}

pub struct MemoryStorage {
    batches: HashMap<String, OpenBatchRequest>,
    files: HashMap<String, File>,
    albums: HashMap<String, String>,
    free_bytes: u64,
    wrong_hash: bool,
    save_root: String,
}

impl MemoryStorage {
    pub fn new(free_bytes: u64, wrong_hash: bool) -> Self {
        Self {
            batches: HashMap::new(),
            files: HashMap::new(),
            albums: HashMap::new(),
            free_bytes,
            wrong_hash,
            save_root: "Simulated memory storage".into(),
        }
    }
    /// Only the text Klisza shows as the save folder changes; bytes stay in memory.
    pub fn with_save_root(mut self, save_root: &str) -> Self {
        save_root.clone_into(&mut self.save_root);
        self
    }
    fn reserved(&self) -> u64 {
        self.files
            .values()
            .map(|f| {
                if f.receipt
                    .as_ref()
                    .is_some_and(|r| r.via == ReceiptVia::Dedup)
                {
                    0
                } else {
                    f.request.size
                }
            })
            .sum()
    }
    fn used(&self) -> u64 {
        self.files.values().map(|f| f.bytes.len() as u64).sum()
    }
    fn receipt(&self, request: &DeclareFileRequest, via: ReceiptVia) -> Receipt {
        let folder = &self.albums[&request.album.album_id];
        let safe_name = FileGuard::new(&request.file_name, &request.mime_type)
            .unwrap()
            .file_name;
        let mut name = safe_name.clone();
        let mut number = 1;
        while self.files.values().any(|f| {
            f.receipt
                .as_ref()
                .is_some_and(|r| r.relative_path == format!("{folder}/{name}"))
        }) {
            number += 1;
            let path = std::path::Path::new(&safe_name);
            let stem = path.file_stem().unwrap().to_string_lossy();
            let extension = path
                .extension()
                .map(|s| format!(".{}", s.to_string_lossy()))
                .unwrap_or_default();
            name = format!("{stem} ({number}){extension}");
        }
        let now = OffsetDateTime::now_utc();
        let now = now
            .replace_nanosecond(now.nanosecond() / 1_000_000 * 1_000_000)
            .unwrap();
        Receipt {
            file_id: request.file_id.clone(),
            sha256: request.sha256.clone(),
            relative_path: format!("{folder}/{name}"),
            received_at: now
                .format(
                    &format_description::parse_borrowed::<2>(
                        "[year]-[month]-[day]T[hour]:[minute]:[second].[subsecond digits:3]Z",
                    )
                    .unwrap(),
                )
                .unwrap(),
            via,
        }
    }
}

impl Storage for MemoryStorage {
    fn status(&mut self) -> StorageResult<StorageStatus> {
        Ok(StorageStatus {
            save_root_display: self.save_root.clone(),
            free_bytes: self.free_bytes.saturating_sub(self.used()),
            subfolder_layout: SubfolderLayout::ByAlbum,
        })
    }
    fn open_batch(&mut self, request: OpenBatchRequest) -> StorageResult<()> {
        if let Some(previous) = self.batches.get(&request.batch_id) {
            return if previous == &request {
                Ok(())
            } else {
                Err(ErrorCode::X1.into())
            };
        }
        if self.batches.len() == MAX_BATCHES {
            return Err(ErrorCode::X1.into());
        }
        self.batches.insert(request.batch_id.clone(), request);
        Ok(())
    }
    fn finish_batch(&mut self, batch_id: &str) -> StorageResult<FinishBatchResponse> {
        if !self.batches.contains_key(batch_id) {
            return Err(ErrorCode::X1.into());
        }
        let mut result = FinishBatchResponse {
            received: 0,
            deduplicated: 0,
            failed: vec![],
        };
        for file in self
            .files
            .values()
            .filter(|f| f.request.batch_id == batch_id)
        {
            match &file.receipt {
                Some(receipt) => {
                    if receipt.via == ReceiptVia::Dedup {
                        result.deduplicated += 1;
                    } else {
                        result.received += 1;
                    }
                }
                None => result.failed.push(FailedFile {
                    file_name: file.request.file_name.clone(),
                    code: file.failure.unwrap_or(ErrorCode::X1),
                }),
            }
        }
        result.failed.sort_by(|a, b| a.file_name.cmp(&b.file_name));
        Ok(result)
    }
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        let guard = FileGuard::new(&request.file_name, &request.mime_type)?;
        let album_name = sanitize_album_name(&request.album.name);
        if !self.batches.contains_key(&request.batch_id) {
            return Err(ErrorCode::X1.into());
        }
        if let Some(file) = self.files.get(&request.file_id) {
            if file.request != request {
                return Err(ErrorCode::X1.into());
            }
            return Ok(match &file.receipt {
                Some(receipt) => DeclareFileResponse::AlreadyReceived {
                    receipt: receipt.clone(),
                },
                None => DeclareFileResponse::Upload {
                    offset: file.bytes.len() as u64,
                },
            });
        }
        if self.files.len() == MAX_FILES {
            return Err(ErrorCode::X1.into());
        }
        if self.files.values().any(|file| {
            file.request.sha256 == request.sha256
                && file.receipt.is_some()
                && (file.guard.file_type != guard.file_type || file.request.size != request.size)
        }) {
            return Err(ErrorCode::F3.into());
        }
        let dedup = self
            .files
            .values()
            .find(|f| {
                f.request.sha256 == request.sha256
                    && f.receipt.is_some()
                    && f.request.album.album_id == request.album.album_id
            })
            .map(|f| f.receipt.clone().unwrap());
        let source_id = self
            .files
            .iter()
            .find(|(_, f)| {
                f.request.sha256 == request.sha256
                    && f.receipt.is_some()
                    && f.bytes.len() as u64 == request.size
            })
            .map(|(id, _)| id.clone());
        if dedup.is_some()
            && !self
                .files
                .values()
                .any(|f| f.request.sha256 == request.sha256 && f.request.size == request.size)
        {
            return Err(ErrorCode::F2.into());
        }
        let needed = if dedup.is_some() { 0 } else { request.size };
        if needed > MEMORY_LIMIT.saturating_sub(self.reserved()) {
            return Err(ErrorCode::F4.into());
        }
        if dedup.is_none()
            && self.free_bytes.saturating_sub(self.reserved())
                < needed.saturating_add(SPACE_RESERVE)
        {
            return Err(ErrorCode::C2.into());
        }
        if !self.albums.contains_key(&request.album.album_id) {
            if self.albums.values().any(|name| name == &album_name) {
                return Err(ErrorCode::C5.into());
            }
            self.albums
                .insert(request.album.album_id.clone(), album_name);
        }
        let copy = if dedup.is_none() {
            source_id.map(|id| self.files[&id].bytes.clone())
        } else {
            None
        };
        let receipt = if let Some(mut receipt) = dedup {
            receipt.file_id = request.file_id.clone();
            receipt.via = ReceiptVia::Dedup;
            Some(receipt)
        } else {
            copy.as_ref()
                .map(|_| self.receipt(&request, ReceiptVia::Copy))
        };
        let response = match &receipt {
            Some(receipt) if receipt.via == ReceiptVia::Dedup => {
                DeclareFileResponse::AlreadyReceived {
                    receipt: receipt.clone(),
                }
            }
            Some(receipt) => DeclareFileResponse::CopiedOnPc {
                receipt: receipt.clone(),
            },
            None => DeclareFileResponse::Upload { offset: 0 },
        };
        let bytes = copy.unwrap_or_default();
        let mut hash = Context::new(&SHA256);
        hash.update(&bytes);
        self.files.insert(
            request.file_id.clone(),
            File {
                request,
                signature: guard.signature_guard(),
                guard,
                bytes,
                hash,
                receipt,
                failure: None,
            },
        );
        Ok(response)
    }
    fn begin_chunk(&mut self, file_id: &str, offset: u64) -> StorageResult<()> {
        let file = self.files.get(file_id).ok_or(ErrorCode::X1)?;
        if file.failure == Some(ErrorCode::F3) {
            return Err(ErrorCode::F3.into());
        }
        if file.receipt.is_some() {
            return Err(ErrorCode::X1.into());
        }
        let actual = file.bytes.len() as u64;
        if actual != offset {
            return Err(StorageError::Offset(actual));
        }
        Ok(())
    }
    fn write_chunk(&mut self, file_id: &str, bytes: &[u8]) -> StorageResult<u64> {
        let file = self.files.get_mut(file_id).ok_or(ErrorCode::X1)?;
        if file.failure == Some(ErrorCode::F3) {
            return Err(ErrorCode::F3.into());
        }
        if file.receipt.is_some() {
            return Err(ErrorCode::X1.into());
        }
        if bytes.len() as u64 > file.request.size.saturating_sub(file.bytes.len() as u64) {
            return Err(ErrorCode::F4.into());
        }
        file.bytes
            .try_reserve_exact(bytes.len())
            .map_err(|_| ErrorCode::C6)?;
        if let Err(code) = file.signature.push(bytes) {
            file.failure = Some(code);
            file.bytes.clear();
            return Err(code.into());
        }
        file.hash.update(bytes);
        file.bytes.extend_from_slice(bytes);
        Ok(file.bytes.len() as u64)
    }
    fn commit_file(&mut self, file_id: &str) -> StorageResult<CommitFileResponse> {
        let file = self.files.get(file_id).ok_or(ErrorCode::X1)?;
        if file.failure == Some(ErrorCode::F3) {
            return Err(ErrorCode::F3.into());
        }
        if let Some(receipt) = &file.receipt {
            return Ok(CommitFileResponse {
                receipt: receipt.clone(),
            });
        }
        let hash: String = file
            .hash
            .clone()
            .finish()
            .as_ref()
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect();
        if self.wrong_hash
            || file.bytes.len() as u64 != file.request.size
            || hash != file.request.sha256
        {
            self.files.get_mut(file_id).unwrap().failure = Some(ErrorCode::F2);
            return Err(ErrorCode::F2.into());
        }
        if let Err(code) = file.signature.finish() {
            let file = self.files.get_mut(file_id).unwrap();
            file.failure = Some(code);
            file.bytes.clear();
            return Err(code.into());
        }
        let receipt = self.receipt(&file.request, ReceiptVia::Upload);
        self.files.get_mut(file_id).unwrap().receipt = Some(receipt.clone());
        Ok(CommitFileResponse { receipt })
    }
    fn cancel_file(&mut self, file_id: &str) -> StorageResult<()> {
        if self.files.get(file_id).is_some_and(|f| f.receipt.is_none()) {
            self.files.remove(file_id);
        }
        Ok(())
    }
    fn query_receipts(
        &mut self,
        request: QueryReceiptsRequest,
    ) -> StorageResult<QueryReceiptsResponse> {
        Ok(QueryReceiptsResponse {
            items: request
                .sha256
                .into_iter()
                .map(|sha256| {
                    let mut paths: Vec<_> = self
                        .files
                        .values()
                        .filter_map(|f| f.receipt.as_ref())
                        .filter(|r| r.sha256 == sha256)
                        .map(|r| r.relative_path.clone())
                        .collect();
                    paths.sort();
                    paths.dedup();
                    ReceiptPresence {
                        sha256,
                        known: !paths.is_empty(),
                        present: !paths.is_empty(),
                        relative_paths: paths,
                    }
                })
                .collect(),
        })
    }
    fn rename_album(
        &mut self,
        album_id: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        if !self.albums.contains_key(album_id) {
            return Ok(RenameAlbumResponse::NotMapped);
        }
        let new_name = sanitize_album_name(&request.new_name);
        if self
            .albums
            .iter()
            .any(|(id, name)| id != album_id && name == &new_name)
        {
            return Err(ErrorCode::C5.into());
        }
        for file in self
            .files
            .values_mut()
            .filter(|f| f.request.album.album_id == album_id)
        {
            if let Some(receipt) = &mut file.receipt {
                let (_, name) = receipt.relative_path.split_once('/').unwrap();
                receipt.relative_path = format!("{new_name}/{name}");
            }
        }
        self.albums.insert(album_id.into(), new_name.clone());
        Ok(RenameAlbumResponse::Renamed {
            relative_folder: new_name,
        })
    }
}
