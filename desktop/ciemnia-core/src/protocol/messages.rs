use serde::{Deserialize, Serialize};

use super::ErrorCode;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct HelloResponse {
    pub protocol_version: u32,
    pub ciemnia_id: String,
    pub name: String,
    pub app_version: String,
    pub pairing_open: bool,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PairingRequest {
    pub pairing_token: String,
    pub device_id: String,
    pub device_name: String,
    pub klisza_version: String,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PairingResponse {
    pub device_token: String,
    pub ciemnia_id: String,
    pub name: String,
    pub app_version: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SubfolderLayout {
    None,
    YearMonth,
    YearMonthDay,
    ByAlbum,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct StatusResponse {
    pub receiving: bool,
    pub save_root_display: String,
    pub free_bytes: u64,
    pub subfolder_layout: SubfolderLayout,
    pub max_file_bytes: u64,
    pub max_parallel_uploads: u32,
    pub chunk_max_bytes: u64,
    pub app_version: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PingResponse {
    pub server_time: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ThroughputResponse {
    pub bytes: u64,
    pub millis: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OpenBatchRequest {
    pub batch_id: String,
    pub item_count: u64,
    pub total_bytes: u64,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub video_count: Option<u64>,
    #[serde(default, skip_serializing_if = "Option::is_none")]
    pub device_name: Option<String>,
}

impl OpenBatchRequest {
    /// Retries may carry a different name or count; only these fields identify the batch.
    pub fn same_batch(&self, other: &Self) -> bool {
        self.batch_id == other.batch_id
            && self.item_count == other.item_count
            && self.total_bytes == other.total_bytes
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct FinishBatchResponse {
    pub received: u64,
    pub deduplicated: u64,
    pub failed: Vec<FailedFile>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct FailedFile {
    pub file_name: String,
    pub code: ErrorCode,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Album {
    pub album_id: String,
    pub name: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DeclareFileRequest {
    pub file_id: String,
    pub batch_id: String,
    pub sha256: String,
    pub size: u64,
    pub file_name: String,
    pub mime_type: String,
    pub mtime_ms: i64,
    pub taken_local_date: String,
    pub album: Album,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "action", rename_all = "SCREAMING_SNAKE_CASE")]
pub enum DeclareFileResponse {
    Upload { offset: u64 },
    AlreadyReceived { receipt: Receipt },
    CopiedOnPc { receipt: Receipt },
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct OffsetResponse {
    pub offset: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct CommitFileResponse {
    pub receipt: Receipt,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ReceiptVia {
    Upload,
    Dedup,
    Copy,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Receipt {
    pub file_id: String,
    pub sha256: String,
    pub relative_path: String,
    pub received_at: String,
    pub via: ReceiptVia,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct QueryReceiptsRequest {
    pub sha256: Vec<String>,
    pub check_presence: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct QueryReceiptsResponse {
    pub items: Vec<ReceiptPresence>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReceiptPresence {
    pub sha256: String,
    pub known: bool,
    pub relative_paths: Vec<String>,
    pub present: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct RenameAlbumRequest {
    pub new_name: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(try_from = "RenameAlbumWire", into = "RenameAlbumWire")]
pub enum RenameAlbumResponse {
    Renamed { relative_folder: String },
    NotMapped,
}

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct RenameAlbumWire {
    renamed: bool,
    #[serde(skip_serializing_if = "Option::is_none")]
    relative_folder: Option<String>,
    #[serde(skip_serializing_if = "Option::is_none")]
    reason: Option<String>,
}

impl TryFrom<RenameAlbumWire> for RenameAlbumResponse {
    type Error = &'static str;

    fn try_from(wire: RenameAlbumWire) -> Result<Self, Self::Error> {
        match (wire.renamed, wire.relative_folder, wire.reason.as_deref()) {
            (true, Some(relative_folder), None) => Ok(Self::Renamed { relative_folder }),
            (false, None, Some("NOT_MAPPED")) => Ok(Self::NotMapped),
            _ => Err("invalid album rename response"),
        }
    }
}

impl From<RenameAlbumResponse> for RenameAlbumWire {
    fn from(response: RenameAlbumResponse) -> Self {
        match response {
            RenameAlbumResponse::Renamed { relative_folder } => Self {
                renamed: true,
                relative_folder: Some(relative_folder),
                reason: None,
            },
            RenameAlbumResponse::NotMapped => Self {
                renamed: false,
                relative_folder: None,
                reason: Some("NOT_MAPPED".into()),
            },
        }
    }
}
