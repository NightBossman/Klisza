use super::win32::{GetModuleHandleW, Handle, RegGetValueW};
use crate::strings;
use std::{
    ffi::{OsStr, OsString, c_void},
    fs, io,
    os::windows::ffi::{OsStrExt, OsStringExt},
    path::{Path, PathBuf},
    ptr,
    sync::Mutex,
};

const HKCU: Handle = 0x80000001u32 as i32 as isize as Handle;
const SENDERS: &str = "Software\\Classes\\AppUserModelId";
const PREFIX: &str = "Microsoft.Explorer.Notification.";
const EXECUTABLE: &str = "CiemniaExecutable";
const ICON_FILE: &str = "ciemnia.png";
const PNG: &[u8] = b"\x89PNG\r\n\x1a\n";

static SLOTS: Mutex<u64> = Mutex::new(0);

/// Explorer refuses a second icon with the same GUID, so tray icons alive at the same
/// time in one process take separate slots. Slot 0 keeps the executable's GUID stable.
pub(super) struct Slot(u32);

impl Slot {
    pub(super) fn acquire() -> Option<Self> {
        let mut slots = SLOTS.lock().unwrap_or_else(|error| error.into_inner());
        let free = slots.trailing_ones();
        (free < 64).then(|| {
            *slots |= 1 << free;
            Self(free)
        })
    }

    pub(super) fn guid(&self, executable: &Path) -> [u8; 16] {
        icon_guid(executable, self.0)
    }
}

impl Drop for Slot {
    fn drop(&mut self) {
        *SLOTS.lock().unwrap_or_else(|error| error.into_inner()) &= !(1 << self.0);
    }
}

// Explorer binds an icon GUID to one executable path, so every path needs its own GUID.
pub(super) fn icon_guid(executable: &Path, slot: u32) -> [u8; 16] {
    let slot = (slot > 0).then(|| slot.to_le_bytes());
    let hash = executable
        .as_os_str()
        .encode_wide()
        .flat_map(u16::to_le_bytes)
        .chain(slot.into_iter().flatten())
        .fold(
            0x6c62_272e_07bb_0142_62b8_2175_6295_c58d_u128,
            |hash, byte| {
                (hash ^ u128::from(byte)).wrapping_mul(0x0000_0000_0100_0000_0000_0000_0000_013b)
            },
        );
    let mut guid = hash.to_le_bytes();
    guid[7] = (guid[7] & 0x0f) | 0x80;
    guid[8] = (guid[8] & 0x3f) | 0x80;
    guid
}

/// Explorer shows the balloons of an icon with this GUID as toasts from this application ID.
pub(crate) fn app_id(guid: &[u8; 16]) -> String {
    let hex = |bytes: &mut dyn Iterator<Item = &u8>| {
        bytes.map(|byte| format!("{byte:02X}")).collect::<String>()
    };
    format!(
        "{PREFIX}{{{}-{}-{}-{}-{}}}",
        hex(&mut guid[..4].iter().rev()),
        hex(&mut guid[4..6].iter().rev()),
        hex(&mut guid[6..8].iter().rev()),
        hex(&mut guid[8..10].iter()),
        hex(&mut guid[10..].iter()),
    )
}

pub struct NotificationSenders {
    root: String,
}

impl Default for NotificationSenders {
    fn default() -> Self {
        Self {
            root: SENDERS.into(),
        }
    }
}

impl NotificationSenders {
    #[cfg(test)]
    pub(crate) fn testing(root: String) -> Self {
        Self { root }
    }

    /// A toast takes its header from this entry when Explorer no longer knows the icon,
    /// e.g. after the process that showed the balloon has exited.
    pub fn register(
        &self,
        guid: [u8; 16],
        executable: &Path,
        icon: Option<&Path>,
    ) -> io::Result<()> {
        self.remove_where(|registered| !registered.exists())?;
        let key = Key::create(&format!("{}\\{}", self.root, app_id(&guid)))?;
        key.set(EXECUTABLE, executable.as_os_str())?;
        key.set("DisplayName", OsStr::new(strings::APP_TITLE))?;
        match icon {
            Some(icon) => key.set("IconUri", icon.as_os_str()),
            None => key.delete("IconUri"),
        }
    }

    pub fn unregister(&self, executable: &Path) -> io::Result<()> {
        let executable = lowercase(executable);
        self.remove_where(|registered| lowercase(registered) == executable || !registered.exists())
    }

    fn remove_where(&self, remove: impl Fn(&Path) -> bool) -> io::Result<()> {
        let Some(root) = Key::open(&self.root)? else {
            return Ok(());
        };
        let mut stale = Vec::new();
        for name in root.subkeys()? {
            if name.to_string_lossy().starts_with(PREFIX)
                && let Some(path) = root.value(&name, EXECUTABLE)?
                && remove(Path::new(&path))
            {
                stale.push(name);
            }
        }
        stale.iter().try_for_each(|name| root.delete_subkey(name))
    }
}

/// Toast headers load IconUri as an image file. The application icon already holds
/// PNG frames, so one is written out unchanged.
pub fn write_notification_icon(directory: &Path) -> io::Result<PathBuf> {
    let png = application_png(64)?;
    let path = directory.join(ICON_FILE);
    if fs::read(&path).ok().as_deref() != Some(png) {
        fs::write(&path, png)?;
    }
    Ok(path)
}

fn application_png(size: i32) -> io::Result<&'static [u8]> {
    let module = unsafe { GetModuleHandleW(ptr::null()) };
    let group = resource(module, 1, 14)?;
    let id = unsafe { LookupIconIdFromDirectoryEx(group.as_ptr(), 1, size, size, 0) };
    let id = u16::try_from(id)
        .ok()
        .filter(|id| *id != 0)
        .ok_or_else(io::Error::last_os_error)?;
    let png = resource(module, id, 3)?;
    if png.starts_with(PNG) {
        Ok(png)
    } else {
        Err(io::ErrorKind::InvalidData.into())
    }
}

fn resource(module: Handle, id: u16, kind: u16) -> io::Result<&'static [u8]> {
    let info = unsafe {
        FindResourceW(
            module,
            usize::from(id) as *const u16,
            usize::from(kind) as *const u16,
        )
    };
    if info.is_null() {
        return Err(io::Error::last_os_error());
    }
    let size = unsafe { SizeofResource(module, info) } as usize;
    let data = unsafe { LockResource(LoadResource(module, info)) };
    if data.is_null() || size == 0 {
        return Err(io::Error::last_os_error());
    }
    Ok(unsafe { std::slice::from_raw_parts(data.cast::<u8>(), size) })
}

fn lowercase(path: &Path) -> String {
    path.to_string_lossy().to_lowercase()
}

fn terminated(value: &OsStr) -> Vec<u16> {
    value.encode_wide().chain(Some(0)).collect()
}

fn check(result: i32) -> io::Result<()> {
    if result == 0 {
        Ok(())
    } else {
        Err(io::Error::from_raw_os_error(result))
    }
}

struct Key(Handle);

impl Drop for Key {
    fn drop(&mut self) {
        unsafe { RegCloseKey(self.0) };
    }
}

impl Key {
    fn create(path: &str) -> io::Result<Self> {
        let mut key = ptr::null_mut();
        check(unsafe {
            RegCreateKeyExW(
                HKCU,
                terminated(OsStr::new(path)).as_ptr(),
                0,
                ptr::null_mut(),
                0,
                0x20006,
                ptr::null(),
                &mut key,
                ptr::null_mut(),
            )
        })?;
        Ok(Self(key))
    }

    fn open(path: &str) -> io::Result<Option<Self>> {
        let mut key = ptr::null_mut();
        let path = terminated(OsStr::new(path));
        match unsafe { RegOpenKeyExW(HKCU, path.as_ptr(), 0, 0x20019, &mut key) } {
            2 => Ok(None),
            result => check(result).map(|()| Some(Self(key))),
        }
    }

    fn set(&self, name: &str, value: &OsStr) -> io::Result<()> {
        let data = terminated(value);
        check(unsafe {
            RegSetValueExW(
                self.0,
                terminated(OsStr::new(name)).as_ptr(),
                0,
                1,
                data.as_ptr().cast(),
                (data.len() * 2) as u32,
            )
        })
    }

    fn delete(&self, name: &str) -> io::Result<()> {
        match unsafe { RegDeleteValueW(self.0, terminated(OsStr::new(name)).as_ptr()) } {
            2 => Ok(()),
            result => check(result),
        }
    }

    fn subkeys(&self) -> io::Result<Vec<OsString>> {
        let mut names = Vec::new();
        for index in 0..u32::MAX {
            let mut name = [0u16; 256];
            let mut length = name.len() as u32;
            let result = unsafe {
                RegEnumKeyExW(
                    self.0,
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
            check(result)?;
            names.push(OsString::from_wide(&name[..length as usize]));
        }
        Ok(names)
    }

    fn value(&self, subkey: &OsStr, name: &str) -> io::Result<Option<OsString>> {
        let mut data = vec![0u16; 32768];
        let mut size = (data.len() * 2) as u32;
        let result = unsafe {
            RegGetValueW(
                self.0,
                terminated(subkey).as_ptr(),
                terminated(OsStr::new(name)).as_ptr(),
                2,
                ptr::null_mut(),
                data.as_mut_ptr().cast(),
                &mut size,
            )
        };
        if result == 2 {
            return Ok(None);
        }
        check(result)?;
        let length = (size as usize / 2).saturating_sub(1);
        Ok(Some(OsString::from_wide(&data[..length])))
    }

    fn delete_subkey(&self, name: &OsStr) -> io::Result<()> {
        match unsafe { RegDeleteKeyW(self.0, terminated(name).as_ptr()) } {
            2 => Ok(()),
            result => check(result),
        }
    }
}

#[link(name = "kernel32")]
unsafe extern "system" {
    fn FindResourceW(module: Handle, name: *const u16, kind: *const u16) -> Handle;
    fn LoadResource(module: Handle, info: Handle) -> Handle;
    fn LockResource(data: Handle) -> *mut c_void;
    fn SizeofResource(module: Handle, info: Handle) -> u32;
}

#[link(name = "user32")]
unsafe extern "system" {
    fn LookupIconIdFromDirectoryEx(
        directory: *const u8,
        icon: i32,
        width: i32,
        height: i32,
        flags: u32,
    ) -> i32;
}

#[link(name = "advapi32")]
unsafe extern "system" {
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
    fn RegOpenKeyExW(
        key: Handle,
        subkey: *const u16,
        options: u32,
        access: u32,
        result: *mut Handle,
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
    fn RegEnumKeyExW(
        key: Handle,
        index: u32,
        name: *mut u16,
        length: *mut u32,
        reserved: *mut u32,
        class: *mut u16,
        class_length: *mut u32,
        modified: *mut c_void,
    ) -> i32;
    fn RegDeleteKeyW(key: Handle, subkey: *const u16) -> i32;
    fn RegCloseKey(key: Handle) -> i32;
}

#[cfg(test)]
mod tests;
