use crate::disk::WindowsDisk;
use ciemnia_core::{
    config::{Config, ConfigStore},
    protocol::*,
    server::*,
    storage::DiskStorage,
};
use std::{
    cell::Cell,
    collections::HashMap,
    path::PathBuf,
    sync::Arc,
    time::{Duration, Instant},
};

const OPEN_RETRY_COOLDOWN: Duration = Duration::from_secs(2);

struct BatchProgress {
    started: Instant,
    bytes: u64,
    last_reported: Option<(u64, u64, Instant)>,
}

pub struct ManagedStorage {
    disk: Option<DiskStorage>,
    data_root: PathBuf,
    config: Config,
    store: ConfigStore,
    events: Arc<dyn EventSink>,
    batches: HashMap<String, BatchProgress>,
    files: HashMap<String, String>,
    folder_available: Cell<Option<bool>>,
    last_open_attempt: Option<Instant>,
}

impl ManagedStorage {
    pub fn new(
        data_root: PathBuf,
        config: Config,
        store: ConfigStore,
        events: Arc<dyn EventSink>,
    ) -> Self {
        let mut storage = Self {
            disk: None,
            data_root,
            config,
            store,
            events,
            batches: HashMap::new(),
            files: HashMap::new(),
            folder_available: Cell::new(None),
            last_open_attempt: None,
        };
        storage.disk = storage.open_disk(&storage.config).ok();
        if storage.disk.is_none() {
            storage.last_open_attempt = Some(Instant::now());
        }
        storage.report_folder(storage.disk.is_some());
        storage
    }
    fn try_open(&mut self) {
        if self.disk.is_some() {
            return;
        }
        if self
            .last_open_attempt
            .is_some_and(|at| at.elapsed() < OPEN_RETRY_COOLDOWN)
        {
            return;
        }
        self.last_open_attempt = Some(Instant::now());
        if let Ok(disk) = self.open_disk(&self.config) {
            self.disk = Some(disk);
        }
    }
    fn report_folder(&self, available: bool) {
        if self.folder_available.replace(Some(available)) != Some(available) {
            self.events.emit(ServerEvent::SaveRootAvailable(available));
        }
    }
    fn open_disk(&self, config: &Config) -> StorageResult<DiskStorage> {
        std::fs::create_dir_all(&config.save_root).map_err(ciemnia_core::storage::io_error)?;
        DiskStorage::open(
            &config.save_root,
            &self.data_root,
            Box::new(WindowsDisk),
            self.events.clone(),
            config.subfolder_layout,
            config.duplicate_strategy,
            config.max_file_bytes,
        )
    }
    fn call<T>(
        &mut self,
        action: impl FnOnce(&mut DiskStorage) -> StorageResult<T>,
    ) -> StorageResult<T> {
        self.try_open();
        let result = self
            .disk
            .as_mut()
            .ok_or(StorageError::Protocol(ErrorCode::C3))
            .and_then(action);
        if matches!(
            result,
            Err(StorageError::Protocol(
                ErrorCode::C2 | ErrorCode::C3 | ErrorCode::C4
            ))
        ) {
            if let Err(StorageError::Protocol(code)) = &result {
                self.events.emit(ServerEvent::StorageBlocked(*code));
            }
            self.report_folder(false);
        } else if result.is_ok() {
            self.report_folder(true);
        }
        result
    }
    fn progress(&mut self, batch_id: &str, bytes: u64) {
        let Some(batch) = self.batches.get_mut(batch_id) else {
            return;
        };
        batch.bytes = batch.bytes.saturating_add(bytes);
        let Some((received, total)) = self
            .disk
            .as_ref()
            .and_then(|disk| disk.batch_progress(batch_id))
        else {
            return;
        };
        let now = Instant::now();
        if batch
            .last_reported
            .is_some_and(|(previous, previous_total, time)| {
                previous == received
                    && previous_total == total
                    && now.duration_since(time) < Duration::from_millis(100)
            })
        {
            return;
        }
        batch.last_reported = Some((received, total, now));
        let millis = batch.started.elapsed().as_millis().max(1);
        self.events.emit(ServerEvent::TransferProgress {
            received: received.min(total),
            total,
            bytes_per_second: (u128::from(batch.bytes) * 1000 / millis).min(u128::from(u64::MAX))
                as u64,
        });
    }
}

impl Storage for ManagedStorage {
    fn record_rejection(&mut self, batch: &str, file: &str, code: ErrorCode) -> StorageResult<()> {
        self.call(|disk| disk.record_rejection(batch, file, code))
    }
    fn configure(&mut self, config: &Config) -> StorageResult<()> {
        config
            .validate()
            .map_err(|_| StorageError::Protocol(ErrorCode::X1))?;
        let old = self.config.clone();
        let destination_changed = old.save_root != config.save_root
            || old.subfolder_layout != config.subfolder_layout
            || old.duplicate_strategy != config.duplicate_strategy;
        if let Some(disk) = &mut self.disk {
            if destination_changed {
                std::fs::create_dir_all(&config.save_root)
                    .map_err(ciemnia_core::storage::io_error)?;
                disk.set_destination(
                    &config.save_root,
                    config.subfolder_layout,
                    config.duplicate_strategy,
                )?;
            }
        } else {
            match self.open_disk(config) {
                Ok(disk) => self.disk = Some(disk),
                Err(error) if old.save_root != config.save_root => return Err(error),
                Err(_) => {}
            }
        }
        if let Err(error) = self.store.save(config) {
            if let Some(disk) = &mut self.disk {
                let _ = disk.set_destination(
                    &old.save_root,
                    old.subfolder_layout,
                    old.duplicate_strategy,
                );
            }
            return Err(ciemnia_core::storage::io_error(error));
        }
        if let Some(disk) = &mut self.disk {
            disk.set_max_file_bytes(config.max_file_bytes);
        }
        self.config = config.clone();
        self.report_folder(self.disk.is_some());
        Ok(())
    }
    fn status(&mut self) -> StorageResult<StorageStatus> {
        self.try_open();
        let result = self
            .disk
            .as_mut()
            .ok_or(StorageError::Protocol(ErrorCode::C3))
            .and_then(Storage::status);
        self.report_folder(result.is_ok());
        result
    }
    fn open_batch(&mut self, request: OpenBatchRequest) -> StorageResult<()> {
        let id = request.batch_id.clone();
        self.call(|disk| disk.open_batch(request))?;
        self.batches.entry(id).or_insert_with(|| BatchProgress {
            started: Instant::now(),
            bytes: 0,
            last_reported: None,
        });
        Ok(())
    }
    fn finish_batch(&mut self, id: &str) -> StorageResult<FinishBatchResponse> {
        let response = self.call(|disk| disk.finish_batch(id))?;
        self.batches.remove(id);
        self.files.retain(|_, batch| batch != id);
        self.events.emit(ServerEvent::TransferIdle);
        Ok(response)
    }
    fn declare_file(&mut self, request: DeclareFileRequest) -> StorageResult<DeclareFileResponse> {
        let id = request.file_id.clone();
        let batch = request.batch_id.clone();
        let response = self.call(|disk| disk.declare_file(request))?;
        if matches!(response, DeclareFileResponse::Upload { .. }) {
            self.files.insert(id, batch.clone());
        }
        self.progress(&batch, 0);
        Ok(response)
    }
    fn begin_chunk(&mut self, id: &str, offset: u64) -> StorageResult<()> {
        self.call(|disk| disk.begin_chunk(id, offset))?;
        if let Some(batch) = self.files.get(id).cloned() {
            self.progress(&batch, 0);
        }
        Ok(())
    }
    fn write_chunk(&mut self, id: &str, bytes: &[u8]) -> StorageResult<u64> {
        let offset =
            ciemnia_core::resource_time!(DiskWrite, self.call(|disk| disk.write_chunk(id, bytes)))?;
        ciemnia_core::resource_time!(Progress, {
            if let Some(batch) = self.files.get(id).cloned() {
                self.progress(&batch, bytes.len() as u64);
            }
        });
        Ok(offset)
    }
    fn end_chunk(&mut self, id: &str) -> StorageResult<()> {
        self.call(|disk| disk.end_chunk(id))
    }
    fn close_session(&mut self, id: &str) -> StorageResult<()> {
        self.call(|disk| disk.close_session(id))
    }
    fn close_sessions(&mut self) -> StorageResult<()> {
        self.call(|disk| disk.close_sessions())
    }
    fn next_batch_expiry(&self) -> Option<Instant> {
        self.disk.as_ref().and_then(Storage::next_batch_expiry)
    }
    fn expire_idle_batches(&mut self) -> StorageResult<()> {
        let Some(disk) = &mut self.disk else {
            return Ok(());
        };
        let expired = disk.expire_idle_batch_ids()?;
        for id in expired {
            self.batches.remove(&id);
            self.files.retain(|_, batch| batch != &id);
        }
        Ok(())
    }
    fn commit_file(&mut self, id: &str) -> StorageResult<CommitFileResponse> {
        let response = self.call(|disk| disk.commit_file(id))?;
        if let Some(batch) = self.files.remove(id) {
            self.progress(&batch, 0);
        }
        Ok(response)
    }
    fn cancel_file(&mut self, id: &str) -> StorageResult<()> {
        self.call(|disk| disk.cancel_file(id))?;
        self.files.remove(id);
        Ok(())
    }
    fn query_receipts(
        &mut self,
        request: QueryReceiptsRequest,
    ) -> StorageResult<QueryReceiptsResponse> {
        self.call(|disk| disk.query_receipts(request))
    }
    fn rename_album(
        &mut self,
        id: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        self.call(|disk| disk.rename_album(id, request))
    }
}
