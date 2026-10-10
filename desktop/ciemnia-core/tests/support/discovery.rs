use ciemnia_core::discovery::{Advertisement, Discovery, DiscoveryFuture};
use std::{
    io,
    sync::{
        Arc, Mutex,
        atomic::{AtomicBool, Ordering},
        mpsc,
    },
};
use tokio::sync::Notify;

#[derive(Default)]
pub struct Published {
    pub current: Option<Advertisement>,
    pub history: Vec<Advertisement>,
    pub withdrawals: usize,
}

#[derive(Clone, Default)]
pub struct Probe {
    pub published: Arc<Mutex<Published>>,
    pub fail_publish: Arc<AtomicBool>,
    pub fail_withdraw: Arc<AtomicBool>,
    pub fail_async: Arc<AtomicBool>,
    pub changed: Arc<Notify>,
    pause_withdraw: Arc<AtomicBool>,
    resume: Arc<Notify>,
    entered: Arc<Mutex<Option<mpsc::Sender<()>>>>,
}

impl Probe {
    pub fn raise_error(&self) {
        self.fail_async.store(true, Ordering::SeqCst);
        self.changed.notify_one();
    }

    pub fn pause_withdrawal(&self) -> mpsc::Receiver<()> {
        let (sender, receiver) = mpsc::channel();
        *self.entered.lock().unwrap() = Some(sender);
        self.pause_withdraw.store(true, Ordering::SeqCst);
        receiver
    }

    pub fn resume_withdrawal(&self) {
        self.resume.notify_one();
    }
}

impl Discovery for Probe {
    fn publish(&mut self, advertisement: &Advertisement) -> io::Result<()> {
        if self.fail_publish.load(Ordering::SeqCst) {
            return Err(io::Error::other("test publish failure"));
        }
        let mut published = self.published.lock().unwrap();
        published.current = Some(advertisement.clone());
        published.history.push(advertisement.clone());
        Ok(())
    }

    fn withdraw(&mut self) -> DiscoveryFuture<'_> {
        Box::pin(async move {
            if self.pause_withdraw.swap(false, Ordering::SeqCst) {
                self.entered
                    .lock()
                    .unwrap()
                    .take()
                    .unwrap()
                    .send(())
                    .unwrap();
                self.resume.notified().await;
            }
            let mut published = self.published.lock().unwrap();
            if published.current.take().is_some() {
                published.withdrawals += 1;
            }
            if self.fail_withdraw.load(Ordering::SeqCst) {
                return Err(io::Error::other("test withdrawal failure"));
            }
            Ok(())
        })
    }

    fn next_error(&self) -> DiscoveryFuture<'_> {
        Box::pin(async move {
            if self.published.lock().unwrap().current.is_none() {
                return std::future::pending().await;
            }
            loop {
                let changed = self.changed.notified();
                if self.fail_async.swap(false, Ordering::SeqCst) {
                    return Err(io::Error::other("test daemon failure"));
                }
                changed.await;
            }
        })
    }
}
