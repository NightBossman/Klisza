use super::wide;
use crate::network_events::win32::Handle;
use std::{ffi::c_void, io, os::windows::ffi::OsStrExt, path::Path, ptr};

const RUN: &str = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
const HKCU: Handle = 0x80000001u32 as i32 as isize as Handle;

pub struct Autostart {
    subkey: String,
}
impl Default for Autostart {
    fn default() -> Self {
        Self { subkey: RUN.into() }
    }
}
impl Autostart {
    #[cfg(test)]
    pub(crate) fn testing(subkey: String) -> Self {
        Self { subkey }
    }
    pub fn enabled(&self, executable: &Path) -> io::Result<bool> {
        let key = wide(&self.subkey);
        let name = wide("Ciemnia");
        let mut size = 0u32;
        let result = unsafe {
            RegGetValueW(
                HKCU,
                key.as_ptr(),
                name.as_ptr(),
                2,
                ptr::null_mut(),
                ptr::null_mut(),
                &mut size,
            )
        };
        if result == 2 {
            return Ok(false);
        }
        check(result)?;
        if size > 65536 || !size.is_multiple_of(2) {
            return Err(io::ErrorKind::InvalidData.into());
        }
        let mut value = vec![0u16; size as usize / 2];
        check(unsafe {
            RegGetValueW(
                HKCU,
                key.as_ptr(),
                name.as_ptr(),
                2,
                ptr::null_mut(),
                value.as_mut_ptr().cast(),
                &mut size,
            )
        })?;
        let command = command(executable)?;
        Ok(value[..size as usize / 2] == command)
    }
    pub fn set(&self, executable: &Path, enabled: bool) -> io::Result<()> {
        let command = command(executable)?;
        let key_name = wide(&self.subkey);
        let name = wide("Ciemnia");
        let mut key = ptr::null_mut();
        check(unsafe {
            RegCreateKeyExW(
                HKCU,
                key_name.as_ptr(),
                0,
                ptr::null_mut(),
                0,
                2,
                ptr::null(),
                &mut key,
                ptr::null_mut(),
            )
        })?;
        let result = if enabled {
            unsafe {
                RegSetValueExW(
                    key,
                    name.as_ptr(),
                    0,
                    1,
                    command.as_ptr().cast(),
                    (command.len() * 2) as u32,
                )
            }
        } else {
            unsafe { RegDeleteValueW(key, name.as_ptr()) }
        };
        unsafe { RegCloseKey(key) };
        if !enabled && result == 2 {
            Ok(())
        } else {
            check(result)
        }
    }
}
fn command(path: &Path) -> io::Result<Vec<u16>> {
    if !path.is_absolute() || path.as_os_str().encode_wide().any(|c| c == 0 || c == 34) {
        return Err(io::ErrorKind::InvalidInput.into());
    }
    Ok(std::iter::once(34)
        .chain(path.as_os_str().encode_wide())
        .chain([34, 0])
        .collect())
}
fn check(result: i32) -> io::Result<()> {
    if result == 0 {
        Ok(())
    } else {
        Err(io::Error::from_raw_os_error(result))
    }
}

#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegGetValueW(
        key: Handle,
        subkey: *const u16,
        name: *const u16,
        flags: u32,
        kind: *mut u32,
        data: *mut c_void,
        size: *mut u32,
    ) -> i32;
    fn RegCreateKeyExW(
        key: Handle,
        subkey: *const u16,
        reserved: u32,
        class: *mut u16,
        options: u32,
        access: u32,
        security: *const c_void,
        result: *mut Handle,
        disposition: *mut u32,
    ) -> i32;
    fn RegSetValueExW(
        key: Handle,
        name: *const u16,
        reserved: u32,
        kind: u32,
        data: *const u8,
        size: u32,
    ) -> i32;
    fn RegDeleteValueW(key: Handle, name: *const u16) -> i32;
    fn RegCloseKey(key: Handle) -> i32;
}

#[cfg(test)]
mod tests {
    use super::*;
    #[link(name = "advapi32")]
    unsafe extern "system" {
        fn RegDeleteKeyW(key: Handle, subkey: *const u16) -> i32;
    }
    #[test]
    fn autostart_quotes_unicode_paths_and_removes_only_its_own_value() {
        let subkey = format!("Software\\CiemniaAutostartTest\\{}", std::process::id());
        let autostart = Autostart {
            subkey: subkey.clone(),
        };
        let path = Path::new("C:\\synthetic space\\📷\\ciemnia.exe");
        assert!(!autostart.enabled(path).unwrap());
        autostart.set(path, true).unwrap();
        assert!(autostart.enabled(path).unwrap());
        assert!(
            !autostart
                .enabled(Path::new("C:\\different\\ciemnia.exe"))
                .unwrap()
        );
        autostart.set(path, false).unwrap();
        assert!(!autostart.enabled(path).unwrap());
        autostart.set(path, false).unwrap();
        unsafe {
            RegDeleteKeyW(HKCU, wide(&subkey).as_ptr());
            RegDeleteKeyW(HKCU, wide("Software\\CiemniaAutostartTest").as_ptr());
        }
        assert!(command(Path::new("relative.exe")).is_err());
        assert!(command(Path::new("C:\\bad\"path")).is_err());
    }
}
