mod errors;
mod messages;

pub use errors::*;
pub use messages::*;

pub const PROTOCOL_VERSION: u32 = 1;
pub const PROTOCOL_HEADER: &str = "Ciemnia-Protocol";
pub const DEVICE_HEADER: &str = "Klisza-Device";
pub const JSON_CONTENT_TYPE: &str = "application/json";
pub const FILE_CONTENT_TYPE: &str = "application/octet-stream";
pub const MAX_JSON_BYTES: usize = 1024 * 1024;
pub const MAX_THROUGHPUT_BYTES: u64 = 16 * 1024 * 1024;
pub const MAX_QUERY_HASHES: usize = 500;
