#[cfg(windows)]
pub mod app_data;
#[cfg(windows)]
pub mod discovery;
#[cfg(windows)]
pub mod disk;
#[cfg(windows)]
pub mod dpapi;
#[cfg(windows)]
pub mod managed_storage;
#[cfg(windows)]
pub mod network_events;
pub mod tray;

mod strings {
    include!(concat!(env!("OUT_DIR"), "/strings.rs"));
}
