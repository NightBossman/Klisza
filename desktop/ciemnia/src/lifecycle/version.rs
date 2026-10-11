use crate::platform::wide;
use std::{ffi::c_void, io, os::windows::ffi::OsStrExt, path::Path, ptr};

#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub struct Version(pub [u16; 4]);
impl Version {
    pub fn current() -> Self {
        let mut parts = [0; 4];
        for (index, part) in env!("CARGO_PKG_VERSION").split('.').enumerate() {
            parts[index] = part.parse().expect("numeric release version");
        }
        Self(parts)
    }
    pub fn read(path: &Path) -> io::Result<Self> {
        let path: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
        let size = unsafe { GetFileVersionInfoSizeW(path.as_ptr(), ptr::null_mut()) };
        if size == 0 || size > 1024 * 1024 {
            return Err(io::Error::other("Invalid executable version resource"));
        }
        let mut bytes = vec![0u8; size as usize];
        if unsafe { GetFileVersionInfoW(path.as_ptr(), 0, size, bytes.as_mut_ptr().cast()) } == 0 {
            return Err(io::Error::last_os_error());
        }
        let mut raw = ptr::null_mut();
        let mut length = 0;
        if unsafe {
            VerQueryValueW(
                bytes.as_ptr().cast(),
                wide("\\").as_ptr(),
                &mut raw,
                &mut length,
            )
        } == 0
            || raw.is_null()
            || length < 52
        {
            return Err(io::ErrorKind::InvalidData.into());
        }
        let info = unsafe { std::slice::from_raw_parts(raw.cast::<u8>(), 52) };
        let word = |offset| u32::from_le_bytes(info[offset..offset + 4].try_into().unwrap());
        if word(0) != 0xfeef04bd {
            return Err(io::ErrorKind::InvalidData.into());
        }
        let (ms, ls) = (word(8), word(12));
        Ok(Self([
            (ms >> 16) as u16,
            ms as u16,
            (ls >> 16) as u16,
            ls as u16,
        ]))
    }
}
#[link(name = "version")]
unsafe extern "system" {
    fn GetFileVersionInfoSizeW(path: *const u16, handle: *mut u32) -> u32;
    fn GetFileVersionInfoW(path: *const u16, handle: u32, size: u32, data: *mut c_void) -> i32;
    fn VerQueryValueW(
        data: *const c_void,
        block: *const u16,
        value: *mut *mut c_void,
        length: *mut u32,
    ) -> i32;
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn native_resource_matches_current_package_version() {
        assert_eq!(
            Version::read(&std::env::current_exe().unwrap()).unwrap(),
            Version::current()
        );
    }
    #[test]
    fn versions_use_numeric_order_and_reject_non_executables() {
        assert!(Version([0, 10, 0, 0]) > Version([0, 9, 9, 0]));
        assert!(Version([1, 0, 0, 0]) > Version([0, 99, 0, 0]));
        assert!(
            Version::read(
                Path::new(env!("CARGO_MANIFEST_DIR"))
                    .join("Cargo.toml")
                    .as_path()
            )
            .is_err()
        );
    }
}
