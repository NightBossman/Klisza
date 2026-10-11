mod status;
pub use status::*;

#[cfg(windows)]
pub mod menu;

#[cfg(windows)]
mod native;
#[cfg(windows)]
pub use native::{TrayIcon, TrayInteraction, TraySender, remove_for_shutdown};
