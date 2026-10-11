use crate::{strings, tray::TrayError};
use ciemnia_core::{config::NotificationMode, protocol::ErrorCode, server::ServerEvent};
use std::{collections::VecDeque, path::PathBuf};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum NotificationAction {
    None,
    Menu,
    Folder(PathBuf),
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum NotificationKind {
    Start,
    Completion,
    Essential,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Notification {
    pub text: String,
    pub action: NotificationAction,
    pub kind: NotificationKind,
}

#[derive(Default)]
pub(crate) struct CriticalNotifications {
    last: Option<(TrayError, Option<ErrorCode>)>,
}
impl CriticalNotifications {
    pub fn update(
        &mut self,
        error: Option<TrayError>,
        code: Option<ErrorCode>,
    ) -> Option<Notification> {
        let current = error.map(|error| (error, code));
        if current == self.last {
            return None;
        }
        self.last = current;
        current.map(|(error, code)| {
            code.map_or_else(
                || Notification::critical(error),
                Notification::storage_error,
            )
        })
    }
}

impl Notification {
    pub fn from_event(
        event: ServerEvent,
        mode: NotificationMode,
        device: Option<&str>,
    ) -> Option<Self> {
        let (text, action, kind) = match event {
            ServerEvent::BatchStarted { item_count } if mode == NotificationMode::All => (
                strings::NOTIFY_START
                    .replace("{files}", &files(item_count))
                    .replace(
                        "{device}",
                        &clean_device(device.unwrap_or(strings::NOTIFY_KLISZA)),
                    ),
                NotificationAction::None,
                NotificationKind::Start,
            ),
            ServerEvent::BatchFinished {
                result,
                mut rejected,
                received_bytes,
                folder,
            } if mode != NotificationMode::Off => {
                for failure in result.failed {
                    if let Some((_, count)) =
                        rejected.iter_mut().find(|(code, _)| *code == failure.code)
                    {
                        *count += 1;
                    } else {
                        rejected.push((failure.code, 1));
                    }
                }
                rejected.sort_by_key(|(code, _)| format!("{code:?}"));
                let mut details = vec![];
                if result.deduplicated > 0 {
                    details.push(count_text(
                        result.deduplicated,
                        strings::NOTIFY_DEDUP_ONE,
                        strings::NOTIFY_DEDUP_FEW,
                        strings::NOTIFY_DEDUP_MANY,
                    ));
                }
                for (code, count) in rejected {
                    details.push(
                        count_text(
                            count,
                            strings::NOTIFY_REJECTED_ONE,
                            strings::NOTIFY_REJECTED_FEW,
                            strings::NOTIFY_REJECTED_MANY,
                        )
                        .replace("{code}", &format!("{code:?}")),
                    );
                }
                let mut text = strings::NOTIFY_FINISH
                    .replace("{files}", &files(result.received))
                    .replace("{size}", &size_text(received_bytes));
                if !details.is_empty() {
                    text.push('\n');
                    text.push_str(&details.join(" · "));
                }
                (
                    text,
                    NotificationAction::Folder(folder),
                    NotificationKind::Completion,
                )
            }
            ServerEvent::Paired { device_name } => (
                strings::NOTIFY_PAIRED.replace("{device}", &clean_device(&device_name)),
                NotificationAction::None,
                NotificationKind::Essential,
            ),
            _ => return None,
        };
        Some(Self { text, action, kind })
    }
    pub fn essential(text: &str) -> Self {
        Self {
            text: text.into(),
            action: NotificationAction::Menu,
            kind: NotificationKind::Essential,
        }
    }
    pub fn critical(error: TrayError) -> Self {
        Self::essential(match error {
            TrayError::SaveRootUnavailable => strings::NOTIFY_ERROR_FOLDER,
            TrayError::PortUnavailable => strings::NOTIFY_ERROR_PORT,
            TrayError::DiscoveryUnavailable => strings::NOTIFY_ERROR_DISCOVERY,
        })
    }
    pub fn storage_error(code: ErrorCode) -> Self {
        Self::essential(match code {
            ErrorCode::C2 => strings::NOTIFY_ERROR_SPACE,
            ErrorCode::C4 => strings::NOTIFY_ERROR_PERMISSION,
            _ => strings::NOTIFY_ERROR_FOLDER,
        })
    }
}

fn clean_device(value: &str) -> String {
    value.chars().filter(|c| !c.is_control()).take(80).collect()
}
fn count_text(count: u64, one: &str, few: &str, many: &str) -> String {
    let pattern = if count == 1 {
        one
    } else if (2..=4).contains(&(count % 10)) && !(12..=14).contains(&(count % 100)) {
        few
    } else {
        many
    };
    pattern.replace("{count}", &count.to_string())
}
fn files(count: u64) -> String {
    count_text(
        count,
        strings::NOTIFY_FILES_ONE,
        strings::NOTIFY_FILES_FEW,
        strings::NOTIFY_FILES_MANY,
    )
}
fn size_text(bytes: u64) -> String {
    let (value, pattern) = if bytes < 1000 {
        (bytes, strings::NOTIFY_BYTES)
    } else if bytes < 1_000_000 {
        (bytes.div_ceil(1000), strings::NOTIFY_KILOBYTES)
    } else {
        (bytes.div_ceil(1_000_000), strings::NOTIFY_MEGABYTES)
    };
    pattern.replace("{size}", &value.to_string())
}

pub(crate) fn push_bounded(queue: &mut VecDeque<Notification>, notification: Notification) {
    if queue.len() == 256 {
        if let Some(index) = queue.iter().position(|n| n.kind == NotificationKind::Start) {
            queue.remove(index);
        } else if notification.kind == NotificationKind::Start {
            return;
        } else {
            queue.pop_front();
        }
    }
    queue.push_back(notification);
}

pub(crate) fn text_utf16<const N: usize>(text: &str) -> [u16; N] {
    let cleaned: String = text
        .chars()
        .filter(|c| !c.is_control() || *c == '\n')
        .collect();
    let truncated = cleaned.encode_utf16().count() >= N;
    let limit = N - 1 - usize::from(truncated);
    let mut result = [0; N];
    let mut used = 0;
    for c in cleaned.chars() {
        if used + c.len_utf16() > limit {
            break;
        }
        let mut units = [0; 2];
        let encoded = c.encode_utf16(&mut units);
        result[used..used + encoded.len()].copy_from_slice(encoded);
        used += encoded.len();
    }
    if truncated {
        result[used] = '…' as u16;
    }
    result
}

#[cfg(test)]
mod tests;
