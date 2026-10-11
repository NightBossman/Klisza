pub(super) use crate::network_events::win32::*;
use std::ffi::c_void;

#[repr(C)]
#[derive(Default, Clone, Copy)]
pub(super) struct Point {
    pub x: i32,
    pub y: i32,
}

#[repr(C)]
#[derive(Default)]
pub(super) struct Paint {
    pub dc: Handle,
    pub erase: i32,
    pub rect: [i32; 4],
    pub restore: i32,
    pub update: i32,
    pub reserved: [u8; 32],
}
#[repr(C)]
pub(super) struct DrawItem {
    pub kind: u32,
    pub control: u32,
    pub item: u32,
    pub action: u32,
    pub state: u32,
    pub window: Handle,
    pub dc: Handle,
    pub rect: [i32; 4],
    pub data: usize,
}
#[repr(C)]
pub(super) struct MonitorInfo {
    pub size: u32,
    pub monitor: [i32; 4],
    pub work: [i32; 4],
    pub flags: u32,
}
#[repr(C)]
pub(super) struct ScrollInfo {
    pub size: u32,
    pub mask: u32,
    pub min: i32,
    pub max: i32,
    pub page: u32,
    pub position: i32,
    pub track: i32,
}

#[link(name = "user32")]
unsafe extern "system" {
    pub fn GetClientRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    pub fn GetDC(window: Handle) -> Handle;
    pub fn ReleaseDC(window: Handle, dc: Handle) -> i32;
    pub fn GetWindowRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    pub fn ShowWindow(window: Handle, command: i32) -> i32;
    pub fn SetForegroundWindow(window: Handle) -> i32;
    pub fn SetFocus(window: Handle) -> Handle;
    pub fn SetWindowPos(
        window: Handle,
        after: Handle,
        x: i32,
        y: i32,
        w: i32,
        h: i32,
        flags: u32,
    ) -> i32;
    pub fn SendMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
    pub fn SetWindowTextW(window: Handle, text: *const u16) -> i32;
    pub fn GetDpiForWindow(window: Handle) -> u32;
    pub fn AdjustWindowRectExForDpi(
        rect: *mut [i32; 4],
        style: u32,
        menu: i32,
        ex: u32,
        dpi: u32,
    ) -> i32;
    pub fn GetCursorPos(point: *mut [i32; 2]) -> i32;
    pub fn MonitorFromPoint(point: Point, flags: u32) -> Handle;
    pub fn GetMonitorInfoW(monitor: Handle, info: *mut MonitorInfo) -> i32;
    pub fn MonitorFromWindow(window: Handle, flags: u32) -> Handle;
    pub fn SetScrollInfo(window: Handle, bar: i32, info: *const ScrollInfo, redraw: i32) -> i32;
    pub fn GetScrollInfo(window: Handle, bar: i32, info: *mut ScrollInfo) -> i32;
    pub fn ShowScrollBar(window: Handle, bar: i32, show: i32) -> i32;
    pub fn BeginPaint(window: Handle, paint: *mut Paint) -> Handle;
    pub fn EndPaint(window: Handle, paint: *const Paint) -> i32;
    pub fn FillRect(dc: Handle, rect: *const [i32; 4], brush: Handle) -> i32;
    pub fn InvalidateRect(window: Handle, rect: *const [i32; 4], erase: i32) -> i32;
    pub fn SetTimer(
        window: Handle,
        id: usize,
        ms: u32,
        callback: Option<unsafe extern "system" fn(Handle, u32, usize, u32)>,
    ) -> usize;
    pub fn KillTimer(window: Handle, id: usize) -> i32;
    pub fn LoadImageW(
        instance: Handle,
        name: *const u16,
        kind: u32,
        w: i32,
        h: i32,
        flags: u32,
    ) -> Handle;
    pub fn LoadCursorW(instance: Handle, name: *const u16) -> Handle;
    pub fn DestroyIcon(icon: Handle) -> i32;
    pub fn DrawIconEx(
        dc: Handle,
        x: i32,
        y: i32,
        icon: Handle,
        w: i32,
        h: i32,
        step: u32,
        brush: Handle,
        flags: u32,
    ) -> i32;
}
#[link(name = "gdi32")]
unsafe extern "system" {
    pub fn CreateSolidBrush(color: u32) -> Handle;
    pub fn SaveDC(dc: Handle) -> i32;
    pub fn RestoreDC(dc: Handle, saved: i32) -> i32;
    pub fn SetTextAlign(dc: Handle, alignment: u32) -> u32;
    pub fn GetTextExtentPoint32W(
        dc: Handle,
        text: *const u16,
        length: i32,
        size: *mut [i32; 2],
    ) -> i32;
    pub fn ExtTextOutW(
        dc: Handle,
        x: i32,
        y: i32,
        options: u32,
        rect: *const [i32; 4],
        text: *const u16,
        length: u32,
        advances: *const i32,
    ) -> i32;
    pub fn DeleteObject(object: Handle) -> i32;
    pub fn SelectObject(dc: Handle, object: Handle) -> Handle;
    pub fn GetStockObject(index: i32) -> Handle;
    pub fn SetTextColor(dc: Handle, color: u32) -> u32;
    pub fn SetBkColor(dc: Handle, color: u32) -> u32;
    pub fn GetTextFaceW(dc: Handle, count: i32, name: *mut u16) -> i32;
    pub fn CreateFontW(
        height: i32,
        width: i32,
        escape: i32,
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
    pub fn RoundRect(
        dc: Handle,
        left: i32,
        top: i32,
        right: i32,
        bottom: i32,
        ew: i32,
        eh: i32,
    ) -> i32;
}
#[link(name = "dwmapi")]
unsafe extern "system" {
    pub fn DwmSetWindowAttribute(
        window: Handle,
        attribute: u32,
        value: *const c_void,
        size: u32,
    ) -> i32;
    pub fn DwmExtendFrameIntoClientArea(window: Handle, margins: *const [i32; 4]) -> i32;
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
#[link(name = "uxtheme")]
unsafe extern "system" {
    pub fn BufferedPaintInit() -> i32;
    pub fn BufferedPaintUnInit() -> i32;
    pub fn BeginBufferedPaint(
        dc: Handle,
        rect: *const [i32; 4],
        format: i32,
        params: *const c_void,
        output: *mut Handle,
    ) -> Handle;
    pub fn EndBufferedPaint(buffer: Handle, update: i32) -> i32;
    pub fn GetBufferedPaintBits(buffer: Handle, bits: *mut *mut u32, width: *mut i32) -> i32;
}
