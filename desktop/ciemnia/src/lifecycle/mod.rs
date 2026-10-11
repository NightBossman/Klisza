mod cli;
mod install;
mod instance;
mod uninstall;
mod version;
pub use cli::print_version;
pub use install::{Bootstrap, bootstrap};
pub use instance::{
    Endpoint, NamedMutex, notify_existing, request_stop, request_update, signal_busy,
};
pub use uninstall::{show_uninstall_error, uninstall};
pub use version::Version;

pub const INSTANCE_NAME: &str = "Local\\Ciemnia.SingleInstance";
pub const STARTUP_NAME: &str = "Local\\Ciemnia.Startup";
pub const WINDOW_NAME: &str = "Ciemnia.Lifecycle";
