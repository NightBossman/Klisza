mod status;
pub use status::*;

#[cfg(windows)]
pub mod menu;

#[cfg(windows)]
mod native;
#[cfg(all(windows, test))]
pub(crate) use native::notification_app_id;
#[cfg(windows)]
pub use native::{
    NotificationSenders, TrayIcon, TrayInteraction, TraySender, remove_for_shutdown,
    write_notification_icon,
};
