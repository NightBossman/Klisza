mod status;
pub use status::*;

#[cfg(windows)]
mod native;
#[cfg(windows)]
pub use native::{TrayIcon, TraySender};
