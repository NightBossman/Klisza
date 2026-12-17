use ciemnia_core::storage::DiskOps;
use std::{
    ffi::c_void,
    fs::{self, File},
    io,
    os::windows::{ffi::OsStrExt, fs::OpenOptionsExt, io::AsRawHandle},
    path::Path,
    thread,
    time::Duration,
};

#[repr(C)]
struct FileTime {
    low: u32,
    high: u32,
}

#[link(name = "kernel32")]
unsafe extern "system" {
    fn GetDiskFreeSpaceExW(
        path: *const u16,
        available: *mut u64,
        total: *mut u64,
        free: *mut u64,
    ) -> i32;
    fn GetFileAttributesW(path: *const u16) -> u32;
    fn SetFileAttributesW(path: *const u16, attributes: u32) -> i32;
    fn MoveFileExW(source: *const u16, target: *const u16, flags: u32) -> i32;
    fn CopyFileExW(
        source: *const u16,
        target: *const u16,
        progress: *const c_void,
        data: *mut c_void,
        cancel: *mut i32,
        flags: u32,
    ) -> i32;
    fn CreateHardLinkW(target: *const u16, source: *const u16, security: *const c_void) -> i32;
    fn SetFileTime(
        file: *mut c_void,
        created: *const FileTime,
        accessed: *const FileTime,
        modified: *const FileTime,
    ) -> i32;
}

fn wide(path: &Path) -> io::Result<Vec<u16>> {
    let value: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
    if value[..value.len() - 1].contains(&0) {
        return Err(io::Error::from(io::ErrorKind::InvalidInput));
    }
    Ok(value)
}

fn checked(result: i32) -> io::Result<()> {
    if result == 0 {
        Err(io::Error::last_os_error())
    } else {
        Ok(())
    }
}

pub struct WindowsDisk;

impl DiskOps for WindowsDisk {
    fn free_bytes(&self, root: &Path) -> io::Result<u64> {
        let path = wide(root)?;
        let mut available = 0;
        // The buffers stay alive for this synchronous Win32 call.
        checked(unsafe {
            GetDiskFreeSpaceExW(
                path.as_ptr(),
                &mut available,
                std::ptr::null_mut(),
                std::ptr::null_mut(),
            )
        })?;
        Ok(available)
    }
    fn hide_directory(&self, path: &Path) -> io::Result<()> {
        let path = wide(path)?;
        let attributes = unsafe { GetFileAttributesW(path.as_ptr()) };
        if attributes == u32::MAX {
            return Err(io::Error::last_os_error());
        }
        checked(unsafe { SetFileAttributesW(path.as_ptr(), attributes | 2) })
    }
    fn move_file(&self, source: &Path, target: &Path, replace: bool) -> io::Result<()> {
        let (source, target) = (wide(source)?, wide(target)?);
        let flags = 8 | u32::from(replace);
        for delay in [10u64, 25, 50] {
            match checked(unsafe { MoveFileExW(source.as_ptr(), target.as_ptr(), flags) }) {
                Err(error) if matches!(error.raw_os_error(), Some(32 | 33)) => {
                    // Brief sharing/lock retries absorb transient antivirus or indexer scans.
                    thread::sleep(Duration::from_millis(delay));
                }
                result => return result,
            }
        }
        checked(unsafe { MoveFileExW(source.as_ptr(), target.as_ptr(), flags) })
    }
    fn copy_file(&self, source: &Path, target: &Path) -> io::Result<()> {
        let (source, target) = (wide(source)?, wide(target)?);
        checked(unsafe {
            CopyFileExW(
                source.as_ptr(),
                target.as_ptr(),
                std::ptr::null(),
                std::ptr::null_mut(),
                std::ptr::null_mut(),
                1,
            )
        })
    }
    fn hard_link(&self, source: &Path, target: &Path) -> io::Result<()> {
        let (source_wide, target_wide) = (wide(source)?, wide(target)?);
        let result = checked(unsafe {
            CreateHardLinkW(target_wide.as_ptr(), source_wide.as_ptr(), std::ptr::null())
        });
        copy_across_volumes(result, || self.copy_file(source, target))
    }
    fn set_times(&self, path: &Path, mtime_ms: i64) -> io::Result<()> {
        let ticks = (i128::from(mtime_ms) + 11_644_473_600_000) * 10_000;
        let ticks =
            u64::try_from(ticks).map_err(|_| io::Error::from(io::ErrorKind::InvalidInput))?;
        let time = FileTime {
            low: ticks as u32,
            high: (ticks >> 32) as u32,
        };
        // FILE_WRITE_ATTRIBUTES avoids blocking concurrent read-only scanners and extra flushes.
        const FILE_WRITE_ATTRIBUTES: u32 = 0x100;
        let file: File = fs::OpenOptions::new()
            .access_mode(FILE_WRITE_ATTRIBUTES)
            .open(path)?;
        checked(unsafe { SetFileTime(file.as_raw_handle(), &time, std::ptr::null(), &time) })
    }
}

fn copy_across_volumes(
    result: io::Result<()>,
    copy: impl FnOnce() -> io::Result<()>,
) -> io::Result<()> {
    match result {
        Err(error) if error.raw_os_error() == Some(17) => copy(),
        other => other,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cross_volume_link_uses_copy_but_other_failures_are_preserved() {
        let mut copied = false;
        copy_across_volumes(Err(io::Error::from_raw_os_error(17)), || {
            copied = true;
            Ok(())
        })
        .unwrap();
        assert!(copied);
        let result = copy_across_volumes(Err(io::Error::from_raw_os_error(5)), || {
            panic!("must not hide access denial")
        });
        assert_eq!(result.unwrap_err().raw_os_error(), Some(5));
    }
}
