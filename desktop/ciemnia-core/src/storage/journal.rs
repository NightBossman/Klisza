use super::platform::{io_error, reject_link};
use crate::{protocol::*, server::StorageResult};
use serde::{Deserialize, Serialize};
use std::{
    collections::HashMap,
    fs::{File, OpenOptions},
    io::{BufRead, BufReader, BufWriter, Read, Seek, SeekFrom, Write},
    path::{Path, PathBuf},
};

const IO_BUF_BYTES: usize = 64 * 1024;
const BLOOM_MIN_BITS: usize = 2048;
const BLOOM_MAX_BITS: usize = 128 * 1024 * 8;
const BLOOM_HASHES: u64 = 7;

#[derive(Deserialize)]
struct EntryFileId {
    #[serde(rename = "fileId")]
    file_id: String,
}

struct FileIdFilter {
    bits: Vec<u64>,
    mask: u64,
}

impl FileIdFilter {
    fn empty() -> Self {
        Self {
            bits: Vec::new(),
            mask: 0,
        }
    }

    fn for_entries(entries: usize) -> Self {
        if entries == 0 {
            return Self::empty();
        }
        let bit_count = entries
            .saturating_mul(10)
            .next_power_of_two()
            .clamp(BLOOM_MIN_BITS, BLOOM_MAX_BITS);
        Self {
            bits: vec![0; bit_count / 64],
            mask: (bit_count - 1) as u64,
        }
    }

    fn bit_count(&self) -> usize {
        self.bits.len() * 64
    }

    fn should_grow(&self, entries: usize) -> bool {
        let bits = self.bit_count();
        bits < BLOOM_MAX_BITS && entries.saturating_mul(6) > bits
    }

    fn insert(&mut self, value: &str) {
        if self.bits.is_empty() {
            return;
        }
        let (h1, h2) = file_id_hashes(value);
        for step in 0..BLOOM_HASHES {
            let bit = (h1.wrapping_add(step.wrapping_mul(h2)) & self.mask) as usize;
            self.bits[bit / 64] |= 1u64 << (bit % 64);
        }
    }

    fn may_contain(&self, value: &str) -> bool {
        if self.bits.is_empty() {
            return true;
        }
        let (h1, h2) = file_id_hashes(value);
        (0..BLOOM_HASHES).all(|step| {
            let bit = (h1.wrapping_add(step.wrapping_mul(h2)) & self.mask) as usize;
            self.bits[bit / 64] & (1u64 << (bit % 64)) != 0
        })
    }

    fn fill_all(&mut self) {
        self.bits.fill(u64::MAX);
    }
}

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
    file_ids: FileIdFilter,
    entry_count: usize,
}

impl Journal {
    pub fn rewrite(
        &mut self,
        disk: &dyn super::DiskOps,
        mut update: impl FnMut(&mut Entry),
    ) -> StorageResult<()> {
        let temporary = self.path.with_extension("jsonl.new");
        reject_link(&temporary)?;
        let mut writer =
            BufWriter::with_capacity(IO_BUF_BYTES, File::create(&temporary).map_err(io_error)?);
        let source = File::open(&self.path).map_err(io_error)?;
        let mut reader = BufReader::with_capacity(IO_BUF_BYTES, source);
        let mut line = Vec::new();
        let mut encoded = Vec::new();
        let mut index = Vec::with_capacity(self.index.len());
        let mut overflow_start = None;
        let mut file_ids = FileIdFilter::for_entries(self.entry_count);
        let mut entry_count = 0usize;
        let mut offset_acc = 0u64;
        loop {
            line.clear();
            if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                break;
            }
            let mut entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
            update(&mut entry);
            encoded.clear();
            serde_json::to_writer(&mut encoded, &entry).map_err(|_| ErrorCode::C6)?;
            encoded.push(b'\n');
            writer.write_all(&encoded).map_err(io_error)?;
            let key = hash_key(&entry.receipt.sha256)?;
            if let Some(offset) = compact_offset(offset_acc, &mut overflow_start) {
                index.push((key, offset));
            }
            file_ids.insert(&entry.receipt.file_id);
            entry_count += 1;
            offset_acc += encoded.len() as u64;
        }
        writer.flush().map_err(io_error)?;
        writer.get_ref().sync_all().map_err(io_error)?;
        drop(writer);
        disk.move_file(&temporary, &self.path, true)
            .map_err(io_error)?;
        index.sort_unstable();
        index.shrink_to_fit();
        if entry_count == 0 {
            file_ids = FileIdFilter::empty();
        }
        self.index = index;
        self.overflow_start = overflow_start;
        self.file_ids = file_ids;
        self.entry_count = entry_count;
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
        let file_len = file.metadata().map_err(io_error)?.len();
        let estimated = if file_len == 0 {
            0
        } else {
            (file_len / 450).max(1).min(usize::MAX as u64) as usize
        };
        let mut reader = BufReader::with_capacity(IO_BUF_BYTES, &file);
        let mut good_end = 0;
        let mut index = Vec::with_capacity(estimated.min(131_072));
        let mut overflow_start = None;
        let mut file_ids = FileIdFilter::for_entries(estimated);
        let mut entry_count = 0usize;
        let mut line = Vec::new();
        loop {
            line.clear();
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
            file_ids.insert(&entry.receipt.file_id);
            entry_count += 1;
            good_end += length as u64;
        }
        drop(reader);
        if file_len != good_end {
            file.set_len(good_end).map_err(io_error)?;
            file.sync_all().map_err(io_error)?;
        }
        file.rewind().map_err(io_error)?;
        index.sort_unstable();
        index.shrink_to_fit();
        if entry_count == 0 {
            file_ids = FileIdFilter::empty();
        }
        Ok(Self {
            path,
            index,
            overflow_start,
            file_ids,
            entry_count,
        })
    }

    #[cfg(test)]
    pub fn find(&self, mut matches: impl FnMut(&Entry) -> bool) -> StorageResult<Option<Entry>> {
        if self.entry_count == 0 {
            return Ok(None);
        }
        let mut reader =
            BufReader::with_capacity(IO_BUF_BYTES, File::open(&self.path).map_err(io_error)?);
        let mut line = Vec::new();
        let mut found = None;
        loop {
            line.clear();
            if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                break;
            }
            let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
            if matches(&entry) {
                found = Some(entry);
            }
        }
        Ok(found)
    }

    pub fn find_by_file_id(&self, file_id: &str) -> StorageResult<Option<Entry>> {
        if self.entry_count == 0 || !self.file_ids.may_contain(file_id) {
            return Ok(None);
        }
        let needle = file_id.as_bytes();
        let mut reader =
            BufReader::with_capacity(IO_BUF_BYTES, File::open(&self.path).map_err(io_error)?);
        let mut line = Vec::new();
        loop {
            line.clear();
            if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                break;
            }
            if contains_bytes(&line, needle) {
                let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
                if entry.receipt.file_id == file_id {
                    return Ok(Some(entry));
                }
            }
        }
        Ok(None)
    }

    pub fn for_matching_lines(
        &self,
        needles: &[&str],
        mut visit: impl FnMut(&Entry),
    ) -> StorageResult<()> {
        if self.entry_count == 0 || needles.is_empty() {
            return Ok(());
        }
        let mut reader =
            BufReader::with_capacity(IO_BUF_BYTES, File::open(&self.path).map_err(io_error)?);
        let mut line = Vec::new();
        loop {
            line.clear();
            if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                break;
            }
            if needles
                .iter()
                .any(|needle| contains_bytes(&line, needle.as_bytes()))
            {
                let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
                visit(&entry);
            }
        }
        Ok(())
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
        let mut line = Vec::new();
        for (_, offset) in &self.index[start..end] {
            if let Some(entry) = read_entry_at(&mut reader, &mut line, u64::from(*offset))?
                && entry.receipt.sha256 == hash
            {
                visit(entry)?;
            }
        }
        if let Some(offset) = self.overflow_start {
            reader.seek(SeekFrom::Start(offset)).map_err(io_error)?;
            loop {
                line.clear();
                if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                    break;
                }
                let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
                if entry.receipt.sha256 == hash {
                    visit(entry)?;
                }
            }
        }
        Ok(())
    }

    pub fn for_hashes(
        &self,
        hashes: &[String],
        mut visit: impl FnMut(usize, Entry) -> StorageResult<()>,
    ) -> StorageResult<()> {
        let mut reader: Option<BufReader<File>> = None;
        let mut line = Vec::new();
        let mut wanted: Option<HashMap<&str, Vec<usize>>> = None;
        for (slot, hash) in hashes.iter().enumerate() {
            let key = hash_key(hash)?;
            let start = self.index.partition_point(|(item, _)| item < &key);
            let end = self.index.partition_point(|(item, _)| item <= &key);
            if start < end {
                let reader = match &mut reader {
                    Some(reader) => reader,
                    None => {
                        reader.insert(BufReader::new(File::open(&self.path).map_err(io_error)?))
                    }
                };
                for (_, offset) in &self.index[start..end] {
                    if let Some(entry) = read_entry_at(reader, &mut line, u64::from(*offset))?
                        && entry.receipt.sha256 == *hash
                    {
                        visit(slot, entry)?;
                    }
                }
            }
            if self.overflow_start.is_some() {
                wanted
                    .get_or_insert_with(HashMap::new)
                    .entry(hash.as_str())
                    .or_default()
                    .push(slot);
            }
        }
        if let (Some(offset), Some(wanted)) = (self.overflow_start, wanted) {
            let reader = match &mut reader {
                Some(reader) => reader,
                None => reader.insert(BufReader::with_capacity(
                    IO_BUF_BYTES,
                    File::open(&self.path).map_err(io_error)?,
                )),
            };
            reader.seek(SeekFrom::Start(offset)).map_err(io_error)?;
            loop {
                line.clear();
                if reader.read_until(b'\n', &mut line).map_err(io_error)? == 0 {
                    break;
                }
                let entry: Entry = serde_json::from_slice(&line).map_err(|_| ErrorCode::C6)?;
                if let Some(slots) = wanted.get(entry.receipt.sha256.as_str()) {
                    for (index, &slot) in slots.iter().enumerate() {
                        let item = if index + 1 == slots.len() {
                            visit(slot, entry)?;
                            break;
                        } else {
                            entry.clone()
                        };
                        visit(slot, item)?;
                    }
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
        self.entry_count += 1;
        if self.entry_count == 1 && self.file_ids.bits.is_empty() {
            self.file_ids = FileIdFilter::for_entries(3000);
            self.file_ids.insert(&entry.receipt.file_id);
        } else if self.file_ids.should_grow(self.entry_count) {
            self.rebuild_file_id_filter();
        } else {
            self.file_ids.insert(&entry.receipt.file_id);
        }
        Ok(true)
    }

    fn rebuild_file_id_filter(&mut self) {
        let mut next = FileIdFilter::for_entries(self.entry_count.saturating_mul(2));
        let Ok(file) = File::open(&self.path) else {
            self.file_ids.fill_all();
            return;
        };
        let mut reader = BufReader::with_capacity(IO_BUF_BYTES, file);
        let mut line = Vec::new();
        loop {
            line.clear();
            match reader.read_until(b'\n', &mut line) {
                Ok(0) => break,
                Ok(_) => {
                    let Ok(entry) = serde_json::from_slice::<EntryFileId>(&line) else {
                        self.file_ids.fill_all();
                        return;
                    };
                    next.insert(&entry.file_id);
                }
                Err(_) => {
                    self.file_ids.fill_all();
                    return;
                }
            }
        }
        self.file_ids = next;
    }
}

fn read_entry_at(
    reader: &mut BufReader<File>,
    line: &mut Vec<u8>,
    offset: u64,
) -> StorageResult<Option<Entry>> {
    reader.seek(SeekFrom::Start(offset)).map_err(io_error)?;
    line.clear();
    if reader.read_until(b'\n', line).map_err(io_error)? == 0 {
        return Ok(None);
    }
    serde_json::from_slice(line)
        .map(Some)
        .map_err(|_| ErrorCode::C6.into())
}

fn contains_bytes(haystack: &[u8], needle: &[u8]) -> bool {
    let Some(&first) = needle.first() else {
        return true;
    };
    let mut start = 0;
    while haystack.len().saturating_sub(start) >= needle.len() {
        let Some(pos) = haystack[start..].iter().position(|&byte| byte == first) else {
            return false;
        };
        let index = start + pos;
        if haystack[index..].starts_with(needle) {
            return true;
        }
        start = index + 1;
    }
    false
}

fn mix64(mut value: u64) -> u64 {
    value ^= value >> 30;
    value = value.wrapping_mul(0xbf58_476d_1ce4_e5b9);
    value ^= value >> 27;
    value = value.wrapping_mul(0x94d0_49bb_1331_11eb);
    value ^ (value >> 31)
}

fn file_id_hashes(value: &str) -> (u64, u64) {
    let mut first = 0xcbf2_9ce4_8422_2325u64;
    let mut second = 0x8422_2325_cbf2_9ce4u64;
    for &byte in value.as_bytes() {
        first = (first ^ u64::from(byte)).wrapping_mul(0x0100_0000_01b3);
        second = (second.rotate_left(7) ^ u64::from(byte)).wrapping_mul(0x9e37_79b1_85eb_ca87);
    }
    (mix64(first), mix64(second) | 1)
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
        assert!(
            journal
                .find_by_file_id(&extra.receipt.file_id)
                .unwrap()
                .is_some()
        );
        assert!(
            journal
                .find_by_file_id("00000000-0000-4000-8000-000000999999")
                .unwrap()
                .is_none()
        );
        let mut batched = Vec::new();
        journal
            .for_hashes(
                &[format!("{:064x}", 0), format!("{:064x}", 99_999)],
                |slot, entry| {
                    batched.push((slot, entry.receipt.file_id));
                    Ok(())
                },
            )
            .unwrap();
        assert_eq!(batched.len(), 3);
        drop(journal);
        std::fs::remove_file(path).unwrap();
        std::fs::remove_dir(root).unwrap();
    }
}
