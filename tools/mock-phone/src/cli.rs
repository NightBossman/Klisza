use crate::{Result, invalid, state::fingerprint};
use base64::{Engine, engine::general_purpose::URL_SAFE_NO_PAD};
use std::{
    collections::BTreeMap,
    net::{Ipv4Addr, SocketAddrV4},
    path::PathBuf,
};

pub const HELP: &str =
    "mock-phone [--state <path>] [--address <IPv4:port> --fingerprint <base64url>] <command>
hello
pair <ciemnia://pair?...>
send <files...> [--album <name>] [--drop-after <bytes>]
send --resume [--drop-after <bytes>]
query <sha256...>
rename-album <albumId> <name>
throughput
State defaults to local/mock-phone/state.json. Pairing secrets are never printed.
Exit codes: 0 success, 1 operation failure, 2 invalid arguments, 3 intentional interruption.";

#[derive(Debug, PartialEq, Eq)]
pub enum Command {
    Help,
    Hello,
    Pair(String),
    Send {
        files: Vec<PathBuf>,
        album: String,
        drop_after: Option<u64>,
        resume: bool,
    },
    Query(Vec<String>),
    Rename(String, String),
    Throughput,
}

pub struct Options {
    pub state: PathBuf,
    pub address: Option<SocketAddrV4>,
    pub fingerprint: Option<String>,
    pub command: Command,
}

pub fn parse(args: Vec<String>) -> Result<Options> {
    let mut args = args.into_iter().peekable();
    let mut state = PathBuf::from("local/mock-phone/state.json");
    let mut address = None;
    let mut pin = None;
    while let Some(option) = args.peek().filter(|v| v.starts_with("--")).cloned() {
        if option == "--help" {
            args.next();
            break;
        }
        args.next();
        let value = args
            .next()
            .ok_or_else(|| invalid("missing global option value"))?;
        match option.as_str() {
            "--state" => state = value.into(),
            "--address" => address = Some(value.parse()?),
            "--fingerprint" => {
                fingerprint(&value)?;
                pin = Some(value);
            }
            _ => return Err(invalid("unknown global option")),
        }
    }
    if address.is_some() != pin.is_some() {
        return Err(invalid(
            "address and fingerprint must be specified together",
        ));
    }
    let name = args.next().unwrap_or_else(|| "help".into());
    let rest: Vec<_> = args.collect();
    let command = match (name.as_str(), rest.as_slice()) {
        ("help" | "--help", []) => Command::Help,
        ("hello", []) => Command::Hello,
        ("pair", [uri]) => {
            PairUri::parse(uri)?;
            Command::Pair(uri.clone())
        }
        ("throughput", []) => Command::Throughput,
        ("rename-album", [id, name]) if uuid_valid(id) && !name.is_empty() => {
            Command::Rename(id.clone(), name.clone())
        }
        ("query", hashes)
            if !hashes.is_empty()
                && hashes.len() <= 500
                && hashes.iter().all(|h| hash_valid(h)) =>
        {
            Command::Query(hashes.to_vec())
        }
        ("send", _) => {
            let mut files = Vec::new();
            let mut album = "Test".to_string();
            let mut drop_after = None;
            let mut resume = false;
            let mut values = rest.into_iter();
            while let Some(value) = values.next() {
                match value.as_str() {
                    "--album" => {
                        album = values
                            .next()
                            .filter(|v| !v.is_empty())
                            .ok_or_else(|| invalid("missing album name"))?
                    }
                    "--drop-after" => {
                        let bytes: u64 = values
                            .next()
                            .ok_or_else(|| invalid("missing drop threshold"))?
                            .parse()?;
                        if bytes == 0 || drop_after.is_some() {
                            return Err(invalid("drop threshold must be positive and unique"));
                        }
                        drop_after = Some(bytes);
                    }
                    "--resume" => resume = true,
                    "--" => {
                        files.extend(values.map(PathBuf::from));
                        break;
                    }
                    _ if value.starts_with("--") => return Err(invalid("unknown send option")),
                    _ => files.push(value.into()),
                }
            }
            if files.is_empty() == !resume || (resume && album != "Test") {
                return Err(invalid(
                    "send needs files or --resume; resumed metadata cannot change",
                ));
            }
            Command::Send {
                files,
                album,
                drop_after,
                resume,
            }
        }
        _ => return Err(invalid("invalid command or arguments")),
    };
    Ok(Options {
        state,
        address,
        fingerprint: pin,
        command,
    })
}

pub fn uuid_valid(value: &str) -> bool {
    let b = value.as_bytes();
    b.len() == 36
        && b[14] == b'4'
        && matches!(b[19], b'8' | b'9' | b'a' | b'b')
        && b.iter().enumerate().all(|(i, c)| {
            if matches!(i, 8 | 13 | 18 | 23) {
                *c == b'-'
            } else {
                c.is_ascii_hexdigit()
            }
        })
}

pub fn hash_valid(value: &str) -> bool {
    value.len() == 64
        && value
            .bytes()
            .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
}

pub struct PairUri {
    pub addresses: Vec<SocketAddrV4>,
    pub token: String,
    pub fingerprint: String,
}

impl PairUri {
    pub fn parse(uri: &str) -> Result<Self> {
        let query = uri
            .strip_prefix("ciemnia://pair?")
            .ok_or_else(|| invalid("invalid pairing URI"))?;
        let mut fields = BTreeMap::new();
        for field in query.split('&') {
            let (key, value) = field
                .split_once('=')
                .ok_or_else(|| invalid("invalid URI field"))?;
            if fields.insert(key, decode(value)?).is_some() {
                return Err(invalid("duplicate URI field"));
            }
        }
        let get = |key| fields.get(key).ok_or_else(|| invalid("missing URI field"));
        if get("v")? != "1" {
            return Err(invalid("E-S3: incompatible protocol"));
        }
        let port: u16 = get("p")?.parse()?;
        if port == 0 {
            return Err(invalid("invalid port"));
        }
        let addresses = get("h")?
            .split(',')
            .map(|host| {
                let ip: Ipv4Addr = host.parse()?;
                if !(ip.is_private() || ip.is_link_local() || ip.is_loopback()) {
                    return Err(invalid("non-private address"));
                }
                Ok(SocketAddrV4::new(ip, port))
            })
            .collect::<Result<Vec<_>>>()?;
        let token = get("t")?.clone();
        if URL_SAFE_NO_PAD.decode(&token)?.len() != 16 {
            return Err(invalid("invalid pairing token"));
        }
        let pin = get("f")?.clone();
        fingerprint(&pin)?;
        get("n")?;
        Ok(Self {
            addresses,
            token,
            fingerprint: pin,
        })
    }
}

fn decode(value: &str) -> Result<String> {
    let mut result = Vec::new();
    let mut bytes = value.bytes();
    while let Some(byte) = bytes.next() {
        if byte == b'%' {
            let a = bytes
                .next()
                .and_then(|b| (b as char).to_digit(16))
                .ok_or_else(|| invalid("invalid URI escape"))?;
            let b = bytes
                .next()
                .and_then(|b| (b as char).to_digit(16))
                .ok_or_else(|| invalid("invalid URI escape"))?;
            result.push((a * 16 + b) as u8);
        } else {
            result.push(byte);
        }
    }
    Ok(String::from_utf8(result)?)
}
