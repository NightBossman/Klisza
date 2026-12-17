use crate::{
    data::{ensure_directory, reject_link},
    server::ServerEvent,
};
use std::{
    fs::{self, File, OpenOptions},
    io::{self, Write},
    path::{Path, PathBuf},
    sync::{
        Mutex,
        atomic::{AtomicBool, Ordering},
    },
};

pub const LOG_MAX_BYTES: u64 = 1024 * 1024;
const LINE_MAX_BYTES: usize = 4096;
pub struct EventLog {
    root: PathBuf,
    writer: Mutex<Writer>,
    failed: AtomicBool,
}
struct Writer {
    file: Option<File>,
    size: u64,
    folder_available: Option<bool>,
}
impl EventLog {
    pub fn open(data_root: &Path) -> io::Result<Self> {
        let root = data_root.join("logs");
        ensure_directory(&root)?;
        for name in ["ciemnia.log", "ciemnia.1.log", "ciemnia.2.log"] {
            reject_link(&root.join(name))?;
        }
        let file = OpenOptions::new()
            .create(true)
            .append(true)
            .open(root.join("ciemnia.log"))?;
        let size = file.metadata()?.len();
        if size > LOG_MAX_BYTES {
            file.set_len(LOG_MAX_BYTES)?;
        }
        let log = Self {
            root,
            writer: Mutex::new(Writer {
                file: Some(file),
                size,
                folder_available: None,
            }),
            failed: AtomicBool::new(false),
        };
        if size > LOG_MAX_BYTES {
            log.rotate(&mut log.writer.lock().unwrap())?;
        }
        Ok(log)
    }
    pub fn failed(&self) -> bool {
        self.failed.load(Ordering::Relaxed)
    }
    pub fn record(&self, level: &str, fields: &str) -> io::Result<()> {
        let result = self.write(level, fields);
        self.failed.store(result.is_err(), Ordering::Relaxed);
        result
    }
    fn write(&self, level: &str, fields: &str) -> io::Result<()> {
        if fields.contains(['\r', '\n']) || !matches!(level, "INFO" | "WARN" | "ERROR") {
            return Err(io::ErrorKind::InvalidInput.into());
        }
        let mut line = format!("{} {level} {fields}", crate::server::timestamp());
        if line.len() >= LINE_MAX_BYTES {
            let mut end = LINE_MAX_BYTES - 4;
            while !line.is_char_boundary(end) {
                end -= 1;
            }
            line.truncate(end);
            line.push('…');
        }
        line.push('\n');
        let mut writer = self
            .writer
            .lock()
            .map_err(|_| io::Error::other("Event log lock is poisoned"))?;
        if writer.file.is_none() || writer.size + line.len() as u64 > LOG_MAX_BYTES {
            self.rotate(&mut writer)?;
        }
        let file = writer.file.as_mut().unwrap();
        file.write_all(line.as_bytes())?;
        file.flush()?;
        writer.size += line.len() as u64;
        Ok(())
    }
    fn rotate(&self, writer: &mut Writer) -> io::Result<()> {
        ensure_directory(&self.root)?;
        for name in ["ciemnia.log", "ciemnia.1.log", "ciemnia.2.log"] {
            reject_link(&self.root.join(name))?;
        }
        if let Some(file) = writer.file.take() {
            file.sync_all()?;
        }
        let active = self.root.join("ciemnia.log");
        let first = self.root.join("ciemnia.1.log");
        let oldest = self.root.join("ciemnia.2.log");
        if oldest.try_exists()? {
            fs::remove_file(oldest)?;
        }
        if first.try_exists()? {
            fs::rename(first, self.root.join("ciemnia.2.log"))?;
        }
        if active.try_exists()? {
            fs::rename(&active, self.root.join("ciemnia.1.log"))?;
        }
        writer.file = Some(
            OpenOptions::new()
                .create_new(true)
                .write(true)
                .open(active)?,
        );
        writer.size = 0;
        Ok(())
    }
    pub fn sync(&self) -> io::Result<()> {
        let writer = self
            .writer
            .lock()
            .map_err(|_| io::Error::other("Event log lock is poisoned"))?;
        if let Some(file) = &writer.file {
            file.sync_all()?;
        }
        Ok(())
    }
    pub fn event(&self, event: &ServerEvent) -> io::Result<()> {
        use ServerEvent::*;
        if let SaveRootAvailable(available) = event {
            let mut writer = self
                .writer
                .lock()
                .map_err(|_| io::Error::other("Event log lock is poisoned"))?;
            if writer.folder_available == Some(*available) {
                return Ok(());
            }
            writer.folder_available = Some(*available);
        }
        let (level, fields) = match event {
            RequestCompleted {
                operation,
                file_id,
                batch_id,
                status,
                code,
            } if *status >= 400 => (
                "ERROR",
                format!(
                    "batch={} file={} {operation} status={status} code={}",
                    batch_id.as_deref().unwrap_or("-"),
                    file_id.as_deref().unwrap_or("-"),
                    code.map_or("offset-conflict".into(), |code| format!("E-{code:?}"))
                ),
            ),
            FileDeclared {
                batch_id,
                file_id,
                name,
                size,
            } => (
                "INFO",
                format!(
                    "batch={batch_id} file={file_id} declare size={size} name={}",
                    quoted(name)
                ),
            ),
            FileReceived(receipt) => (
                "INFO",
                format!(
                    "file={} commit ok via={} name={}",
                    receipt.file_id,
                    match receipt.via {
                        crate::protocol::ReceiptVia::Upload => "UPLOAD",
                        crate::protocol::ReceiptVia::Copy => "COPY",
                        crate::protocol::ReceiptVia::Dedup => "DEDUP",
                    },
                    quoted(&receipt.relative_path)
                ),
            ),
            Listening(address) => (
                "INFO",
                format!(
                    "listener {}",
                    if address.is_some() {
                        "started"
                    } else {
                        "stopped"
                    }
                ),
            ),
            ListenerFailed(failure) => ("ERROR", format!("listener code=E-X1 reason={failure:?}")),
            ListenerWarning { reason, os } => match os {
                Some(code) => (
                    "WARN",
                    format!("listener warning reason={reason} os={code}"),
                ),
                None => ("WARN", format!("listener warning reason={reason}")),
            },
            PairingClosed => ("INFO", "pairing closed".into()),
            Paired { .. } => ("INFO", "pairing completed".into()),
            DeviceRenamed { .. } => ("INFO", "device renamed".into()),
            DeviceForgotten => ("INFO", "device forgotten".into()),
            NetworkRefreshed => ("INFO", "network refreshed".into()),
            SaveRootAvailable(available) => (
                if *available { "INFO" } else { "ERROR" },
                format!("save-root available={available}"),
            ),
            StorageBlocked(code) => ("ERROR", format!("storage code=E-{code:?}")),
            BatchStarted { item_count, .. } => {
                ("INFO", format!("batch started count={item_count}"))
            }
            BatchFinished {
                result,
                received_bytes,
                rejected,
                ..
            } => {
                for failed in &result.failed {
                    self.record(
                        "ERROR",
                        &format!(
                            "batch failed code=E-{:?} name={}",
                            failed.code,
                            quoted(&failed.file_name)
                        ),
                    )?;
                }
                (
                    "INFO",
                    format!(
                        "batch finished received={} dedup={} failed={} bytes={received_bytes} rejected={rejected:?}",
                        result.received,
                        result.deduplicated,
                        result.failed.len()
                    ),
                )
            }
            BatchExpired { batch_id } => ("INFO", format!("batch={batch_id} expired")),
            FileNameWithMultipleExtensions { file_id, rejected } => (
                "WARN",
                format!("file={file_id} multiple-extensions rejected={rejected}"),
            ),
            AlbumFolderRecreated { album_id } => {
                ("INFO", format!("album={album_id} folder recreated"))
            }
            Failed => ("ERROR", "server failed code=E-X1".into()),
            _ => return Ok(()),
        };
        self.record(level, &fields)
    }
}
fn quoted(value: &str) -> String {
    let mut output = String::from("\"");
    for character in value.chars().take(1024) {
        match character {
            '\\' | '"' => {
                output.push('\\');
                output.push(character);
            }
            character if character.is_control() => output.push(' '),
            character => output.push(character),
        }
    }
    output.push('"');
    output
}
