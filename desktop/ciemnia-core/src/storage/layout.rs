use super::{
    DiskOps,
    platform::{atomic_json, ensure_folder, io_error, safe_segment, suffixed_name},
};
use crate::{
    file_guard::sanitize_album_name,
    protocol::*,
    server::{EventSink, ServerEvent, StorageResult},
};
use serde::{Deserialize, Serialize};
use std::{
    collections::BTreeMap,
    fs,
    path::{Path, PathBuf},
};

#[derive(Clone, Serialize, Deserialize)]
struct AlbumFolder {
    relative_folder: String,
    last_name: String,
}

pub struct AlbumFolders {
    path: PathBuf,
    albums: BTreeMap<String, AlbumFolder>,
}

impl AlbumFolders {
    pub(crate) fn mapped_folder(&self, id: &str) -> Option<&str> {
        self.albums
            .get(id)
            .map(|entry| entry.relative_folder.as_str())
    }

    pub(crate) fn conflicts(&self, id: &str, name: &str) -> bool {
        name.eq_ignore_ascii_case(".ciemnia")
            || self.albums.iter().any(|(other, entry)| {
                other != id && entry.relative_folder.to_lowercase() == name.to_lowercase()
            })
    }

    pub(crate) fn renamed(
        &mut self,
        disk: &dyn DiskOps,
        id: &str,
        name: &str,
        folder: &str,
    ) -> StorageResult<()> {
        let mut updated = self.albums.clone();
        let entry = updated.get_mut(id).ok_or(ErrorCode::C6)?;
        entry.last_name = name.into();
        entry.relative_folder = folder.into();
        atomic_json(disk, &self.path, &updated)?;
        self.albums = updated;
        Ok(())
    }

    pub fn open(data_root: &Path) -> StorageResult<Self> {
        let path = data_root.join("albums.json");
        let albums: BTreeMap<String, AlbumFolder> = match fs::read(&path) {
            Ok(bytes) => serde_json::from_slice(&bytes).map_err(|_| ErrorCode::C6)?,
            Err(error) if error.kind() == std::io::ErrorKind::NotFound => BTreeMap::new(),
            Err(error) => return Err(io_error(error)),
        };
        if albums.values().any(|entry| {
            !safe_segment(&entry.relative_folder)
                || entry.relative_folder.eq_ignore_ascii_case(".ciemnia")
        }) {
            return Err(ErrorCode::C6.into());
        }
        Ok(Self { path, albums })
    }

    pub fn folder(
        &mut self,
        disk: &dyn DiskOps,
        events: &dyn EventSink,
        root: &Path,
        layout: SubfolderLayout,
        request: &DeclareFileRequest,
    ) -> StorageResult<String> {
        let relative = match layout {
            SubfolderLayout::None => String::new(),
            SubfolderLayout::YearMonth | SubfolderLayout::YearMonthDay => {
                if !crate::server::validation::date(&request.taken_local_date) {
                    return Err(ErrorCode::X1.into());
                }
                let date = request.taken_local_date.replace('-', "/");
                if layout == SubfolderLayout::YearMonth {
                    date[..7].to_owned()
                } else {
                    date
                }
            }
            SubfolderLayout::ByAlbum => return self.album_folder(disk, events, root, request),
        };
        ensure_folder(root, &relative)?;
        Ok(relative)
    }

    fn album_folder(
        &mut self,
        disk: &dyn DiskOps,
        events: &dyn EventSink,
        root: &Path,
        request: &DeclareFileRequest,
    ) -> StorageResult<String> {
        let id = &request.album.album_id;
        let mut updated = self.albums.clone();
        let existed = updated.contains_key(id);
        let entry = updated.entry(id.clone()).or_insert_with(|| AlbumFolder {
            relative_folder: String::new(),
            last_name: String::new(),
        });
        if !existed {
            let name = sanitize_album_name(&request.album.name);
            let mut candidate = name.clone();
            let mut number = 1;
            while candidate.eq_ignore_ascii_case(".ciemnia")
                || root.join(&candidate).exists()
                || self
                    .albums
                    .values()
                    .any(|a| a.relative_folder.to_lowercase() == candidate.to_lowercase())
            {
                number += 1;
                candidate = suffixed_name(&name, number, false);
            }
            entry.relative_folder = candidate;
        }
        entry.last_name = request.album.name.clone();
        let relative = entry.relative_folder.clone();
        let missing = !root.join(&relative).exists();
        atomic_json(disk, &self.path, &updated)?;
        self.albums = updated;
        ensure_folder(root, &relative)?;
        if existed && missing {
            events.emit(ServerEvent::AlbumFolderRecreated {
                album_id: id.clone(),
            });
        }
        Ok(relative)
    }
}
