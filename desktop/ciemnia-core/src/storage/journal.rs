use super::platform::{io_error, reject_link};
use crate::{protocol::*, server::StorageResult};
use serde::{Deserialize, Serialize};
use std::{
    fs::{File, OpenOptions},
    io::{BufRead, BufReader, Read, Seek, Write},
    path::{Path, PathBuf},
};

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub(crate) struct Entry {
    #[serde(flatten)]
    pub receipt: Receipt,
    pub size: u64,
    pub album_id: String,
    pub save_root: PathBuf,
    pub request: DeclareFileRequest,
}

pub(crate) struct Journal(PathBuf);

impl Journal {
    pub fn open(data_root: &Path) -> StorageResult<Self> {
        let path = data_root.join("receipts.jsonl");
        reject_link(&path)?;
        let mut file = OpenOptions::new()
            .read(true)
            .write(true)
            .create(true)
            .truncate(false)
            .open(&path)
            .map_err(io_error)?;
        let mut reader = BufReader::new(&file);
        let mut good_end = 0;
        loop {
            let mut line = Vec::new();
            let length = reader
                .by_ref()
                .take(1_048_577)
                .read_until(b'\n', &mut line)
                .map_err(io_error)?;
            if length == 0 {
                break;
            }
            if length > 1_048_576 {
                return Err(ErrorCode::C6.into());
            }
            if !line.ends_with(b"\n") {
                break;
            }
            let _: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
            good_end += length as u64;
        }
        drop(reader);
        if file.metadata().map_err(io_error)?.len() != good_end {
            file.set_len(good_end).map_err(io_error)?;
            file.sync_all().map_err(io_error)?;
        }
        file.rewind().map_err(io_error)?;
        Ok(Self(path))
    }

    pub fn find(&self, mut matches: impl FnMut(&Entry) -> bool) -> StorageResult<Option<Entry>> {
        let file = File::open(&self.0).map_err(io_error)?;
        let mut found = None;
        for line in BufReader::new(file).lines() {
            let entry: Entry =
                serde_json::from_str(&line.map_err(io_error)?).map_err(|_| ErrorCode::C6)?;
            if matches(&entry) {
                found = Some(entry);
            }
        }
        Ok(found)
    }

    pub fn append(&self, entry: &Entry) -> StorageResult<()> {
        if self
            .find(|e| e.receipt.file_id == entry.receipt.file_id)?
            .is_some()
        {
            return Ok(());
        }
        let mut bytes = serde_json::to_vec(entry).map_err(|_| ErrorCode::C6)?;
        bytes.push(b'\n');
        let mut file = OpenOptions::new()
            .append(true)
            .open(&self.0)
            .map_err(io_error)?;
        let length = file.metadata().map_err(io_error)?.len();
        if let Err(error) = file.write_all(&bytes).and_then(|_| file.sync_all()) {
            let _ = file.set_len(length).and_then(|_| file.sync_all());
            return Err(io_error(error));
        }
        Ok(())
    }
}
