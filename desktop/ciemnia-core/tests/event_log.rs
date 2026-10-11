use ciemnia_core::{
    event_log::{EventLog, LOG_MAX_BYTES},
    protocol::{ErrorCode, Receipt, ReceiptVia},
    server::ServerEvent,
};
use std::{
    fs,
    path::PathBuf,
    sync::{
        Arc,
        atomic::{AtomicU32, Ordering},
    },
};

struct Directory(PathBuf);
impl Directory {
    fn new() -> Self {
        static NEXT: AtomicU32 = AtomicU32::new(0);
        let path = std::env::temp_dir().join(format!(
            "ciemnia-log-{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir_all(&path).unwrap();
        Self(path)
    }
    fn active(&self) -> PathBuf {
        self.0.join("logs/ciemnia.log")
    }
}
impl Drop for Directory {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

#[test]
fn rotation_keeps_three_bounded_files_and_restart_appends() {
    let dir = Directory::new();
    let log = EventLog::open(&dir.0).unwrap();
    for sequence in 0..1500 {
        log.record("INFO", &format!("sequence={sequence} {}", "ą".repeat(1800)))
            .unwrap();
    }
    log.sync().unwrap();
    drop(log);
    let files: Vec<_> = fs::read_dir(dir.0.join("logs"))
        .unwrap()
        .map(|entry| entry.unwrap())
        .collect();
    assert_eq!(files.len(), 3);
    for file in files {
        assert!(file.metadata().unwrap().len() <= LOG_MAX_BYTES);
        for line in fs::read_to_string(file.path()).unwrap().lines() {
            assert_eq!(line.as_bytes()[23], b'Z');
            assert_eq!(&line[24..30], " INFO ");
        }
    }
    let before = fs::read(dir.active()).unwrap();
    let log = EventLog::open(&dir.0).unwrap();
    log.record("INFO", "restart marker").unwrap();
    drop(log);
    let after = fs::read(dir.active()).unwrap();
    assert!(after.starts_with(&before));
    assert!(
        String::from_utf8(after)
            .unwrap()
            .ends_with("INFO restart marker\n")
    );
}
#[test]
fn events_escape_names_keep_codes_sizes_and_methods_and_skip_progress_bursts() {
    let dir = Directory::new();
    let log = EventLog::open(&dir.0).unwrap();
    log.event(&ServerEvent::FileDeclared {
        batch_id: "batch".into(),
        file_id: "file".into(),
        name: "demo\nERROR fake=1\"📷.jpg".into(),
        size: 12345,
    })
    .unwrap();
    log.event(&ServerEvent::FileReceived(Receipt {
        file_id: "file".into(),
        sha256: "hash-is-not-needed".into(),
        relative_path: "demo.jpg".into(),
        received_at: "unused".into(),
        via: ReceiptVia::Upload,
    }))
    .unwrap();
    log.event(&ServerEvent::RequestCompleted {
        operation: "file",
        file_id: Some("file".into()),
        batch_id: None,
        status: 415,
        code: Some(ErrorCode::F3),
    })
    .unwrap();
    log.event(&ServerEvent::Paired {
        device_name: "device-name-is-not-needed".into(),
    })
    .unwrap();
    for _ in 0..1000 {
        log.event(&ServerEvent::TransferProgress {
            received: 1,
            total: 14,
            bytes_per_second: 2,
        })
        .unwrap();
        log.event(&ServerEvent::SaveRootAvailable(true)).unwrap();
    }
    let text = fs::read_to_string(dir.active()).unwrap();
    assert_eq!(text.lines().count(), 5);
    for required in [
        "batch=batch file=file",
        "size=12345",
        "name=\"demo ERROR",
        "commit ok via=UPLOAD",
        "code=E-F3",
    ] {
        assert!(text.contains(required), "missing {required}");
    }
    for forbidden in [
        "hash-is-not-needed",
        "device-name-is-not-needed",
        "unused",
        "TransferProgress",
    ] {
        assert!(!text.contains(forbidden));
    }
}
#[test]
fn concurrent_records_are_complete_and_oversized_unicode_is_bounded() {
    let dir = Directory::new();
    let log = Arc::new(EventLog::open(&dir.0).unwrap());
    let threads: Vec<_> = (0..4)
        .map(|thread| {
            let log = log.clone();
            std::thread::spawn(move || {
                for sequence in 0..100 {
                    log.record("INFO", &format!("thread={thread} sequence={sequence}"))
                        .unwrap();
                }
            })
        })
        .collect();
    for thread in threads {
        thread.join().unwrap();
    }
    log.record("INFO", &"📷".repeat(10000)).unwrap();
    let text = fs::read_to_string(dir.active()).unwrap();
    assert_eq!(text.lines().count(), 401);
    assert!(text.lines().all(|line| line.len() < 4096));
    assert!(text.ends_with("…\n"));
    assert!(log.record("INFO", "forged\nERROR").is_err());
    assert!(log.failed());
    log.record("WARN", "recovered").unwrap();
    assert!(!log.failed());
}
