use super::wide;
use crate::{network_events::win32::Handle, strings};
use std::{
    ffi::{OsString, c_void},
    io,
    marker::PhantomData,
    os::windows::ffi::{OsStrExt, OsStringExt},
    path::{Path, PathBuf},
    ptr,
    rc::Rc,
};

#[repr(C)]
struct Guid(u32, u16, u16, [u8; 8]);
const OPEN_DIALOG: Guid = Guid(
    0xdc1c5a9c,
    0xe88a,
    0x4dde,
    [0xa5, 0xa1, 0x60, 0xf8, 0x2a, 0x20, 0xae, 0xf7],
);
const I_OPEN_DIALOG: Guid = Guid(
    0xd57c7288,
    0xd4ad,
    0x4768,
    [0xbe, 0x02, 0x9d, 0x96, 0x95, 0x32, 0xd9, 0x60],
);
const I_SHELL_ITEM: Guid = Guid(
    0x43826d1e,
    0xe718,
    0x42ee,
    [0xbc, 0x55, 0xa1, 0xe2, 0x61, 0xc3, 0x7b, 0xfe],
);

pub struct Apartment(PhantomData<Rc<()>>);
impl Apartment {
    pub fn new() -> io::Result<Self> {
        check(unsafe { CoInitializeEx(ptr::null_mut(), 2 | 4) })?;
        Ok(Self(PhantomData))
    }
}
impl Drop for Apartment {
    fn drop(&mut self) {
        unsafe { CoUninitialize() };
    }
}

struct Com(*mut c_void);
impl Com {
    fn method(&self, slot: usize) -> *const c_void {
        unsafe { *(*(self.0 as *const *const *const c_void)).add(slot) }
    }
    fn dialog() -> io::Result<Self> {
        let mut pointer = ptr::null_mut();
        check(unsafe {
            CoCreateInstance(
                &OPEN_DIALOG,
                ptr::null_mut(),
                1,
                &I_OPEN_DIALOG,
                &mut pointer,
            )
        })?;
        Ok(Self(pointer))
    }
    fn configure(&self, root: &Path) -> io::Result<()> {
        let get_options: unsafe extern "system" fn(*mut c_void, *mut u32) -> i32 =
            unsafe { std::mem::transmute(self.method(10)) };
        let set_options: unsafe extern "system" fn(*mut c_void, u32) -> i32 =
            unsafe { std::mem::transmute(self.method(9)) };
        let set_title: unsafe extern "system" fn(*mut c_void, *const u16) -> i32 =
            unsafe { std::mem::transmute(self.method(17)) };
        let mut options = 0;
        check(unsafe { get_options(self.0, &mut options) })?;
        check(unsafe { set_options(self.0, options | 0x20 | 0x40 | 0x800) })?;
        check(unsafe { set_title(self.0, wide(strings::CHOOSE_SAVE_ROOT).as_ptr()) })?;
        let root: Vec<_> = root.as_os_str().encode_wide().chain(Some(0)).collect();
        let mut item = ptr::null_mut();
        if unsafe {
            SHCreateItemFromParsingName(root.as_ptr(), ptr::null_mut(), &I_SHELL_ITEM, &mut item)
        } >= 0
        {
            let item = Com(item);
            let set_folder: unsafe extern "system" fn(*mut c_void, *mut c_void) -> i32 =
                unsafe { std::mem::transmute(self.method(12)) };
            check(unsafe { set_folder(self.0, item.0) })?;
        }
        Ok(())
    }
    fn path(&self) -> io::Result<PathBuf> {
        let get_name: unsafe extern "system" fn(*mut c_void, u32, *mut *mut u16) -> i32 =
            unsafe { std::mem::transmute(self.method(5)) };
        let mut name = ptr::null_mut();
        check(unsafe { get_name(self.0, 0x80058000, &mut name) })?;
        let mut size = 0;
        while unsafe { *name.add(size) } != 0 {
            size += 1;
        }
        let path = PathBuf::from(OsString::from_wide(unsafe {
            std::slice::from_raw_parts(name, size)
        }));
        unsafe { CoTaskMemFree(name.cast()) };
        Ok(path)
    }
}
impl Drop for Com {
    fn drop(&mut self) {
        let release: unsafe extern "system" fn(*mut c_void) -> u32 =
            unsafe { std::mem::transmute(self.method(2)) };
        unsafe { release(self.0) };
    }
}

pub fn choose_folder(window: usize, root: &Path) -> io::Result<Option<PathBuf>> {
    let dialog = Com::dialog()?;
    dialog.configure(root)?;
    show_dialog(window, &dialog)
}

fn show_dialog(window: usize, dialog: &Com) -> io::Result<Option<PathBuf>> {
    let show: unsafe extern "system" fn(*mut c_void, Handle) -> i32 =
        unsafe { std::mem::transmute(dialog.method(3)) };
    let result = unsafe { show(dialog.0, window as Handle) };
    if result as u32 == 0x800704c7 {
        return Ok(None);
    }
    check(result)?;
    let get_result: unsafe extern "system" fn(*mut c_void, *mut *mut c_void) -> i32 =
        unsafe { std::mem::transmute(dialog.method(20)) };
    let mut item = ptr::null_mut();
    check(unsafe { get_result(dialog.0, &mut item) })?;
    Ok(Some(Com(item).path()?))
}
fn check(result: i32) -> io::Result<()> {
    if result >= 0 {
        Ok(())
    } else {
        Err(io::Error::other(format!("Windows COM error {result:08x}")))
    }
}

#[link(name = "ole32")]
unsafe extern "system" {
    fn CoInitializeEx(reserved: *mut c_void, flags: u32) -> i32;
    fn CoUninitialize();
    fn CoCreateInstance(
        class: *const Guid,
        outer: *mut c_void,
        context: u32,
        interface: *const Guid,
        result: *mut *mut c_void,
    ) -> i32;
    fn CoTaskMemFree(pointer: *mut c_void);
}
#[link(name = "shell32")]
unsafe extern "system" {
    fn SHCreateItemFromParsingName(
        name: *const u16,
        context: *mut c_void,
        interface: *const Guid,
        result: *mut *mut c_void,
    ) -> i32;
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::cell::Cell;
    thread_local! { static CANCEL_DIALOG: Cell<*mut c_void> = const { Cell::new(ptr::null_mut()) }; }
    #[link(name = "user32")]
    unsafe extern "system" {
        fn SetTimer(
            window: Handle,
            id: usize,
            milliseconds: u32,
            callback: Option<unsafe extern "system" fn(Handle, u32, usize, u32)>,
        ) -> usize;
        fn KillTimer(window: Handle, id: usize) -> i32;
    }
    unsafe extern "system" fn cancel(_: Handle, _: u32, timer: usize, _: u32) {
        CANCEL_DIALOG.with(|pointer| {
            if pointer.get().is_null() {
                unsafe { KillTimer(ptr::null_mut(), timer) };
                return;
            }
            let dialog = Com(pointer.get());
            let close: unsafe extern "system" fn(*mut c_void, i32) -> i32 =
                unsafe { std::mem::transmute(dialog.method(23)) };
            // Shell initialization can pump the timer before the dialog accepts Close.
            if unsafe { close(dialog.0, 0x800704c7u32 as i32) } >= 0 {
                unsafe { KillTimer(ptr::null_mut(), timer) };
            }
            std::mem::forget(dialog);
        });
    }
    #[test]
    fn cancelling_the_real_folder_dialog_returns_no_path() {
        let _apartment = Apartment::new().unwrap();
        let dialog = Com::dialog().unwrap();
        dialog.configure(&std::env::temp_dir()).unwrap();
        CANCEL_DIALOG.with(|pointer| pointer.set(dialog.0));
        let timer = unsafe { SetTimer(ptr::null_mut(), 0, 300, Some(cancel)) };
        assert_ne!(timer, 0);
        unsafe { cancel(ptr::null_mut(), 0, timer, 0) };
        let result = show_dialog(0, &dialog);
        unsafe { KillTimer(ptr::null_mut(), timer) };
        CANCEL_DIALOG.with(|pointer| pointer.set(ptr::null_mut()));
        assert!(result.unwrap().is_none());
    }
    #[test]
    fn common_dialog_uses_real_filesystem_folder_and_round_trips_unicode() {
        let _apartment = Apartment::new().unwrap();
        let root = std::env::temp_dir().join(format!("ciemnia-folder-{}-📷", std::process::id()));
        std::fs::create_dir(&root).unwrap();
        let dialog = Com::dialog().unwrap();
        dialog.configure(&root).unwrap();
        let get_folder: unsafe extern "system" fn(*mut c_void, *mut *mut c_void) -> i32 =
            unsafe { std::mem::transmute(dialog.method(13)) };
        let mut item = ptr::null_mut();
        check(unsafe { get_folder(dialog.0, &mut item) }).unwrap();
        let selected = Com(item).path().unwrap();
        assert_eq!(selected.file_name(), root.file_name());
        // Shell expands 8.3 aliases in ancestor names, including CI temporary paths.
        assert_eq!(
            std::fs::canonicalize(selected).unwrap(),
            std::fs::canonicalize(&root).unwrap()
        );
        std::fs::remove_dir(root).unwrap();
    }
}
