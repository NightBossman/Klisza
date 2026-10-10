use crate::{
    platform,
    tray::{TransferProgress, TrayError},
};
use ciemnia_core::server::{EventSink, ListenerFailure, ServerEvent};
use std::sync::{
    Mutex,
    atomic::{AtomicUsize, Ordering},
};

#[derive(Default)]
pub(super) struct Updates {
    pub changed: bool,
    pub progress: Option<Option<TransferProgress>>,
    pub folder_available: Option<bool>,
    pub pairing_closed: bool,
}
#[derive(Default)]
struct Mailbox {
    updates: Updates,
    posted: bool,
}
pub(super) struct Events {
    window: AtomicUsize,
    mailbox: Mutex<Mailbox>,
}
impl Events {
    pub fn new(window: usize) -> Self {
        Self {
            window: AtomicUsize::new(window),
            mailbox: Mutex::new(Mailbox::default()),
        }
    }
    pub fn take(&self) -> Updates {
        let mut mailbox = self
            .mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        mailbox.posted = false;
        std::mem::take(&mut mailbox.updates)
    }
    pub fn close(&self) {
        self.window.store(0, Ordering::Relaxed);
    }
}
impl EventSink for Events {
    fn emit(&self, event: ServerEvent) {
        let mut mailbox = self
            .mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        match event {
            ServerEvent::TransferProgress {
                received,
                total,
                bytes_per_second,
            } => {
                mailbox.updates.progress = Some(Some(TransferProgress {
                    received,
                    total,
                    megabytes_per_second: bytes_per_second / 1_000_000,
                }))
            }
            ServerEvent::TransferIdle => mailbox.updates.progress = Some(None),
            ServerEvent::SaveRootAvailable(available) => {
                mailbox.updates.folder_available = Some(available)
            }
            ServerEvent::PairingClosed => {
                mailbox.updates.pairing_closed = true;
                mailbox.updates.changed = true;
            }
            ServerEvent::Paired { .. } => {
                mailbox.updates.pairing_closed = true;
                mailbox.updates.changed = true;
            }
            ServerEvent::Listening(_)
            | ServerEvent::DeviceForgotten
            | ServerEvent::ListenerFailed(_)
            | ServerEvent::NetworkRefreshed
            | ServerEvent::Failed => mailbox.updates.changed = true,
            ServerEvent::CommandCompleted => {}
            _ => return,
        }
        if !mailbox.posted {
            mailbox.posted = true;
            platform::wake(self.window.load(Ordering::Relaxed));
        }
    }
}
pub(super) fn listener_error(failure: Option<&ListenerFailure>) -> Option<TrayError> {
    failure.map(|error| match error {
        ListenerFailure::PortUnavailable => TrayError::PortUnavailable,
        ListenerFailure::DiscoveryUnavailable => TrayError::DiscoveryUnavailable,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn progress_bursts_coalesce_and_preserve_control_events() {
        let events = Events::new(0);
        for received in 0..1000 {
            events.emit(ServerEvent::TransferProgress {
                received,
                total: 1000,
                bytes_per_second: 46_000_000,
            });
        }
        events.emit(ServerEvent::DeviceForgotten);
        events.emit(ServerEvent::SaveRootAvailable(false));
        events.emit(ServerEvent::PairingClosed);
        let updates = events.take();
        assert!(updates.changed);
        assert!(updates.pairing_closed);
        assert_eq!(updates.folder_available, Some(false));
        assert_eq!(updates.progress.unwrap().unwrap().received, 999);
        assert!(events.take().progress.is_none());
        events.emit(ServerEvent::TransferIdle);
        assert_eq!(events.take().progress, Some(None));
        events.close();
    }
}
