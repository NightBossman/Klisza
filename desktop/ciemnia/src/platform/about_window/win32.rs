pub(super) use crate::network_events::win32::*;
use std::ffi::c_void;

#[repr(C)]
#[derive(Default)]
pub struct Paint {
    pub dc: Handle,
    pub erase: i32,
    pub rect: [i32; 4],
    pub restore: i32,
    pub update: i32,
    pub reserved: [u8; 32],
}
#[repr(C)]
#[derive(Default)]
pub struct MonitorInfo {
    pub size: u32,
    pub monitor: [i32; 4],
    pub work: [i32; 4],
    pub flags: u32,
}
#[repr(C)]
#[derive(Clone, Copy)]
pub struct Range {
    pub start: i32,
    pub end: i32,
}
#[repr(C)]
#[derive(Clone, Copy)]
pub struct NotificationHeader {
    pub window: Handle,
    pub id: usize,
    pub code: u32,
}
#[repr(C, packed(4))]
#[derive(Clone, Copy)]
pub struct LinkNotification {
    pub header: NotificationHeader,
    pub message: u32,
    pub wparam: usize,
    pub lparam: isize,
    pub range: Range,
}
#[repr(C, packed(4))]
pub struct EditStream {
    pub cookie: usize,
    pub error: u32,
    pub callback: unsafe extern "system" fn(usize, *mut u8, i32, *mut i32) -> u32,
}
#[repr(C)]
#[derive(Default)]
pub struct CharacterFormat {
    pub size: u32,
    pub mask: u32,
    pub effects: u32,
    pub height: i32,
    pub offset: i32,
    pub color: u32,
    pub charset: u8,
    pub pitch: u8,
    pub face: [u16; 32],
}

#[link(name = "kernel32")]
unsafe extern "system" {
    pub fn LoadLibraryExW(name: *const u16, file: Handle, flags: u32) -> Handle;
    pub fn FreeLibrary(module: Handle) -> i32;
}
#[link(name = "user32")]
unsafe extern "system" {
    pub fn GetClientRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    pub fn ShowWindow(window: Handle, command: i32) -> i32;
    pub fn SetForegroundWindow(window: Handle) -> i32;
    pub fn SetFocus(window: Handle) -> Handle;
    pub fn MoveWindow(window: Handle, x: i32, y: i32, width: i32, height: i32, repaint: i32)
    -> i32;
    pub fn SetWindowPos(
        window: Handle,
        after: Handle,
        x: i32,
        y: i32,
        width: i32,
        height: i32,
        flags: u32,
    ) -> i32;
    pub fn SendMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
    pub fn GetDpiForWindow(window: Handle) -> u32;
    pub fn AdjustWindowRectExForDpi(
        rect: *mut [i32; 4],
        style: u32,
        menu: i32,
        ex: u32,
        dpi: u32,
    ) -> i32;
    pub fn MonitorFromWindow(window: Handle, flags: u32) -> Handle;
    pub fn GetMonitorInfoW(monitor: Handle, info: *mut MonitorInfo) -> i32;
    pub fn LoadCursorW(instance: Handle, name: *const u16) -> Handle;
    pub fn LoadImageW(
        instance: Handle,
        name: *const u16,
        kind: u32,
        width: i32,
        height: i32,
        flags: u32,
    ) -> Handle;
    pub fn DestroyIcon(icon: Handle) -> i32;
    pub fn InvalidateRect(window: Handle, rect: *const [i32; 4], erase: i32) -> i32;
    pub fn BeginPaint(window: Handle, paint: *mut Paint) -> Handle;
    pub fn EndPaint(window: Handle, paint: *const Paint) -> i32;
    pub fn FillRect(dc: Handle, rect: *const [i32; 4], brush: Handle) -> i32;
    pub fn DrawIconEx(
        dc: Handle,
        x: i32,
        y: i32,
        icon: Handle,
        width: i32,
        height: i32,
        step: u32,
        brush: Handle,
        flags: u32,
    ) -> i32;
    pub fn IsChild(parent: Handle, child: Handle) -> i32;
}
#[link(name = "gdi32")]
unsafe extern "system" {
    pub fn CreateSolidBrush(color: u32) -> Handle;
    pub fn DeleteObject(object: Handle) -> i32;
    pub fn SetBkMode(dc: Handle, mode: i32) -> i32;
    pub fn SetTextColor(dc: Handle, color: u32) -> u32;
    pub fn CreateFontW(
        height: i32,
        width: i32,
        escapement: i32,
        orientation: i32,
        weight: i32,
        italic: u32,
        underline: u32,
        strike: u32,
        charset: u32,
        output: u32,
        clip: u32,
        quality: u32,
        pitch: u32,
        face: *const u16,
    ) -> Handle;
}
#[link(name = "dwmapi")]
unsafe extern "system" {
    pub fn DwmSetWindowAttribute(
        window: Handle,
        attribute: u32,
        value: *const c_void,
        size: u32,
    ) -> i32;
}
#[link(name = "advapi32")]
unsafe extern "system" {
    pub fn RegGetValueW(
        key: Handle,
        subkey: *const u16,
        value: *const u16,
        flags: u32,
        kind: *mut u32,
        data: *mut c_void,
        size: *mut u32,
    ) -> i32;
}
#[link(name = "shell32")]
unsafe extern "system" {
    pub fn ShellExecuteW(
        window: Handle,
        operation: *const u16,
        file: *const u16,
        parameters: *const u16,
        directory: *const u16,
        show: i32,
    ) -> Handle;
}
