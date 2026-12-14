#[cfg(windows)]
pub mod app_data;
#[cfg(windows)]
pub mod discovery;
#[cfg(windows)]
pub mod disk;
#[cfg(windows)]
pub mod dpapi;
#[cfg(windows)]
pub mod lifecycle;
#[cfg(windows)]
pub mod managed_storage;
#[cfg(windows)]
pub mod network_events;
pub mod notifications;
#[cfg(windows)]
pub mod pairing;
#[cfg(windows)]
pub mod platform;
#[cfg(windows)]
pub mod runtime;
pub mod tray;

mod strings {
    include!(concat!(env!("OUT_DIR"), "/strings.rs"));
}

#[cfg(all(windows, test))]
#[allow(dead_code)]
#[path = "../../../tools/mock-phone/src/lib.rs"]
mod phone;
#[cfg(all(windows, test))]
pub use phone::{Result, app, cli, client, invalid, state, transfer};
#[cfg(any(windows, test))]
mod about_document;
#[cfg(all(windows, test))]
mod render_capture;
#[cfg(all(windows, test))]
#[path = "../../../tools/demo-media/fixtures/protocol_payload.rs"]
pub(crate) mod test_media;
