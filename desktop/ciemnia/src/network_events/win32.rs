use std::ffi::c_void;

pub type Handle = *mut c_void;
pub type Callback = unsafe extern "system" fn(*mut c_void, *const c_void, i32);
pub type Register = unsafe extern "system" fn(u16, Callback, *mut c_void, u8, *mut Handle) -> u32;
pub type WindowProc = unsafe extern "system" fn(Handle, u32, usize, isize) -> isize;

pub const WM_NCCREATE: u32 = 0x0081;
pub const WM_NCDESTROY: u32 = 0x0082;
pub const WM_POWERBROADCAST: u32 = 0x0218;
pub const PBT_APMRESUMEAUTOMATIC: usize = 0x12;
pub const DEVICE_NOTIFY_WINDOW_HANDLE: u32 = 0;
pub const GWLP_USERDATA: i32 = -21;

#[repr(C)]
pub struct WindowClass {
    pub size: u32,
    pub style: u32,
    pub procedure: Option<WindowProc>,
    pub class_extra: i32,
    pub window_extra: i32,
    pub instance: Handle,
    pub icon: Handle,
    pub cursor: Handle,
    pub background: Handle,
    pub menu_name: *const u16,
    pub class_name: *const u16,
    pub small_icon: Handle,
}

#[link(name = "iphlpapi")]
unsafe extern "system" {
    pub fn NotifyIpInterfaceChange(
        family: u16,
        callback: Callback,
        context: *mut c_void,
        initial: u8,
        handle: *mut Handle,
    ) -> u32;
    pub fn NotifyUnicastIpAddressChange(
        family: u16,
        callback: Callback,
        context: *mut c_void,
        initial: u8,
        handle: *mut Handle,
    ) -> u32;
    pub fn CancelMibChangeNotify2(handle: Handle) -> u32;
}

#[link(name = "kernel32")]
unsafe extern "system" {
    pub fn GetModuleHandleW(name: *const u16) -> Handle;
}

#[link(name = "user32")]
unsafe extern "system" {
    pub fn RegisterClassExW(class: *const WindowClass) -> u16;
    pub fn CreateWindowExW(
        extended_style: u32,
        class_name: *const u16,
        title: *const u16,
        style: u32,
        x: i32,
        y: i32,
        width: i32,
        height: i32,
        parent: Handle,
        menu: Handle,
        instance: Handle,
        parameter: *mut c_void,
    ) -> Handle;
    pub fn DestroyWindow(window: Handle) -> i32;
    pub fn DefWindowProcW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
    pub fn SetWindowLongPtrW(window: Handle, index: i32, value: isize) -> isize;
    pub fn GetWindowLongPtrW(window: Handle, index: i32) -> isize;
    pub fn RegisterSuspendResumeNotification(recipient: Handle, flags: u32) -> Handle;
    pub fn UnregisterSuspendResumeNotification(handle: Handle) -> i32;
}
