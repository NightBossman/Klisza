use super::{wake, wide};
use crate::network_events::win32::*;
use std::{cell::Cell, ffi::c_void, io, marker::PhantomData, ptr, rc::Rc, sync::OnceLock};

struct Context {
    edit: Cell<Handle>,
    closed: Cell<bool>,
    owner: usize,
}
pub struct TextWindow {
    window: Handle,
    context: Box<Context>,
    thread: PhantomData<Rc<()>>,
}

impl TextWindow {
    pub fn new(owner: usize, title: &str, text: &str) -> io::Result<Self> {
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let class_name = wide("CiemniaTextWindow");
        let instance = unsafe { GetModuleHandleW(ptr::null()) };
        let registered = CLASS.get_or_init(|| {
            let class = WindowClass {
                size: size_of::<WindowClass>() as u32,
                style: 0,
                procedure: Some(procedure),
                class_extra: 0,
                window_extra: 0,
                instance,
                icon: ptr::null_mut(),
                cursor: ptr::null_mut(),
                background: 6usize as Handle,
                menu_name: ptr::null(),
                class_name: class_name.as_ptr(),
                small_icon: ptr::null_mut(),
            };
            if unsafe { RegisterClassExW(&class) } == 0 {
                Err(io::Error::last_os_error().raw_os_error().unwrap_or(1))
            } else {
                Ok(())
            }
        });
        if let Err(error) = registered {
            return Err(io::Error::from_raw_os_error(*error));
        }
        let mut context = Box::new(Context {
            edit: Cell::new(ptr::null_mut()),
            closed: Cell::new(false),
            owner,
        });
        let title = wide(title);
        let window = unsafe {
            CreateWindowExW(
                0,
                class_name.as_ptr(),
                title.as_ptr(),
                0x00cf0000,
                i32::MIN,
                i32::MIN,
                720,
                560,
                owner as Handle,
                ptr::null_mut(),
                instance,
                (&mut *context as *mut Context).cast(),
            )
        };
        if window.is_null() {
            return Err(io::Error::last_os_error());
        }
        let result = Self {
            window,
            context,
            thread: PhantomData,
        };
        let class = wide("EDIT");
        let text = wide(
            &text
                .replace("\\n", "\n")
                .replace("\r\n", "\n")
                .replace('\n', "\r\n"),
        );
        let mut rect = [0; 4];
        unsafe { GetClientRect(window, &mut rect) };
        let edit = unsafe {
            CreateWindowExW(
                0x200,
                class.as_ptr(),
                text.as_ptr(),
                0x50000000 | 0x00200000 | 4 | 0x40 | 0x800,
                12,
                12,
                rect[2] - 24,
                rect[3] - 24,
                window,
                ptr::null_mut(),
                instance,
                ptr::null_mut(),
            )
        };
        if edit.is_null() {
            return Err(io::Error::last_os_error());
        }
        result.context.edit.set(edit);
        unsafe {
            SendMessageW(edit, 0x0030, GetStockObject(17) as usize, 1);
            ShowWindow(window, 5);
            SetForegroundWindow(window);
        }
        Ok(result)
    }
    pub fn is_closed(&self) -> bool {
        self.context.closed.get()
    }
    pub fn close(&self) {
        if !self.is_closed() {
            unsafe { DestroyWindow(self.window) };
        }
    }
}
impl Drop for TextWindow {
    fn drop(&mut self) {
        self.close();
    }
}

unsafe extern "system" fn procedure(
    window: Handle,
    message: u32,
    wparam: usize,
    lparam: isize,
) -> isize {
    if message == WM_NCCREATE {
        let context = unsafe { *(lparam as *const *mut c_void) };
        unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, context as isize) };
        return 1;
    }
    let pointer = unsafe { GetWindowLongPtrW(window, GWLP_USERDATA) } as *const Context;
    if let Some(context) = unsafe { pointer.as_ref() } {
        if message == 5 && !context.edit.get().is_null() {
            let width = (lparam as u32 & 0xffff) as i32;
            let height = (lparam as u32 >> 16) as i32;
            unsafe {
                MoveWindow(
                    context.edit.get(),
                    12,
                    12,
                    (width - 24).max(0),
                    (height - 24).max(0),
                    1,
                )
            };
            return 0;
        }
        if message == WM_NCDESTROY {
            context.closed.set(true);
            unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, 0) };
            wake(context.owner);
        }
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}
#[link(name = "user32")]
unsafe extern "system" {
    fn GetClientRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    fn ShowWindow(window: Handle, command: i32) -> i32;
    fn SetForegroundWindow(window: Handle) -> i32;
    fn MoveWindow(window: Handle, x: i32, y: i32, width: i32, height: i32, repaint: i32) -> i32;
    fn SendMessageW(window: Handle, message: u32, wparam: usize, lparam: isize) -> isize;
}
#[link(name = "gdi32")]
unsafe extern "system" {
    fn GetStockObject(index: i32) -> Handle;
}

#[cfg(test)]
mod tests {
    use super::*;
    #[link(name = "user32")]
    unsafe extern "system" {
        fn GetWindowTextW(window: Handle, buffer: *mut u16, size: i32) -> i32;
    }
    #[test]
    fn text_window_owns_and_destroys_native_controls() {
        let window =
            TextWindow::new(0, "Test", "Synthetic licenses\r\nSecond line\nThird line").unwrap();
        let mut buffer = [0u16; 128];
        let length = unsafe {
            GetWindowTextW(
                window.context.edit.get(),
                buffer.as_mut_ptr(),
                buffer.len() as i32,
            )
        };
        assert_eq!(
            String::from_utf16(&buffer[..length as usize]).unwrap(),
            "Synthetic licenses\r\nSecond line\r\nThird line"
        );
        assert_ne!(
            unsafe { GetWindowLongPtrW(window.context.edit.get(), -16) } & 0x800,
            0
        );
        assert!(!window.context.edit.get().is_null());
        assert!(!window.is_closed());
        window.close();
        assert!(window.is_closed());
    }
}
