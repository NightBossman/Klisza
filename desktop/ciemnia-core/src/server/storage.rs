use crate::protocol::*;
use std::time::Instant;

pub struct StorageStatus {
    pub save_root_display: String,
    pub free_bytes: u64,
    pub subfolder_layout: SubfolderLayout,
}

#[derive(Debug, PartialEq, Eq)]
pub enum StorageError {
    Protocol(ErrorCode),
    Offset(u64),
}

impl From<ErrorCode> for StorageError {
    fn from(code: ErrorCode) -> Self {
        Self::Protocol(code)
    }
}

pub type StorageResult<T> = Result<T, StorageError>;

pub trait Storage: Send {
    fn record_rejection(&mut self, _: &str, _: &str, _: ErrorCode) -> StorageResult<()> {
        Ok(())
    }
    fn configure(&mut self, _: &crate::config::Config) -> StorageResult<()> {
        Err(ErrorCode::X1.into())
    }
    fn status(&mut self) -> StorageResult<StorageStatus>;
    fn open_batch(&mut self, request: OpenBatchRequest) -> StorageResult<()>;
    fn finish_batch(&mut self, batch_id: &str) -> StorageResult<FinishBatchResponse>;
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse>;
    fn begin_chunk(&mut self, file_id: &str, offset: u64) -> StorageResult<()>;
    fn end_chunk(&mut self, _: &str) -> StorageResult<()> {
        Ok(())
    }
    fn close_session(&mut self, file_id: &str) -> StorageResult<()> {
        self.end_chunk(file_id)
    }
    fn close_sessions(&mut self) -> StorageResult<()> {
        Ok(())
    }
    fn next_batch_expiry(&self) -> Option<Instant> {
        None
    }
    fn expire_idle_batches(&mut self) -> StorageResult<()> {
        Ok(())
    }
    fn write_chunk(&mut self, file_id: &str, bytes: &[u8]) -> StorageResult<u64>;
    fn commit_file(&mut self, file_id: &str) -> StorageResult<CommitFileResponse>;
    fn cancel_file(&mut self, file_id: &str) -> StorageResult<()>;
    fn query_receipts(
        &mut self,
        request: QueryReceiptsRequest,
    ) -> StorageResult<QueryReceiptsResponse>;
    fn rename_album(
        &mut self,
        album_id: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse>;
}

pub struct UnavailableStorage;

impl Storage for UnavailableStorage {
    fn status(&mut self) -> StorageResult<StorageStatus> {
        Err(ErrorCode::C3.into())
    }
    fn open_batch(&mut self, _: OpenBatchRequest) -> StorageResult<()> {
        Err(ErrorCode::C3.into())
    }
    fn finish_batch(&mut self, _: &str) -> StorageResult<FinishBatchResponse> {
        Err(ErrorCode::C3.into())
    }
    fn declare_file(&mut self, _: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        Err(ErrorCode::C3.into())
    }
    fn begin_chunk(&mut self, _: &str, _: u64) -> StorageResult<()> {
        Err(ErrorCode::C3.into())
    }
    fn write_chunk(&mut self, _: &str, _: &[u8]) -> StorageResult<u64> {
        Err(ErrorCode::C3.into())
    }
    fn commit_file(&mut self, _: &str) -> StorageResult<CommitFileResponse> {
        Err(ErrorCode::C3.into())
    }
    fn cancel_file(&mut self, _: &str) -> StorageResult<()> {
        Err(ErrorCode::C3.into())
    }
    fn query_receipts(&mut self, _: QueryReceiptsRequest) -> StorageResult<QueryReceiptsResponse> {
        Err(ErrorCode::C3.into())
    }
    fn rename_album(
        &mut self,
        _: &str,
        _: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        Err(ErrorCode::C3.into())
    }
}
