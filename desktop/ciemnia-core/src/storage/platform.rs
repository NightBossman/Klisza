use crate::{protocol::ErrorCode, server::StorageResult};
use serde::Serialize;
use std::{
    fs::{self, OpenOptions},
    io::{self, BufWriter, Write},
    path::Path,
};

pub trait DiskOps: Send {
    fn free_bytes(&self, root: &Path) -> io::Result<u64>;
    fn hide_directory(&self, path: &Path) -> io::Result<()>;
    fn move_file(&self, source: &Path, target: &Path, replace: bool) -> io::Result<()>;
    fn copy_file(&self, source: &Path, target: &Path) -> io::Result<()>;
    fn hard_link(&self, source: &Path, target: &Path) -> io::Result<()>;
    fn set_times(&self, path: &Path, mtime_ms: i64) -> io::Result<()>;
}

pub fn io_error(error: io::Error) -> crate::server::StorageError {
    #[cfg(windows)]
    match error.raw_os_error() {
        Some(2 | 3 | 15 | 21 | 53 | 55 | 67 | 1167) => return ErrorCode::C3.into(),
        Some(5 | 19) => return ErrorCode::C4.into(),
        Some(39 | 112) => return ErrorCode::C2.into(),
        _ => (),
    }
    let code = match error.kind() {
        io::ErrorKind::NotFound | io::ErrorKind::NotADirectory => ErrorCode::C3,
        io::ErrorKind::PermissionDenied => ErrorCode::C4,
        io::ErrorKind::StorageFull => ErrorCode::C2,
        _ => ErrorCode::C6,
    };
    code.into()
}

pub(crate) fn atomic_json<T: Serialize>(
    disk: &dyn DiskOps,
    path: &Path,
    value: &T,
) -> StorageResult<()> {
    let temporary = path.with_extension("json.new");
    reject_link(&temporary)?;
    let file = OpenOptions::new()
        .create(true)
        .truncate(true)
        .write(true)
        .open(&temporary)
        .map_err(io_error)?;
    let mut writer = BufWriter::new(file);
    serde_json::to_writer(&mut writer, value).map_err(|_| ErrorCode::C6)?;
    writer.flush().map_err(io_error)?;
    writer.get_ref().sync_all().map_err(io_error)?;
    drop(writer);
    disk.move_file(&temporary, path, true).map_err(io_error)
}

pub(crate) fn reject_link(path: &Path) -> StorageResult<()> {
    match fs::symlink_metadata(path) {
        Ok(metadata) => {
            let mut link = metadata.file_type().is_symlink();
            #[cfg(windows)]
            {
                use std::os::windows::fs::MetadataExt;
                link |= metadata.file_attributes() & 0x400 != 0;
            }
            #[cfg(not(windows))]
            let _ = &mut link;
            if link {
                return Err(ErrorCode::C4.into());
            }
            Ok(())
        }
        Err(error) if error.kind() == io::ErrorKind::NotFound => Ok(()),
        Err(error) => Err(io_error(error)),
    }
}

pub(crate) fn ensure_folder(root: &Path, relative: &str) -> StorageResult<()> {
    let mut path = root.to_path_buf();
    for segment in relative.split('/').filter(|s| !s.is_empty()) {
        if !safe_segment(segment) {
            return Err(ErrorCode::C4.into());
        }
        path.push(segment);
        reject_link(&path)?;
        match fs::create_dir(&path) {
            Ok(()) => (),
            Err(error) if error.kind() == io::ErrorKind::AlreadyExists && path.is_dir() => (),
            Err(error) => return Err(io_error(error)),
        }
    }
    Ok(())
}

pub(crate) fn create_album_dir(root: &Path, relative: &str) -> StorageResult<bool> {
    if !safe_segment(relative) {
        return Err(ErrorCode::C4.into());
    }
    match fs::create_dir(root.join(relative)) {
        Ok(()) => Ok(true),
        Err(error) if error.kind() == io::ErrorKind::AlreadyExists => Ok(false),
        Err(error) => Err(io_error(error)),
    }
}

pub(crate) fn safe_segment(segment: &str) -> bool {
    !segment.is_empty()
        && segment != "."
        && segment != ".."
        && !segment.contains(['/', '\\', ':', '\0'])
}

pub(crate) fn suffixed_name(name: &str, number: u32, file: bool) -> String {
    let (base, extension) = if file {
        name.rsplit_once('.').unwrap_or((name, ""))
    } else {
        (name, "")
    };
    let suffix = if extension.is_empty() {
        format!(" ({number})")
    } else {
        format!(" ({number}).{extension}")
    };
    let limit = (if file { 200usize } else { 100 }).saturating_sub(suffix.encode_utf16().count());
    let mut used = 0;
    let base: String = base
        .chars()
        .take_while(|ch| {
            used += ch.len_utf16();
            used <= limit
        })
        .collect();
    format!("{base}{suffix}")
}

/// Canonical roots carry the Windows verbatim prefix, which is noise for people reading the path.
pub(crate) fn display_path(path: &Path) -> String {
    let text = path.display().to_string();
    if let Some(share) = text.strip_prefix(r"\\?\UNC\") {
        return format!(r"\\{share}");
    }
    match text.strip_prefix(r"\\?\") {
        Some(rest)
            if rest.as_bytes().first().is_some_and(u8::is_ascii_alphabetic)
                && rest.as_bytes().get(1) == Some(&b':') =>
        {
            rest.to_owned()
        }
        _ => text,
    }
}

#[cfg(test)]
mod tests {
    use super::display_path;
    use std::path::Path;

    #[test]
    fn display_path_drops_only_the_verbatim_prefix() {
        for (raw, shown) in [
            (r"\\?\D:\Zdjęcia\Z telefonu", r"D:\Zdjęcia\Z telefonu"),
            (r"\\?\UNC\serwer\udział\Zdjęcia", r"\\serwer\udział\Zdjęcia"),
            (r"\\?\Volume{0b6c}\Zdjęcia", r"\\?\Volume{0b6c}\Zdjęcia"),
            (r"D:\Zdjęcia", r"D:\Zdjęcia"),
            (r"\\serwer\udział", r"\\serwer\udział"),
        ] {
            assert_eq!(display_path(Path::new(raw)), shown);
        }
    }
}
