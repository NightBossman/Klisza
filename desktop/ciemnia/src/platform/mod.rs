mod about_window;
mod autostart;
mod folder;
use crate::{network_events::win32::Handle, strings};
pub use about_window::AboutWindow;
pub use autostart::Autostart;
pub use folder::{Apartment, choose_folder};
use std::{ffi::c_void, io, os::windows::ffi::OsStrExt, path::Path, ptr};

pub(crate) fn wide(text: &str) -> Vec<u16> {
    text.encode_utf16().chain(Some(0)).collect()
}

pub fn message(window: usize, text: &str, flags: u32) -> bool {
    let text = wide(&text.replace("\\n", "\n"));
    let title = wide(strings::APP_TITLE);
    unsafe { MessageBoxW(window as Handle, text.as_ptr(), title.as_ptr(), flags) == 6 }
}
pub fn open_path(window: usize, path: &Path) -> io::Result<()> {
    let path: Vec<u16> = path.as_os_str().encode_wide().chain(Some(0)).collect();
    let result = unsafe {
        ShellExecuteW(
            window as Handle,
            ptr::null(),
            path.as_ptr(),
            ptr::null(),
            ptr::null(),
            1,
        )
    } as isize;
    if result <= 32 {
        Err(io::Error::other("Windows could not open the path"))
    } else {
        Ok(())
    }
}

pub fn open_folder(window: usize, path: &Path) -> io::Result<()> {
    if !std::fs::metadata(path)?.is_dir() {
        return Err(io::Error::other("Notification target is not a folder"));
    }
    let display = path.to_string_lossy();
    let path = if let Some(unc) = display.strip_prefix("\\\\?\\UNC\\") {
        std::path::PathBuf::from(format!("\\\\{unc}"))
    } else if let Some(drive) = display.strip_prefix("\\\\?\\") {
        std::path::PathBuf::from(drive)
    } else {
        path.to_path_buf()
    };
    open_path(window, &path)
}

#[repr(C)]
#[derive(Default)]
pub struct Message {
    pub window: *mut c_void,
    pub message: u32,
    pub wparam: usize,
    pub lparam: isize,
    pub time: u32,
    pub point: [i32; 2],
    pub private: u32,
}

pub fn next_message() -> io::Result<bool> {
    next_message_with(|_| false)
}
pub fn next_message_with(mut filter: impl FnMut(&Message) -> bool) -> io::Result<bool> {
    let mut message = Message::default();
    match unsafe { GetMessageW(&mut message, ptr::null_mut(), 0, 0) } {
        -1 => Err(io::Error::last_os_error()),
        0 => Ok(false),
        _ => {
            if filter(&message) {
                return Ok(true);
            }
            unsafe {
                TranslateMessage(&message);
                DispatchMessageW(&message);
            }
            Ok(true)
        }
    }
}

pub(crate) fn wake(window: usize) {
    if window != 0 {
        unsafe { PostMessageW(window as Handle, 0x8003, 0, 0) };
    }
}

#[link(name = "user32")]
unsafe extern "system" {
    fn MessageBoxW(window: Handle, text: *const u16, title: *const u16, flags: u32) -> i32;
    pub(crate) fn PostMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> i32;
    fn GetMessageW(message: *mut Message, window: Handle, minimum: u32, maximum: u32) -> i32;
    fn TranslateMessage(message: *const Message) -> i32;
    fn DispatchMessageW(message: *const Message) -> isize;
}
#[link(name = "shell32")]
unsafe extern "system" {
    fn ShellExecuteW(
        window: Handle,
        operation: *const u16,
        file: *const u16,
        parameters: *const u16,
        directory: *const u16,
        show: i32,
    ) -> Handle;
}
