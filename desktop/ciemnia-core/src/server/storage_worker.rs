use std::{
    sync::mpsc,
    thread::{self, JoinHandle},
    time::Instant,
};

use tokio::sync::oneshot;

use super::{Storage, StorageResult};
use crate::protocol::ErrorCode;

type Job = Box<dyn FnOnce(&mut (dyn Storage + 'static)) + Send>;
pub(super) type StorageReply<T> = oneshot::Receiver<(StorageResult<T>, Option<Instant>)>;

enum WorkerState {
    Idle(Option<Box<dyn Storage>>),
    Running {
        sender: Option<mpsc::Sender<Job>>,
        handle: Option<JoinHandle<()>>,
    },
}

pub(crate) struct StorageWorker {
    state: WorkerState,
    batch_expiry: Option<Instant>,
}

impl StorageWorker {
    pub fn new(storage: Box<dyn Storage>) -> Self {
        let batch_expiry = storage.next_batch_expiry();
        Self {
            state: WorkerState::Idle(Some(storage)),
            batch_expiry,
        }
    }

    pub fn is_idle(&self) -> bool {
        matches!(self.state, WorkerState::Idle(_))
    }

    pub fn batch_expiry(&self) -> Option<Instant> {
        self.batch_expiry
    }

    pub fn set_batch_expiry(&mut self, expiry: Option<Instant>) -> bool {
        let changed = self.batch_expiry != expiry;
        self.batch_expiry = expiry;
        changed
    }

    fn sender(&mut self) -> StorageResult<&mpsc::Sender<Job>> {
        if let WorkerState::Idle(slot) = &mut self.state {
            if slot.is_none() {
                return Err(ErrorCode::X1.into());
            }
            let (sender, receiver) = mpsc::channel::<Job>();
            let (init_tx, init_rx) = mpsc::sync_channel::<Box<dyn Storage>>(1);
            // Spawn lazily so idle startup keeps zero extra threads while preserving one ThreadId.
            let handle = thread::Builder::new()
                .name("ciemnia-storage".into())
                .stack_size(256 * 1024)
                .spawn(move || {
                    let Ok(mut storage) = init_rx.recv() else {
                        return;
                    };
                    while let Ok(job) = receiver.recv() {
                        job(storage.as_mut());
                    }
                })
                .map_err(|_| ErrorCode::X1)?;
            let storage = slot.take().expect("checked storage presence");
            let _ = init_tx.send(storage);
            self.state = WorkerState::Running {
                sender: Some(sender),
                handle: Some(handle),
            };
        }
        match &self.state {
            WorkerState::Running {
                sender: Some(sender),
                ..
            } => Ok(sender),
            _ => Err(ErrorCode::X1.into()),
        }
    }

    pub fn submit<T: Send + 'static>(
        &mut self,
        action: impl FnOnce(&mut (dyn Storage + 'static)) -> StorageResult<T> + Send + 'static,
    ) -> StorageReply<T> {
        let (tx, rx) = oneshot::channel();
        let fallback_expiry = self.batch_expiry;
        let Ok(sender) = self.sender() else {
            let _ = tx.send((Err(ErrorCode::X1.into()), fallback_expiry));
            return rx;
        };
        let job: Job = Box::new(move |storage| {
            let result = action(storage);
            let expiry = storage.next_batch_expiry();
            let _ = tx.send((result, expiry));
        });
        let _ = sender.send(job);
        rx
    }

    pub fn enqueue(&mut self, action: impl FnOnce(&mut (dyn Storage + 'static)) + Send + 'static) {
        if let Ok(sender) = self.sender() {
            let _ = sender.send(Box::new(action));
        }
    }

    pub fn shutdown(&mut self) {
        match &mut self.state {
            WorkerState::Idle(slot) => {
                slot.take();
            }
            WorkerState::Running { sender, handle } => {
                sender.take();
                if let Some(handle) = handle.take() {
                    let _ = handle.join();
                }
            }
        }
    }
}
