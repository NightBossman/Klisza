use super::{
    DiskOps,
    platform::{
        atomic_json, create_album_dir, ensure_folder, io_error, reject_link, safe_segment,
        suffixed_name,
    },
};
use crate::{
    file_guard::sanitize_album_name,
    protocol::*,
    server::{EventSink, ServerEvent, StorageResult},
};
use serde::{Deserialize, Serialize};
use std::{
    collections::{BTreeMap, HashSet},
    fs,
    path::{Path, PathBuf},
};

const DATA_DIR: &str = ".ciemnia";
const MAX_SUFFIX: u32 = 10_000;

fn fold_char(character: char) -> char {
    let mut upper = character.to_uppercase();
    match (upper.next(), upper.next()) {
        (Some(single), None) => single,
        _ => character,
    }
}

pub(super) fn same_folder(left: &str, right: &str) -> bool {
    left.chars().map(fold_char).eq(right.chars().map(fold_char))
}

fn validate(albums: &BTreeMap<String, AlbumFolder>) -> StorageResult<()> {
    let mut seen = HashSet::with_capacity(albums.len());
    for entry in albums.values() {
        let folder = &entry.relative_folder;
        if !safe_segment(folder)
            || same_folder(folder, DATA_DIR)
            || !seen.insert(folder.chars().map(fold_char).collect::<String>())
        {
            return Err(ErrorCode::C6.into());
        }
    }
    Ok(())
}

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
        self.is_taken(name, Some(id))
    }

    fn is_taken(&self, name: &str, except: Option<&str>) -> bool {
        same_folder(name, DATA_DIR)
            || self.albums.iter().any(|(id, entry)| {
                except != Some(id.as_str()) && same_folder(&entry.relative_folder, name)
            })
    }

    pub(crate) fn renamed(
        &mut self,
        disk: &dyn DiskOps,
        id: &str,
        name: &str,
        folder: &str,
    ) -> StorageResult<()> {
        if !self.albums.contains_key(id) {
            return Err(ErrorCode::C6.into());
        }
        if !safe_segment(folder) || self.conflicts(id, folder) {
            return Err(ErrorCode::C5.into());
        }
        self.update_entry(disk, id, |entry| {
            entry.last_name = name.into();
            entry.relative_folder = folder.into();
        })
    }

    fn update_entry(
        &mut self,
        disk: &dyn DiskOps,
        id: &str,
        change: impl FnOnce(&mut AlbumFolder),
    ) -> StorageResult<()> {
        let entry = self.albums.get_mut(id).ok_or(ErrorCode::C6)?;
        let backup = entry.clone();
        change(entry);
        if let Err(error) = atomic_json(disk, &self.path, &self.albums) {
            *self.albums.get_mut(id).ok_or(ErrorCode::C6)? = backup;
            return Err(error);
        }
        Ok(())
    }

    pub fn open(data_root: &Path) -> StorageResult<Self> {
        let path = data_root.join("albums.json");
        let albums: BTreeMap<String, AlbumFolder> = match fs::read(&path) {
            Ok(bytes) => serde_json::from_slice(&bytes).map_err(|_| ErrorCode::C6)?,
            Err(error) if error.kind() == std::io::ErrorKind::NotFound => BTreeMap::new(),
            Err(error) => return Err(io_error(error)),
        };
        validate(&albums)?;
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
                let date = &request.taken_local_date;
                let length = if layout == SubfolderLayout::YearMonth {
                    7
                } else {
                    date.len()
                };
                date.get(..length).ok_or(ErrorCode::X1)?.replace('-', "/")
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
        let name = &request.album.name;
        if let Some(entry) = self.albums.get(id) {
            let relative = entry.relative_folder.clone();
            let name_changed = entry.last_name != *name;
            let path = root.join(&relative);
            reject_link(&path)?;
            let created = create_album_dir(root, &relative)?;
            if !created && !fs::metadata(&path).map_err(io_error)?.is_dir() {
                return Err(ErrorCode::C3.into());
            }
            if name_changed
                && let Err(error) =
                    self.update_entry(disk, id, |entry| entry.last_name = name.clone())
            {
                if created {
                    let _ = fs::remove_dir(&path);
                }
                return Err(error);
            }
            if created {
                events.emit(ServerEvent::AlbumFolderRecreated {
                    album_id: id.clone(),
                });
            }
            return Ok(relative);
        }

        let relative = self.claim_album_folder(root, &sanitize_album_name(name))?;
        self.albums.insert(
            id.clone(),
            AlbumFolder {
                relative_folder: relative.clone(),
                last_name: name.clone(),
            },
        );
        if let Err(error) = atomic_json(disk, &self.path, &self.albums) {
            self.albums.remove(id);
            // Only the empty directory reserved by this attempt may be removed.
            let _ = fs::remove_dir(root.join(&relative));
            return Err(error);
        }
        Ok(relative)
    }

    fn claim_album_folder(&self, root: &Path, base: &str) -> StorageResult<String> {
        for number in 1..=MAX_SUFFIX {
            let candidate = if number == 1 {
                base.to_owned()
            } else {
                suffixed_name(base, number, false)
            };
            if !self.is_taken(&candidate, None) && create_album_dir(root, &candidate)? {
                return Ok(candidate);
            }
        }
        Err(ErrorCode::C6.into())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io;

    struct UnusedDisk;
    impl DiskOps for UnusedDisk {
        fn free_bytes(&self, _: &Path) -> io::Result<u64> {
            unreachable!()
        }
        fn hide_directory(&self, _: &Path) -> io::Result<()> {
            unreachable!()
        }
        fn move_file(&self, _: &Path, _: &Path, _: bool) -> io::Result<()> {
            unreachable!()
        }
        fn copy_file(&self, _: &Path, _: &Path) -> io::Result<()> {
            unreachable!()
        }
        fn hard_link(&self, _: &Path, _: &Path) -> io::Result<()> {
            unreachable!()
        }
        fn set_times(&self, _: &Path, _: i64) -> io::Result<()> {
            unreachable!()
        }
    }

    #[test]
    fn folder_comparison_uses_single_character_uppercase_and_reserves_data_directory() {
        for (left, right, equal) in [
            ("Wakacje", "WAKACJE", true),
            ("Łódź", "ŁÓDŹ", true),
            ("οδος", "ΟΔΟΣ", true),
            ("οδος", "οδοσ", true),
            ("Straße", "STRASSE", false),
        ] {
            assert_eq!(same_folder(left, right), equal);
        }
        let albums = AlbumFolders {
            path: PathBuf::new(),
            albums: BTreeMap::new(),
        };
        for name in [".ciemnia", ".CIEMNIA", ".Ciemnia"] {
            assert!(albums.is_taken(name, None));
        }
    }

    #[test]
    fn failed_rename_restores_both_fields_and_unknown_id_writes_nothing() {
        let absent = std::env::temp_dir().join(format!(
            "ciemnia-absent-{}-{}",
            std::process::id(),
            std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap()
                .as_nanos()
        ));
        let mut albums = AlbumFolders {
            path: absent.join("albums.json"),
            albums: BTreeMap::from([(
                "a".into(),
                AlbumFolder {
                    relative_folder: "Old".into(),
                    last_name: "Original".into(),
                },
            )]),
        };
        assert_eq!(
            albums.renamed(&UnusedDisk, "a", "Changed", "New"),
            Err(ErrorCode::C3.into())
        );
        assert_eq!(albums.mapped_folder("a"), Some("Old"));
        assert_eq!(albums.albums["a"].last_name, "Original");
        assert_eq!(
            albums.renamed(&UnusedDisk, "missing", "Changed", "New"),
            Err(ErrorCode::C6.into())
        );
    }
}
