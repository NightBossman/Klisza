pub(super) use crate::network_events::win32::{
    CreateWindowExW, DefWindowProcW, DestroyWindow, GWLP_USERDATA, GetModuleHandleW,
    GetWindowLongPtrW, Handle, RegisterClassExW, SetWindowLongPtrW, WM_NCCREATE, WM_NCDESTROY,
    WindowClass,
};
use std::ffi::c_void;

pub(super) const WM_SETTINGCHANGE: u32 = 0x001a;
pub(super) const WM_DISPLAYCHANGE: u32 = 0x007e;
pub(super) const WM_DPICHANGED: u32 = 0x02e0;
pub(super) const WM_TRAY_UPDATE: u32 = 0x8001;
pub(super) const WM_TRAY_CALLBACK: u32 = 0x8002;
pub(super) const WM_NOTIFICATION_NEXT: u32 = 0x8004;
pub(super) const NIN_BALLOONHIDE: u32 = 0x0403;
pub(super) const NIN_BALLOONTIMEOUT: u32 = 0x0404;
pub(super) const NIN_BALLOONUSERCLICK: u32 = 0x0405;
pub(super) const NIM_ADD: u32 = 0;
pub(super) const NIM_MODIFY: u32 = 1;
pub(super) const NIM_DELETE: u32 = 2;
pub(super) const NIM_SETVERSION: u32 = 4;
pub(super) const NIF_INFO: u32 = 0x10;
pub(super) const NIF_GUID: u32 = 0x20;
pub(super) const TRAY_ID: u32 = 1;

#[repr(C)]
pub(super) struct NotifyIconData {
    pub size: u32,
    pub window: Handle,
    pub id: u32,
    pub flags: u32,
    pub callback_message: u32,
    pub icon: Handle,
    pub tip: [u16; 128],
    pub state: u32,
    pub state_mask: u32,
    pub info: [u16; 256],
    pub version: u32,
    pub info_title: [u16; 64],
    pub info_flags: u32,
    pub guid: [u8; 16],
    pub balloon_icon: Handle,
}

#[link(name = "user32")]
unsafe extern "system" {
    pub(super) fn SetTimer(
        window: Handle,
        id: usize,
        milliseconds: u32,
        callback: Option<unsafe extern "system" fn(Handle, u32, usize, u32)>,
    ) -> usize;
    pub(super) fn KillTimer(window: Handle, id: usize) -> i32;
    pub(super) fn GetDoubleClickTime() -> u32;
}

#[link(name = "shell32")]
unsafe extern "system" {
    pub(super) fn Shell_NotifyIconW(operation: u32, data: *const NotifyIconData) -> i32;
}

#[link(name = "user32")]
unsafe extern "system" {
    pub(super) fn RegisterWindowMessageW(name: *const u16) -> u32;
    pub(super) fn PostMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> i32;
    pub(super) fn LoadImageW(
        module: Handle,
        name: *const u16,
        kind: u32,
        width: i32,
        height: i32,
        flags: u32,
    ) -> Handle;
    pub(super) fn DestroyIcon(icon: Handle) -> i32;
    pub(super) fn FindWindowW(class: *const u16, title: *const u16) -> Handle;
    pub(super) fn GetDpiForWindow(window: Handle) -> u32;
    pub(super) fn GetDpiForSystem() -> u32;
    pub(super) fn GetSystemMetricsForDpi(index: i32, dpi: u32) -> i32;
}

#[link(name = "advapi32")]
unsafe extern "system" {
    pub(super) fn RegGetValueW(
        key: Handle,
        subkey: *const u16,
        value: *const u16,
        flags: u32,
        kind: *mut u32,
        data: *mut c_void,
        size: *mut u32,
    ) -> i32;
}
