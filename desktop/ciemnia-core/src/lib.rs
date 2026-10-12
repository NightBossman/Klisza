#![forbid(unsafe_code)]

pub mod config;
pub mod data;
pub mod discovery;
pub mod event_log;
pub mod file_guard;
pub mod protocol;
#[cfg(feature = "resource-profile")]
pub mod resource_profile;
pub mod secrets;
pub mod server;
pub mod storage;

#[macro_export]
macro_rules! resource_time {
    ($metric:ident, $expression:expr) => {{
        #[cfg(feature = "resource-profile")]
        {
            $crate::resource_profile::timed($crate::resource_profile::Metric::$metric, || {
                $expression
            })
        }
        #[cfg(not(feature = "resource-profile"))]
        {
            $expression
        }
    }};
}
