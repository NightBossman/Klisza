use crate::{
    notifications::{Notification, push_bounded},
    platform,
    tray::{TransferProgress, TrayError},
};
use ciemnia_core::{
    config::NotificationMode,
    event_log::EventLog,
    protocol::ErrorCode,
    server::{EventSink, ListenerFailure, ServerEvent},
};
use std::{
    collections::VecDeque,
    sync::{
        Mutex,
        atomic::{AtomicUsize, Ordering},
    },
};

#[derive(Default)]
pub(super) struct Updates {
    pub changed: bool,
    pub progress: Option<Option<TransferProgress>>,
    pub folder_available: Option<bool>,
    pub pairing_closed: bool,
    pub notifications: VecDeque<Notification>,
    pub storage_error: Option<ErrorCode>,
}
#[derive(Default)]
struct Mailbox {
    updates: Updates,
    posted: bool,
    mode: NotificationMode,
    device: Option<String>,
}
pub(super) struct Events {
    window: AtomicUsize,
    mailbox: Mutex<Mailbox>,
    log: Option<std::sync::Arc<EventLog>>,
}
impl Events {
    pub fn new(window: usize) -> Self {
        Self {
            window: AtomicUsize::new(window),
            mailbox: Mutex::new(Mailbox::default()),
            log: None,
        }
    }
    pub fn with_log(window: usize, log: std::sync::Arc<EventLog>) -> Self {
        Self {
            log: Some(log),
            ..Self::new(window)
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
    pub fn clear_pairing_closed(&self) {
        self.mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner())
            .updates
            .pairing_closed = false;
    }
    pub fn set_context(&self, mode: NotificationMode, device: Option<String>) {
        let mut mailbox = self
            .mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        mailbox.mode = mode;
        mailbox.device = device;
    }
    pub fn set_mode(&self, mode: NotificationMode) {
        self.mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner())
            .mode = mode;
    }
    pub fn close(&self) {
        self.window.store(0, Ordering::Relaxed);
    }
}
impl EventSink for Events {
    fn emit(&self, event: ServerEvent) {
        let log_failed = self
            .log
            .as_ref()
            .is_some_and(|log| log.event(&event).is_err());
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
            ServerEvent::Paired { ref device_name } => {
                mailbox.updates.pairing_closed = true;
                mailbox.updates.changed = true;
                mailbox.device = Some(device_name.clone());
                let notice =
                    Notification::from_event(event, mailbox.mode, mailbox.device.as_deref())
                        .unwrap();
                push_bounded(&mut mailbox.updates.notifications, notice);
            }
            ServerEvent::BatchStarted { .. } | ServerEvent::BatchFinished { .. } => {
                if let Some(notice) =
                    Notification::from_event(event, mailbox.mode, mailbox.device.as_deref())
                {
                    push_bounded(&mut mailbox.updates.notifications, notice);
                }
            }
            ServerEvent::DeviceRenamed { device_name } => {
                mailbox.device = Some(device_name);
                mailbox.updates.changed = true;
            }
            ServerEvent::StorageBlocked(code) => mailbox.updates.storage_error = Some(code),
            ServerEvent::DeviceForgotten => {
                mailbox.device = None;
                mailbox.updates.changed = true;
            }
            ServerEvent::Listening(_)
            | ServerEvent::ListenerFailed(_)
            | ServerEvent::NetworkRefreshed
            | ServerEvent::Failed => mailbox.updates.changed = true,
            ServerEvent::CommandCompleted => {}
            _ if log_failed => mailbox.updates.changed = true,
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
    fn log_failure_wakes_ui_even_when_the_request_has_no_display_event() {
        let root = std::env::temp_dir().join(format!("ciemnia-log-mailbox-{}", std::process::id()));
        let log = std::sync::Arc::new(EventLog::open(&root).unwrap());
        std::fs::create_dir(root.join("logs/ciemnia.2.log")).unwrap();
        let mut failed = false;
        for _ in 0..400 {
            if log.record("INFO", &"x".repeat(4000)).is_err() {
                failed = true;
                break;
            }
        }
        assert!(failed);
        let events = Events::with_log(0, log.clone());
        events.emit(ServerEvent::RequestCompleted {
            operation: "file",
            file_id: None,
            batch_id: None,
            status: 415,
            code: Some(ErrorCode::F3),
        });
        assert!(events.take().changed);
        assert!(log.failed());
        drop(events);
        drop(log);
        std::fs::remove_dir_all(root).unwrap();
    }
    #[test]
    fn pairing_and_batch_messages_survive_progress_bursts_and_use_saved_mode() {
        let events = Events::new(0);
        events.set_context(NotificationMode::Off, None);
        events.emit(ServerEvent::Paired {
            device_name: "Demo phone".into(),
        });
        events.emit(ServerEvent::BatchStarted {
            item_count: 14,
            video_count: None,
        });
        assert_eq!(events.take().notifications.len(), 1);
        events.set_mode(NotificationMode::All);
        events.emit(ServerEvent::DeviceRenamed {
            device_name: "POCO X3 Pro".into(),
        });
        assert!(events.take().changed);
        events.emit(ServerEvent::BatchStarted {
            item_count: 14,
            video_count: Some(0),
        });
        for received in 0..1000 {
            events.emit(ServerEvent::TransferProgress {
                received,
                total: 1000,
                bytes_per_second: 1,
            });
        }
        let updates = events.take();
        assert_eq!(
            updates.notifications.front().unwrap().text,
            "Odbieram 14 obrazów z POCO X3 Pro…"
        );
        assert_eq!(updates.progress.unwrap().unwrap().received, 999);
        events.emit(ServerEvent::StorageBlocked(ErrorCode::C4));
        assert_eq!(events.take().storage_error, Some(ErrorCode::C4));
    }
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
