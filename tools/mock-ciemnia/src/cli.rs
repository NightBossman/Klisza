use ciemnia_core::{protocol::ERROR_CATALOG, server::TestFaults};
use std::{net::Ipv4Addr, path::PathBuf, time::Duration};

pub const HELP: &str = "mock-ciemnia [--state-dir <path>] [--bind <IPv4>] [--advertise <IPv4>] [--port <n>]\n  [--name <text>] [--save-root <text>] [--fail <E-code>] [--drop-after <bytes>] [--wrong-hash] [--free-bytes <n>] [--slow <ms>]\nCommands on stdin: pair, on, off, forget, status, quit. Pairing URI is saved locally.";

pub struct Options {
    pub directory: PathBuf,
    pub bind: Ipv4Addr,
    pub advertise: Ipv4Addr,
    pub port: u16,
    pub name: String,
    pub save_root: String,
    pub faults: TestFaults,
    pub wrong_hash: bool,
    pub free_bytes: u64,
}

impl Default for Options {
    fn default() -> Self {
        Self {
            directory: "local/mock-ciemnia".into(),
            bind: Ipv4Addr::LOCALHOST,
            advertise: Ipv4Addr::LOCALHOST,
            port: 50850,
            name: "Mock Ciemnia".into(),
            save_root: "Simulated memory storage".into(),
            faults: TestFaults::default(),
            wrong_hash: false,
            free_bytes: 100_000_000_000,
        }
    }
}

pub fn parse(args: impl IntoIterator<Item = String>) -> Result<Option<Options>, &'static str> {
    let mut args = args.into_iter();
    let mut options = Options::default();
    let mut seen = std::collections::HashSet::new();
    while let Some(arg) = args.next() {
        if arg == "--help" {
            return Ok(None);
        }
        if !seen.insert(arg.clone()) {
            return Err("duplicate option");
        }
        if arg == "--wrong-hash" {
            options.wrong_hash = true;
            continue;
        }
        let value = args.next().ok_or("missing option value")?;
        match arg.as_str() {
            "--state-dir" if !value.is_empty() => options.directory = value.into(),
            "--bind" => options.bind = value.parse().map_err(|_| "invalid bind address")?,
            "--advertise" => {
                options.advertise = value.parse().map_err(|_| "invalid advertised address")?
            }
            "--port" => options.port = value.parse().map_err(|_| "invalid port")?,
            "--name" if valid_text(&value, 64) => options.name = value,
            "--name" => return Err("name must be visible text up to 64 characters"),
            "--save-root" if valid_text(&value, 260) => options.save_root = value,
            "--save-root" => return Err("save root must be visible text up to 260 characters"),
            "--drop-after" => options.faults.drop_after = Some(number(&value)?),
            "--free-bytes" => options.free_bytes = number(&value)?,
            "--slow" => {
                let millis = number(&value)?;
                if millis > 120_000 {
                    return Err("slow exceeds 120000 ms");
                }
                options.faults.slow = Duration::from_millis(millis);
            }
            "--fail" => {
                options.faults.fail = Some(
                    ERROR_CATALOG
                        .iter()
                        .find(|entry| entry.code.as_str() == value && entry.http_status.is_some())
                        .ok_or("fail requires a server error code with HTTP mapping")?
                        .code,
                )
            }
            _ => return Err("unknown option"),
        }
    }
    let allowed = |ip: Ipv4Addr| ip.is_loopback() || ip.is_private() || ip.is_link_local();
    if !(options.bind.is_unspecified() || allowed(options.bind)) || !allowed(options.advertise) {
        return Err("use a private IPv4 address or loopback");
    }
    if !options.bind.is_unspecified() && options.bind != options.advertise {
        return Err("bind and advertise must match unless binding all interfaces");
    }
    Ok(Some(options))
}

/// Klisza rejects blank names and control characters in the pairing reply.
fn valid_text(value: &str, limit: usize) -> bool {
    !value.trim().is_empty()
        && value.chars().count() <= limit
        && !value.chars().any(char::is_control)
}

fn number(value: &str) -> Result<u64, &'static str> {
    if value.is_empty() || !value.bytes().all(|b| b.is_ascii_digit()) {
        return Err("invalid nonnegative integer");
    }
    value.parse().map_err(|_| "integer overflow")
}
