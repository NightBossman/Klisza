use std::{
    net::{IpAddr, Ipv4Addr, SocketAddr},
    path::PathBuf,
    sync::{Arc, mpsc},
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ListenerFailure {
    PortUnavailable,
    DiscoveryUnavailable,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ServerEvent {
    RequestCompleted {
        operation: &'static str,
        file_id: Option<String>,
        batch_id: Option<String>,
        status: u16,
        code: Option<crate::protocol::ErrorCode>,
    },
    FileDeclared {
        batch_id: String,
        file_id: String,
        name: String,
        size: u64,
    },
    FileReceived(crate::protocol::Receipt),
    Listening(Option<SocketAddr>),
    PairingClosed,
    Paired {
        device_name: String,
    },
    DeviceRenamed {
        device_name: String,
    },
    DeviceForgotten,
    Failed,
    ListenerFailed(ListenerFailure),
    ListenerWarning {
        reason: &'static str,
        os: Option<i32>,
    },
    CommandCompleted,
    NetworkRefreshed,
    SaveRootAvailable(bool),
    StorageBlocked(crate::protocol::ErrorCode),
    TransferProgress {
        received: u64,
        total: u64,
        bytes_per_second: u64,
    },
    TransferIdle,
    BatchStarted {
        item_count: u64,
        video_count: Option<u64>,
    },
    BatchFinished {
        result: crate::protocol::FinishBatchResponse,
        rejected: Vec<(crate::protocol::ErrorCode, u64)>,
        received_bytes: u64,
        received_videos: u64,
        folder: PathBuf,
    },
    BatchExpired {
        batch_id: String,
    },
    FileNameWithMultipleExtensions {
        file_id: String,
        rejected: bool,
    },
    AlbumFolderRecreated {
        album_id: String,
    },
}

pub trait EventSink: Send + Sync {
    fn emit(&self, event: ServerEvent);
}

pub struct ChannelEvents {
    sender: mpsc::Sender<ServerEvent>,
    wake: Arc<dyn Fn() + Send + Sync>,
}

impl ChannelEvents {
    pub fn new(sender: mpsc::Sender<ServerEvent>, wake: impl Fn() + Send + Sync + 'static) -> Self {
        Self {
            sender,
            wake: Arc::new(wake),
        }
    }
}

impl EventSink for ChannelEvents {
    fn emit(&self, event: ServerEvent) {
        if self.sender.send(event).is_ok() {
            (self.wake)();
        }
    }
}

pub fn allowed_peer(address: IpAddr) -> bool {
    match address {
        IpAddr::V4(address) => {
            address.is_private() || address.is_link_local() || address.is_loopback()
        }
        IpAddr::V6(_) => false,
    }
}

pub fn pairing_uri(
    name: &str,
    addresses: &[Ipv4Addr],
    port: u16,
    token: &str,
    fingerprint: &str,
) -> String {
    let hosts = addresses
        .iter()
        .filter(|address| address.is_private() || address.is_link_local())
        .map(ToString::to_string)
        .collect::<Vec<_>>()
        .join(",");
    let escaped = name
        .bytes()
        .map(|byte| {
            if byte.is_ascii_alphanumeric() || matches!(byte, b'-' | b'.' | b'_' | b'~') {
                (byte as char).to_string()
            } else {
                format!("%{byte:02X}")
            }
        })
        .collect::<String>();
    format!("ciemnia://pair?v=1&h={hosts}&p={port}&t={token}&f={fingerprint}&n={escaped}")
}
