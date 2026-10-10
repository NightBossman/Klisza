use ciemnia_core::{protocol::*, server::*, storage::DiskOps};
use std::{
    fs, io,
    path::{Path, PathBuf},
    sync::{
        Arc, Mutex,
        atomic::{AtomicU64, Ordering},
    },
    time::{Duration, SystemTime},
};

#[path = "../../../../tools/demo-media/fixtures/protocol_payload.rs"]
pub mod media;

#[derive(Clone)]
pub struct TestDisk(pub Arc<AtomicU64>);

impl Default for TestDisk {
    fn default() -> Self {
        Self(Arc::new(AtomicU64::new(u64::MAX)))
    }
}

impl DiskOps for TestDisk {
    fn free_bytes(&self, _: &Path) -> io::Result<u64> {
        Ok(self.0.load(Ordering::Relaxed))
    }
    fn hide_directory(&self, _: &Path) -> io::Result<()> {
        Ok(())
    }
    fn move_file(&self, source: &Path, target: &Path, replace: bool) -> io::Result<()> {
        if replace || source.is_dir() {
            if source.is_dir()
                && !replace
                && target.exists()
                && source.to_string_lossy().to_lowercase()
                    != target.to_string_lossy().to_lowercase()
            {
                return Err(io::ErrorKind::AlreadyExists.into());
            }
            fs::rename(source, target)
        } else {
            fs::hard_link(source, target)?;
            fs::remove_file(source)
        }
    }
    fn copy_file(&self, source: &Path, target: &Path) -> io::Result<()> {
        let mut output = fs::File::create_new(target)?;
        io::copy(&mut fs::File::open(source)?, &mut output)?;
        output.sync_all()
    }
    fn hard_link(&self, source: &Path, target: &Path) -> io::Result<()> {
        fs::hard_link(source, target)
    }
    fn set_times(&self, path: &Path, ms: i64) -> io::Result<()> {
        let time = if ms >= 0 {
            SystemTime::UNIX_EPOCH + Duration::from_millis(ms as u64)
        } else {
            SystemTime::UNIX_EPOCH - Duration::from_millis(ms.unsigned_abs())
        };
        fs::File::options()
            .write(true)
            .open(path)?
            .set_modified(time)
    }
}

#[derive(Default)]
pub struct Events(pub Mutex<Vec<ServerEvent>>);
impl EventSink for Events {
    fn emit(&self, event: ServerEvent) {
        self.0.lock().unwrap().push(event);
    }
}

pub struct Directory(pub PathBuf);
impl Directory {
    pub fn new() -> Self {
        static NEXT: AtomicU64 = AtomicU64::new(0);
        let path = std::env::temp_dir().join(format!(
            "ciemnia-storage-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&path).unwrap();
        Self(path)
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

pub fn request(number: u32, bytes: &[u8]) -> DeclareFileRequest {
    DeclareFileRequest {
        file_id: format!("00000000-0000-4000-8000-{number:012}"),
        batch_id: "10000000-0000-4000-8000-000000000000".into(),
        sha256: ring::digest::digest(&ring::digest::SHA256, bytes)
            .as_ref()
            .iter()
            .map(|b| format!("{b:02x}"))
            .collect(),
        size: bytes.len() as u64,
        file_name: "photo.jpg".into(),
        mime_type: "image/jpeg".into(),
        mtime_ms: 1_700_000_000_123,
        taken_local_date: "2026-10-09".into(),
        album: Album {
            album_id: "20000000-0000-4000-8000-000000000000".into(),
            name: "Wakacje".into(),
        },
    }
}
