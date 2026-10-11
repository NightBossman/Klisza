mod install;
mod instance;
mod version;
pub use install::{Bootstrap, bootstrap};
pub use instance::{Endpoint, NamedMutex, notify_existing, request_update, signal_busy};
pub use version::Version;

pub const INSTANCE_NAME: &str = "Local\\Ciemnia.SingleInstance";
pub const STARTUP_NAME: &str = "Local\\Ciemnia.Startup";
pub const WINDOW_NAME: &str = "Ciemnia.Lifecycle";
