use super::super::layout::same_folder;
use super::*;
use crate::file_guard::{is_internal_album_name, sanitize_album_name};

#[derive(Serialize, Deserialize)]
struct Rename {
    root: PathBuf,
    album_id: String,
    old: String,
    new: String,
    name: String,
}

impl DiskStorage {
    pub(super) fn rename_folder(
        &mut self,
        id: &str,
        request: RenameAlbumRequest,
    ) -> StorageResult<RenameAlbumResponse> {
        self.close_sessions()?;
        self.finish_rename()?;
        if !validation::uuid_v4(id) {
            return Err(ErrorCode::X1.into());
        }
        if self.layout != SubfolderLayout::ByAlbum {
            return Ok(RenameAlbumResponse::NotMapped);
        }
        let Some(old) = self.albums.mapped_folder(id).map(str::to_owned) else {
            return Ok(RenameAlbumResponse::NotMapped);
        };
        if is_internal_album_name(&request.new_name) {
            return Err(ErrorCode::C5.into());
        }
        let new = sanitize_album_name(&request.new_name);
        if old == new {
            self.albums
                .renamed(self.disk.as_ref(), id, &request.new_name, &new)?;
            return Ok(RenameAlbumResponse::Renamed {
                relative_folder: new,
            });
        }
        if self.albums.conflicts(id, &new)
            || fs::read_dir(&self.root).map_err(io_error)?.any(|entry| {
                entry.map_or(true, |entry| {
                    let name = entry.file_name().to_string_lossy().into_owned();
                    name != old && same_folder(&name, &new)
                })
            })
        {
            return Err(ErrorCode::C5.into());
        }
        reject_link(&self.root.join(&old))?;
        reject_link(&self.root.join(&new))?;
        if !self.root.join(&old).is_dir() {
            return Err(ErrorCode::C3.into());
        }
        atomic_json(
            self.disk.as_ref(),
            &self.data_root.join("album-rename.json"),
            &Rename {
                root: self.root.clone(),
                album_id: id.into(),
                old,
                new: new.clone(),
                name: request.new_name,
            },
        )?;
        self.finish_rename()?;
        Ok(RenameAlbumResponse::Renamed {
            relative_folder: new,
        })
    }

    pub(super) fn finish_rename(&mut self) -> StorageResult<()> {
        let path = self.data_root.join("album-rename.json");
        let Some(rename): Option<Rename> = read_json_or(&path, None)? else {
            return Ok(());
        };
        if !self.roots.contains(&rename.root)
            || !safe_segment(&rename.old)
            || !safe_segment(&rename.new)
            || sanitize_album_name(&rename.new) != rename.new
            || self.albums.conflicts(&rename.album_id, &rename.new)
            || !validation::uuid_v4(&rename.album_id)
        {
            return Err(ErrorCode::C6.into());
        }
        let old = rename.root.join(&rename.old);
        let new = rename.root.join(&rename.new);
        reject_link(&old)?;
        reject_link(&new)?;
        let old_exists = fs::read_dir(&rename.root)
            .map_err(io_error)?
            .any(|entry| entry.is_ok_and(|entry| entry.file_name() == rename.old.as_str()));
        if old_exists {
            if new.try_exists().map_err(io_error)? && !same_folder(&rename.old, &rename.new) {
                remove_if_exists(&path)?;
                return Err(ErrorCode::C5.into());
            }
            self.disk.move_file(&old, &new, false).map_err(|error| {
                if error.kind() == std::io::ErrorKind::AlreadyExists {
                    ErrorCode::C5.into()
                } else {
                    io_error(error)
                }
            })?;
        } else if !new.is_dir() {
            return Err(ErrorCode::C3.into());
        }
        self.journal.rewrite(self.disk.as_ref(), |entry| {
            if entry.save_root == rename.root {
                rename_path(&mut entry.receipt.relative_path, &rename);
            }
        })?;
        for entry in fs::read_dir(rename.root.join(".ciemnia/tmp")).map_err(io_error)? {
            let entry = entry.map_err(io_error)?;
            if entry
                .path()
                .extension()
                .is_some_and(|extension| extension == "json")
            {
                let mut metadata: Metadata =
                    read_json_or(&entry.path(), None)?.ok_or(ErrorCode::C6)?;
                if update_metadata(&mut metadata, &rename) {
                    atomic_json(self.disk.as_ref(), &entry.path(), &metadata)?;
                }
            }
        }
        for file in self
            .files
            .values_mut()
            .filter(|file| file.root == rename.root)
        {
            update_metadata(&mut file.metadata, &rename);
        }
        let old_folder = rename.root.join(&rename.old);
        let new_folder = rename.root.join(&rename.new);
        for summary in self.batch_summaries.values_mut() {
            if summary.common_folder.as_ref() == Some(&old_folder) {
                summary.common_folder = Some(new_folder.clone());
            }
        }
        self.albums.renamed(
            self.disk.as_ref(),
            &rename.album_id,
            &rename.name,
            &rename.new,
        )?;
        remove_if_exists(&path)
    }
}

fn rename_path(path: &mut String, rename: &Rename) -> bool {
    if let Some(suffix) = path.strip_prefix(&format!("{}/", rename.old)) {
        *path = format!("{}/{suffix}", rename.new);
        true
    } else {
        false
    }
}

fn update_metadata(metadata: &mut Metadata, rename: &Rename) -> bool {
    let mut changed = false;
    if metadata.folder == rename.old {
        metadata.folder = rename.new.clone();
        changed = true;
    }
    if let Some(receipt) = &mut metadata.publishing {
        changed |= rename_path(&mut receipt.relative_path, rename);
    }
    changed
}
