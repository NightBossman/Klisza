use super::platform::{io_error, reject_link};
use crate::{protocol::*, server::StorageResult};
use serde::{Deserialize, Serialize};
use std::{
    fs::{File, OpenOptions},
    io::{BufRead, BufReader, BufWriter, Read, Seek, SeekFrom, Write},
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

pub(crate) struct Journal {
    path: PathBuf,
    index: Vec<([u8; 4], u32)>,
    overflow_start: Option<u64>,
}

impl Journal {
    pub fn rewrite(
        &mut self,
        disk: &dyn super::DiskOps,
        mut update: impl FnMut(&mut Entry),
    ) -> StorageResult<()> {
        let temporary = self.path.with_extension("jsonl.new");
        reject_link(&temporary)?;
        let mut writer = BufWriter::new(File::create(&temporary).map_err(io_error)?);
        let reader = BufReader::new(File::open(&self.path).map_err(io_error)?);
        for line in reader.lines() {
            let mut entry: Entry =
                serde_json::from_str(&line.map_err(io_error)?).map_err(|_| ErrorCode::C6)?;
            update(&mut entry);
            serde_json::to_writer(&mut writer, &entry).map_err(|_| ErrorCode::C6)?;
            writer.write_all(b"\n").map_err(io_error)?;
        }
        writer.flush().map_err(io_error)?;
        writer.get_ref().sync_all().map_err(io_error)?;
        drop(writer);
        disk.move_file(&temporary, &self.path, true)
            .map_err(io_error)?;
        *self = Self::open(self.path.parent().ok_or(ErrorCode::C6)?)?;
        Ok(())
    }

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
        let mut index = Vec::new();
        let mut overflow_start = None;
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
            let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
            let key = hash_key(&entry.receipt.sha256)?;
            if let Some(offset) = compact_offset(good_end, &mut overflow_start) {
                index.push((key, offset));
            }
            good_end += length as u64;
        }
        drop(reader);
        if file.metadata().map_err(io_error)?.len() != good_end {
            file.set_len(good_end).map_err(io_error)?;
            file.sync_all().map_err(io_error)?;
        }
        file.rewind().map_err(io_error)?;
        index.sort_unstable();
        index.shrink_to_fit();
        Ok(Self {
            path,
            index,
            overflow_start,
        })
    }

    pub fn find(&self, mut matches: impl FnMut(&Entry) -> bool) -> StorageResult<Option<Entry>> {
        let file = File::open(&self.path).map_err(io_error)?;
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

    pub fn for_hash(
        &self,
        hash: &str,
        mut visit: impl FnMut(Entry) -> StorageResult<()>,
    ) -> StorageResult<()> {
        let key = hash_key(hash)?;
        let start = self.index.partition_point(|(hash, _)| hash < &key);
        let end = self.index.partition_point(|(hash, _)| hash <= &key);
        if start == end && self.overflow_start.is_none() {
            return Ok(());
        }
        let mut reader = BufReader::new(File::open(&self.path).map_err(io_error)?);
        let mut line = String::new();
        for (_, offset) in &self.index[start..end] {
            reader
                .seek(SeekFrom::Start(u64::from(*offset)))
                .map_err(io_error)?;
            line.clear();
            reader.read_line(&mut line).map_err(io_error)?;
            let entry: Entry = serde_json::from_str(&line).map_err(|_| ErrorCode::C6)?;
            if entry.receipt.sha256 == hash {
                visit(entry)?;
            }
        }
        if let Some(offset) = self.overflow_start {
            reader.seek(SeekFrom::Start(offset)).map_err(io_error)?;
            loop {
                line.clear();
                if reader.read_line(&mut line).map_err(io_error)? == 0 {
                    break;
                }
                let entry: Entry = serde_json::from_str(&line).map_err(|_| ErrorCode::C6)?;
                if entry.receipt.sha256 == hash {
                    visit(entry)?;
                }
            }
        }
        Ok(())
    }

    pub fn append(&mut self, entry: &Entry) -> StorageResult<bool> {
        let key = hash_key(&entry.receipt.sha256)?;
        let mut exists = false;
        self.for_hash(&entry.receipt.sha256, |e| {
            exists |= e.receipt.file_id == entry.receipt.file_id;
            Ok(())
        })?;
        if exists {
            return Ok(false);
        }
        let mut bytes = serde_json::to_vec(entry).map_err(|_| ErrorCode::C6)?;
        bytes.push(b'\n');
        let mut file = OpenOptions::new()
            .append(true)
            .open(&self.path)
            .map_err(io_error)?;
        let length = file.metadata().map_err(io_error)?.len();
        let mut overflow_start = self.overflow_start;
        let offset = compact_offset(length, &mut overflow_start);
        if offset.is_some() && self.index.len() == self.index.capacity() {
            self.index
                .try_reserve_exact(1024)
                .map_err(|_| ErrorCode::C6)?;
        }
        if let Err(error) = file.write_all(&bytes).and_then(|_| file.sync_all()) {
            let _ = file.set_len(length).and_then(|_| file.sync_all());
            return Err(io_error(error));
        }
        self.overflow_start = overflow_start;
        if let Some(offset) = offset {
            let position = self.index.partition_point(|item| item <= &(key, offset));
            self.index.insert(position, (key, offset));
        }
        Ok(true)
    }
}

fn compact_offset(offset: u64, overflow_start: &mut Option<u64>) -> Option<u32> {
    if overflow_start.is_some() {
        return None;
    }
    match u32::try_from(offset) {
        Ok(offset) => Some(offset),
        Err(_) => {
            *overflow_start = Some(offset);
            None
        }
    }
}

fn hash_key(hash: &str) -> StorageResult<[u8; 4]> {
    if !crate::server::validation::hash(hash) {
        return Err(ErrorCode::X1.into());
    }
    let mut key = [0; 4];
    for (index, pair) in hash.as_bytes().as_chunks::<2>().0.iter().enumerate() {
        let digit = |byte: u8| {
            if byte <= b'9' {
                byte - b'0'
            } else {
                byte - b'a' + 10
            }
        };
        key[index % 4] ^= digit(pair[0]) * 16 + digit(pair[1]);
    }
    Ok(key)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::BufWriter;

    #[test]
    fn compact_offsets_keep_the_last_u32_and_scan_every_later_entry() {
        let boundary = u64::from(u32::MAX);
        let mut overflow_start = None;
        assert_eq!(
            compact_offset(boundary, &mut overflow_start),
            Some(u32::MAX)
        );
        assert_eq!(overflow_start, None);
        assert_eq!(compact_offset(boundary + 1, &mut overflow_start), None);
        assert_eq!(overflow_start, Some(boundary + 1));
        assert_eq!(compact_offset(boundary + 1024, &mut overflow_start), None);
        assert_eq!(overflow_start, Some(boundary + 1));
    }

    #[test]
    fn compressed_index_filters_colliding_keys_by_the_full_sha256() {
        let root =
            std::env::temp_dir().join(format!("ciemnia-journal-collision-{}", std::process::id()));
        std::fs::create_dir(&root).unwrap();
        let hashes = [format!("{:064x}", 1), format!("{:032x}{:032x}", 1, 0)];
        assert_eq!(hash_key(&hashes[0]).unwrap(), hash_key(&hashes[1]).unwrap());
        let mut journal = Journal::open(&root).unwrap();
        for (number, hash) in hashes.iter().enumerate() {
            let request = DeclareFileRequest {
                file_id: format!("00000000-0000-4000-8000-{number:012}"),
                batch_id: "10000000-0000-4000-8000-000000000000".into(),
                album: Album {
                    album_id: "20000000-0000-4000-8000-000000000000".into(),
                    name: "Test".into(),
                },
                file_name: "demo.jpg".into(),
                mime_type: "image/jpeg".into(),
                sha256: hash.clone(),
                size: 128,
                mtime_ms: 0,
                taken_local_date: "2026-10-12".into(),
            };
            let entry = Entry {
                receipt: Receipt {
                    file_id: request.file_id.clone(),
                    sha256: hash.clone(),
                    relative_path: "Test/demo.jpg".into(),
                    received_at: "2026-10-12T00:00:00.000Z".into(),
                    via: ReceiptVia::Upload,
                },
                size: 128,
                album_id: request.album.album_id.clone(),
                save_root: root.clone(),
                request,
            };
            assert!(journal.append(&entry).unwrap());
            assert!(!journal.append(&entry).unwrap());
        }
        drop(journal);
        let mut journal = Journal::open(&root).unwrap();
        for overflow in [false, true] {
            if overflow {
                journal.overflow_start = Some(u64::from(journal.index[1].1));
                journal.index.truncate(1);
            }
            for (number, hash) in hashes.iter().enumerate() {
                let mut found = vec![];
                journal
                    .for_hash(hash, |entry| {
                        found.push(entry.receipt.file_id);
                        Ok(())
                    })
                    .unwrap();
                assert_eq!(found, [format!("00000000-0000-4000-8000-{number:012}")]);
            }
        }
        let mut extra = journal.find(|_| true).unwrap().unwrap();
        extra.receipt.file_id = "00000000-0000-4000-8000-000000000002".into();
        extra.request.file_id = extra.receipt.file_id.clone();
        extra.receipt.sha256 = format!("{:064x}", 2);
        extra.request.sha256 = extra.receipt.sha256.clone();
        assert!(journal.append(&extra).unwrap());
        assert!(!journal.append(&extra).unwrap());
        assert_eq!(journal.index.len(), 1);
        let mut found = Vec::new();
        journal
            .for_hash(&extra.receipt.sha256, |entry| {
                found.push(entry.receipt.file_id);
                Ok(())
            })
            .unwrap();
        assert_eq!(found, [extra.receipt.file_id.clone()]);
        drop(journal);
        let journal = Journal::open(&root).unwrap();
        assert_eq!(journal.index.len(), 3);
        assert_eq!(
            journal.find(|_| true).unwrap().unwrap().receipt.file_id,
            extra.receipt.file_id
        );
        drop(journal);
        std::fs::remove_file(root.join("receipts.jsonl")).unwrap();
        std::fs::remove_dir(root).unwrap();
    }

    #[test]
    fn hundred_thousand_entries_keep_only_eight_bytes_per_entry() {
        let root =
            std::env::temp_dir().join(format!("ciemnia-journal-index-{}", std::process::id()));
        std::fs::create_dir(&root).unwrap();
        let path = root.join("receipts.jsonl");
        let mut file = BufWriter::new(File::create(&path).unwrap());
        for number in 0..100_000u64 {
            let hash = format!("{number:064x}");
            let request = DeclareFileRequest {
                file_id: format!("00000000-0000-4000-8000-{number:012}"),
                batch_id: "10000000-0000-4000-8000-000000000000".into(),
                album: Album {
                    album_id: "20000000-0000-4000-8000-000000000000".into(),
                    name: "Test".into(),
                },
                file_name: "test.jpg".into(),
                mime_type: "image/jpeg".into(),
                sha256: hash.clone(),
                size: 128,
                mtime_ms: 0,
                taken_local_date: "2026-10-10".into(),
            };
            let entry = Entry {
                receipt: Receipt {
                    file_id: request.file_id.clone(),
                    sha256: hash,
                    relative_path: "Test/test.jpg".into(),
                    received_at: "2026-10-10T00:00:00.000Z".into(),
                    via: ReceiptVia::Upload,
                },
                size: 128,
                album_id: request.album.album_id.clone(),
                save_root: root.clone(),
                request,
            };
            serde_json::to_writer(&mut file, &entry).unwrap();
            file.write_all(b"\n").unwrap();
        }
        file.flush().unwrap();
        drop(file);
        let mut journal = Journal::open(&root).unwrap();
        assert_eq!(journal.index.len(), 100_000);
        assert_eq!(
            journal.index.capacity() * std::mem::size_of::<([u8; 4], u32)>(),
            800_000
        );
        for number in [0, 50_000, 99_999] {
            let mut found = 0;
            journal
                .for_hash(&format!("{number:064x}"), |entry| {
                    assert_eq!(
                        entry.receipt.file_id,
                        format!("00000000-0000-4000-8000-{number:012}")
                    );
                    found += 1;
                    Ok(())
                })
                .unwrap();
            assert_eq!(found, 1);
        }
        let mut extra = None;
        journal
            .for_hash(&format!("{:064x}", 0), |entry| {
                extra = Some(entry);
                Ok(())
            })
            .unwrap();
        let mut extra = extra.unwrap();
        extra.receipt.file_id = "00000000-0000-4000-8000-000000100000".into();
        extra.request.file_id = extra.receipt.file_id.clone();
        assert!(journal.append(&extra).unwrap());
        assert!(journal.index.capacity() * std::mem::size_of::<([u8; 4], u32)>() <= 808_192);
        drop(journal);
        std::fs::remove_file(path).unwrap();
        std::fs::remove_dir(root).unwrap();
    }
}
