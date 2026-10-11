use std::{
    ffi::{OsString, c_void},
    io,
    os::windows::ffi::{OsStrExt, OsStringExt},
    path::{Path, PathBuf},
    ptr,
};

#[repr(C)]
struct Guid {
    first: u32,
    second: u16,
    third: u16,
    last: [u8; 8],
}

const PICTURES: Guid = Guid {
    first: 0x33e28130,
    second: 0x4e1e,
    third: 0x4676,
    last: [0x83, 0x5a, 0x98, 0x39, 0x5c, 0x3b, 0xc3, 0xbb],
};
const LOCAL: Guid = Guid {
    first: 0xf1b32785,
    second: 0x6fba,
    third: 0x4fcf,
    last: [0x9d, 0x55, 0x7b, 0x8e, 0x7f, 0x15, 0x70, 0x91],
};
const ROAMING: Guid = Guid {
    first: 0x3eb685db,
    second: 0x65f9,
    third: 0x4cf6,
    last: [0xa0, 0x3a, 0xe3, 0xef, 0x65, 0x72, 0x9f, 0x3d],
};
const ONEDRIVE: Guid = Guid {
    first: 0xa52bba46,
    second: 0xe9e1,
    third: 0x435f,
    last: [0xb3, 0xd9, 0x28, 0xda, 0xa6, 0x48, 0xc0, 0xf6],
};

#[link(name = "shell32")]
unsafe extern "system" {
    fn SHGetKnownFolderPath(
        folder: *const Guid,
        flags: u32,
        token: *mut c_void,
        path: *mut *mut u16,
    ) -> i32;
}
#[link(name = "ole32")]
unsafe extern "system" {
    fn CoTaskMemFree(memory: *mut c_void);
}
#[link(name = "kernel32")]
unsafe extern "system" {
    fn CompareStringOrdinal(
        first: *const u16,
        first_len: i32,
        second: *const u16,
        second_len: i32,
        ignore_case: i32,
    ) -> i32;
}
#[link(name = "advapi32")]
unsafe extern "system" {
    fn RegOpenKeyExW(
        key: *mut c_void,
        subkey: *const u16,
        options: u32,
        access: u32,
        result: *mut *mut c_void,
    ) -> i32;
    fn RegEnumKeyExW(
        key: *mut c_void,
        index: u32,
        name: *mut u16,
        length: *mut u32,
        reserved: *mut u32,
        class: *mut u16,
        class_length: *mut u32,
        modified: *mut c_void,
    ) -> i32;
    fn RegGetValueW(
        key: *mut c_void,
        subkey: *const u16,
        value: *const u16,
        flags: u32,
        kind: *mut u32,
        data: *mut c_void,
        size: *mut u32,
    ) -> i32;
    fn RegCloseKey(key: *mut c_void) -> i32;
}

#[derive(Clone)]
pub struct AppPaths {
    pub install_root: PathBuf,
    pub data_root: PathBuf,
    pub pictures_root: PathBuf,
    pub one_drive_roots: Vec<PathBuf>,
}

impl AppPaths {
    pub fn resolve() -> io::Result<Self> {
        let mut one_drive_roots = account_roots();
        if let Ok(root) = known_folder(&ONEDRIVE) {
            one_drive_roots.push(root);
        }
        for name in ["OneDrive", "OneDriveConsumer", "OneDriveCommercial"] {
            if let Some(root) = std::env::var_os(name).filter(|value| !value.is_empty()) {
                one_drive_roots.push(root.into());
            }
        }
        Ok(Self {
            install_root: known_folder(&LOCAL)?.join("Ciemnia"),
            data_root: known_folder(&ROAMING)?.join("Ciemnia"),
            pictures_root: known_folder(&PICTURES)?,
            one_drive_roots,
        })
    }

    pub fn is_onedrive(&self, path: &Path) -> bool {
        self.one_drive_roots
            .iter()
            .any(|root| super::is_within(path, root))
    }
}

fn known_folder(folder: &Guid) -> io::Result<PathBuf> {
    let mut raw = ptr::null_mut();
    // DONT_VERIFY reads redirection without creating a folder or requiring it online.
    let result = unsafe { SHGetKnownFolderPath(folder, 0x4000, ptr::null_mut(), &mut raw) };
    if result < 0 {
        return Err(io::Error::from_raw_os_error(result));
    }
    if raw.is_null() {
        return Err(io::ErrorKind::InvalidData.into());
    }
    let mut length = 0;
    // The shell returns a null-terminated allocation; its API requires CoTaskMemFree.
    let path = unsafe {
        while *raw.add(length) != 0 {
            length += 1;
        }
        let path = OsString::from_wide(std::slice::from_raw_parts(raw, length));
        CoTaskMemFree(raw.cast());
        PathBuf::from(path)
    };
    if !path.is_absolute() {
        return Err(io::ErrorKind::InvalidData.into());
    }
    Ok(path)
}

pub(crate) fn same_path(first: &Path, second: &Path) -> bool {
    let first: PathBuf = first.components().collect();
    let second: PathBuf = second.components().collect();
    let normalized = |path: &Path| {
        path.as_os_str()
            .encode_wide()
            .map(|unit| {
                if unit == u16::from(b'/') {
                    u16::from(b'\\')
                } else {
                    unit
                }
            })
            .collect::<Vec<_>>()
    };
    let first = normalized(&first);
    let second = normalized(&second);
    let (Ok(first_len), Ok(second_len)) = (i32::try_from(first.len()), i32::try_from(second.len()))
    else {
        return false;
    };
    unsafe { CompareStringOrdinal(first.as_ptr(), first_len, second.as_ptr(), second_len, 1) == 2 }
}

fn wide(value: &str) -> Vec<u16> {
    value.encode_utf16().chain(Some(0)).collect()
}

struct RegistryKey(*mut c_void);
impl Drop for RegistryKey {
    fn drop(&mut self) {
        unsafe {
            RegCloseKey(self.0);
        }
    }
}

fn account_roots() -> Vec<PathBuf> {
    let mut roots = Vec::new();
    let mut key = ptr::null_mut();
    let accounts = wide("Software\\Microsoft\\OneDrive\\Accounts");
    let current_user = 0x80000001u32 as i32 as isize as *mut c_void;
    if unsafe { RegOpenKeyExW(current_user, accounts.as_ptr(), 0, 0x20019, &mut key) } != 0 {
        return roots;
    }
    let key = RegistryKey(key);
    let value = wide("UserFolder");
    for index in 0..64 {
        let mut name = [0u16; 256];
        let mut length = name.len() as u32;
        let result = unsafe {
            RegEnumKeyExW(
                key.0,
                index,
                name.as_mut_ptr(),
                &mut length,
                ptr::null_mut(),
                ptr::null_mut(),
                ptr::null_mut(),
                ptr::null_mut(),
            )
        };
        if result == 259 {
            break;
        }
        if result != 0 {
            continue;
        }
        let mut data = vec![0u16; 32768];
        let mut size = (data.len() * 2) as u32;
        let result = unsafe {
            RegGetValueW(
                key.0,
                name.as_ptr(),
                value.as_ptr(),
                2,
                ptr::null_mut(),
                data.as_mut_ptr().cast(),
                &mut size,
            )
        };
        if result != 0 || size < 2 || size as usize > data.len() * 2 || !size.is_multiple_of(2) {
            continue;
        }
        let end = data[..size as usize / 2]
            .iter()
            .position(|value| *value == 0)
            .unwrap_or(size as usize / 2);
        let root = PathBuf::from(OsString::from_wide(&data[..end]));
        if root.is_absolute() {
            roots.push(root);
        }
    }
    roots
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn resolved_known_folders_are_absolute_without_exposing_the_paths() {
        for folder in [&PICTURES, &LOCAL, &ROAMING] {
            assert!(known_folder(folder).unwrap().is_absolute());
        }
        let paths = AppPaths::resolve().unwrap();
        assert!(paths.install_root.ends_with("Ciemnia"));
        assert!(paths.data_root.ends_with("Ciemnia"));
    }
}
