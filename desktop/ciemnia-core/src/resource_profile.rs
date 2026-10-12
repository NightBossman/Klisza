use std::{
    future::Future,
    sync::{
        Mutex, OnceLock,
        atomic::{AtomicU64, Ordering},
    },
    time::Instant,
};

#[derive(Clone, Copy)]
#[repr(usize)]
pub enum Metric {
    ConnectionPoll,
    TlsRead,
    TlsWrite,
    BodyAwait,
    StorageWrite,
    Progress,
    DiskWrite,
    Signature,
    Copy,
    QueueSend,
    RecycleWait,
    FlushWait,
    WorkerReceive,
    WorkerWrite,
    WorkerHash,
    WorkerRecycle,
    WorkerFlush,
    BeginPut,
    EndPut,
    Join,
}

const NAMES: [&str; 20] = [
    "connection_poll",
    "tls_read",
    "tls_write",
    "body_await",
    "storage_write",
    "progress",
    "disk_write",
    "signature",
    "copy",
    "queue_send",
    "recycle_wait",
    "flush_wait",
    "worker_receive",
    "worker_write",
    "worker_hash",
    "worker_recycle",
    "worker_flush",
    "begin_put",
    "end_put",
    "join",
];
static NANOS: [AtomicU64; 20] = [const { AtomicU64::new(0) }; 20];
static CALLS: [AtomicU64; 20] = [const { AtomicU64::new(0) }; 20];
static BYTES: AtomicU64 = AtomicU64::new(0);
static ACTIVE: AtomicU64 = AtomicU64::new(0);
static ORIGIN: OnceLock<Instant> = OnceLock::new();
static PUTS: Mutex<Vec<serde_json::Value>> = Mutex::new(Vec::new());

pub fn timed<T>(metric: Metric, action: impl FnOnce() -> T) -> T {
    let started = Instant::now();
    let result = action();
    record(metric, started.elapsed());
    result
}

pub fn record(metric: Metric, duration: std::time::Duration) {
    NANOS[metric as usize].fetch_add(duration.as_nanos() as u64, Ordering::Relaxed);
    CALLS[metric as usize].fetch_add(1, Ordering::Relaxed);
}

pub async fn polled<T>(metric: Metric, future: impl Future<Output = T>) -> T {
    let mut future = std::pin::pin!(future);
    std::future::poll_fn(|context| {
        let active = ACTIVE.load(Ordering::Relaxed) != 0;
        let started = Instant::now();
        let result = future.as_mut().poll(context);
        if active || ACTIVE.load(Ordering::Relaxed) != 0 {
            record(metric, started.elapsed());
        }
        result
    })
    .await
}

fn snapshot() -> [u64; 20] {
    std::array::from_fn(|index| NANOS[index].load(Ordering::Relaxed))
}

pub struct Put {
    started: Instant,
    before: [u64; 20],
    bytes: u64,
}

impl Default for Put {
    fn default() -> Self {
        ORIGIN.get_or_init(Instant::now);
        ACTIVE.fetch_add(1, Ordering::Relaxed);
        Self {
            started: Instant::now(),
            before: snapshot(),
            bytes: 0,
        }
    }
}

impl Put {
    pub fn bytes(&mut self, bytes: usize) {
        self.bytes += bytes as u64;
        BYTES.fetch_add(bytes as u64, Ordering::Relaxed);
    }
}

impl Drop for Put {
    fn drop(&mut self) {
        ACTIVE.fetch_sub(1, Ordering::Relaxed);
        let after = snapshot();
        let mut metrics = serde_json::Map::new();
        for (index, name) in NAMES.iter().enumerate() {
            metrics.insert(
                (*name).into(),
                (after[index].saturating_sub(self.before[index]) as f64 / 1e9).into(),
            );
        }
        let mut puts = PUTS.lock().unwrap();
        if puts.len() < 128 {
            puts.push(serde_json::json!({
                "start_seconds": self.started.duration_since(*ORIGIN.get().unwrap()).as_secs_f64(),
                "seconds": self.started.elapsed().as_secs_f64(), "bytes": self.bytes,
                "metrics_seconds": metrics,
            }));
        }
    }
}

pub fn report() -> serde_json::Value {
    let mut metrics = serde_json::Map::new();
    for (index, name) in NAMES.iter().enumerate() {
        metrics.insert(
            (*name).into(),
            serde_json::json!({
                "seconds": NANOS[index].load(Ordering::Relaxed) as f64 / 1e9,
                "calls": CALLS[index].load(Ordering::Relaxed),
            }),
        );
    }
    let calibration = AtomicU64::new(0);
    let started = Instant::now();
    for _ in 0..100_000 {
        let tick = Instant::now();
        calibration.fetch_add(tick.elapsed().as_nanos() as u64, Ordering::Relaxed);
        calibration.fetch_add(1, Ordering::Relaxed);
    }
    std::hint::black_box(calibration.load(Ordering::Relaxed));
    serde_json::json!({
        "bytes": BYTES.load(Ordering::Relaxed), "metrics": metrics, "puts": *PUTS.lock().unwrap(),
        "timer_calibration_iterations": 100_000,
        "timer_calibration_seconds": started.elapsed().as_secs_f64(),
    })
}

pub struct Tls<T>(pub T);

fn tls_timed<T>(metric: Metric, action: impl FnOnce() -> T) -> T {
    if ACTIVE.load(Ordering::Relaxed) != 0 {
        timed(metric, action)
    } else {
        action()
    }
}

impl<T: tokio::io::AsyncRead + Unpin> tokio::io::AsyncRead for Tls<T> {
    fn poll_read(
        self: std::pin::Pin<&mut Self>,
        cx: &mut std::task::Context<'_>,
        buffer: &mut tokio::io::ReadBuf<'_>,
    ) -> std::task::Poll<std::io::Result<()>> {
        tls_timed(Metric::TlsRead, || {
            std::pin::Pin::new(&mut self.get_mut().0).poll_read(cx, buffer)
        })
    }
}

impl<T: tokio::io::AsyncWrite + Unpin> tokio::io::AsyncWrite for Tls<T> {
    fn poll_write(
        self: std::pin::Pin<&mut Self>,
        cx: &mut std::task::Context<'_>,
        bytes: &[u8],
    ) -> std::task::Poll<std::io::Result<usize>> {
        tls_timed(Metric::TlsWrite, || {
            std::pin::Pin::new(&mut self.get_mut().0).poll_write(cx, bytes)
        })
    }
    fn poll_flush(
        self: std::pin::Pin<&mut Self>,
        cx: &mut std::task::Context<'_>,
    ) -> std::task::Poll<std::io::Result<()>> {
        tls_timed(Metric::TlsWrite, || {
            std::pin::Pin::new(&mut self.get_mut().0).poll_flush(cx)
        })
    }
    fn poll_shutdown(
        self: std::pin::Pin<&mut Self>,
        cx: &mut std::task::Context<'_>,
    ) -> std::task::Poll<std::io::Result<()>> {
        tls_timed(Metric::TlsWrite, || {
            std::pin::Pin::new(&mut self.get_mut().0).poll_shutdown(cx)
        })
    }
}
