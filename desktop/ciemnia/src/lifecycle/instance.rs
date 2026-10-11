use crate::{network_events::win32::*, platform::wide};
use std::{
    cell::Cell,
    ffi::c_void,
    io,
    marker::PhantomData,
    ptr,
    rc::Rc,
    sync::{
        OnceLock,
        atomic::{AtomicU32, Ordering},
    },
    time::{Duration, Instant},
};

const DUPLICATE: u32 = 0x800a;
const UPDATE: u32 = 0x800b;
const STOP: u32 = 0x800d;
const LIMIT: u32 = 10_000;

struct HandleOwner(Handle);
impl Drop for HandleOwner {
    fn drop(&mut self) {
        unsafe { CloseHandle(self.0) };
    }
}
pub struct NamedMutex {
    handle: HandleOwner,
    _thread: PhantomData<Rc<()>>,
}
impl NamedMutex {
    pub fn acquire(name: &str, timeout: u32) -> io::Result<Option<Self>> {
        let raw = unsafe { CreateMutexW(ptr::null(), 0, wide(name).as_ptr()) };
        if raw.is_null() {
            return Err(io::Error::last_os_error());
        }
        let handle = HandleOwner(raw);
        match unsafe { WaitForSingleObject(raw, timeout) } {
            0 | 0x80 => Ok(Some(Self {
                handle,
                _thread: PhantomData,
            })),
            0x102 => Ok(None),
            _ => Err(io::Error::last_os_error()),
        }
    }
}
impl Drop for NamedMutex {
    fn drop(&mut self) {
        unsafe { ReleaseMutex(self.handle.0) };
    }
}

#[derive(Default)]
struct Context {
    duplicate: Cell<bool>,
    updater: Cell<Option<usize>>,
    stopping: Cell<bool>,
    on_shutdown: Option<Box<dyn Fn()>>,
}
pub struct Endpoint {
    window: Handle,
    context: Box<Context>,
    _thread: PhantomData<Rc<()>>,
}
impl Endpoint {
    pub fn new(name: &str) -> io::Result<Self> {
        Self::with_shutdown(name, None)
    }
    pub fn with_shutdown(name: &str, on_shutdown: Option<Box<dyn Fn()>>) -> io::Result<Self> {
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let class_name = wide("CiemniaLifecycleWindow");
        let instance = unsafe { GetModuleHandleW(ptr::null()) };
        let registered = CLASS.get_or_init(|| {
            let class = WindowClass {
                size: size_of::<WindowClass>() as u32,
                style: 0,
                procedure: Some(window_proc),
                class_extra: 0,
                window_extra: 0,
                instance,
                icon: ptr::null_mut(),
                cursor: ptr::null_mut(),
                background: ptr::null_mut(),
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
        let context = Box::new(Context {
            on_shutdown,
            ..Context::default()
        });
        let window = unsafe {
            CreateWindowExW(
                0,
                class_name.as_ptr(),
                wide(name).as_ptr(),
                0,
                0,
                0,
                0,
                0,
                ptr::null_mut(),
                ptr::null_mut(),
                instance,
                ptr::null_mut(),
            )
        };
        if window.is_null() {
            return Err(io::Error::last_os_error());
        }
        unsafe {
            SetWindowLongPtrW(
                window,
                GWLP_USERDATA,
                (&*context as *const Context) as isize,
            )
        };
        Ok(Self {
            window,
            context,
            _thread: PhantomData,
        })
    }
    pub fn take_duplicate(&self) -> bool {
        self.context.duplicate.replace(false)
    }
    pub fn take_update(&self) -> Option<usize> {
        self.context.updater.take()
    }
    pub fn stopping(&self) -> bool {
        self.context.stopping.get()
    }
}
impl Drop for Endpoint {
    fn drop(&mut self) {
        unsafe {
            SetWindowLongPtrW(self.window, GWLP_USERDATA, 0);
            DestroyWindow(self.window);
        }
    }
}
unsafe extern "system" fn window_proc(
    window: Handle,
    message: u32,
    wparam: usize,
    lparam: isize,
) -> isize {
    let context = unsafe { (GetWindowLongPtrW(window, GWLP_USERDATA) as *const Context).as_ref() };
    if let Some(context) = context {
        if message == 0x11 {
            return 1;
        }
        if message == 0x16 {
            if wparam != 0 && !context.stopping.replace(true) {
                // Windows may terminate us as soon as WM_ENDSESSION returns.
                if let Some(shutdown) = &context.on_shutdown {
                    shutdown();
                }
                unsafe { crate::platform::PostMessageW(window, 0x800c, 0, 0) };
            }
            return 0;
        }
        if message == STOP {
            context.stopping.set(true);
            unsafe { crate::platform::PostMessageW(window, 0x800c, 0, 0) };
            return 1;
        }
        if message == DUPLICATE {
            context.duplicate.set(true);
            return 1;
        }
        if message == UPDATE && wparam > 0 {
            if context.updater.get().is_none() {
                context.updater.set(Some(wparam));
                unsafe { crate::platform::PostMessageW(window, 0x800c, 0, 0) };
                return 1;
            }
            return 0;
        }
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}
fn find(name: &str) -> io::Result<Handle> {
    let window =
        unsafe { FindWindowW(wide("CiemniaLifecycleWindow").as_ptr(), wide(name).as_ptr()) };
    if window.is_null() {
        Err(io::Error::other("The running instance is not ready"))
    } else {
        Ok(window)
    }
}
pub fn notify_existing(name: &str) -> io::Result<()> {
    let window = find(name)?;
    if unsafe { crate::platform::PostMessageW(window, DUPLICATE, 0, 0) } == 0 {
        Err(io::Error::last_os_error())
    } else {
        Ok(())
    }
}
fn reply_name(request: usize) -> String {
    format!("Local\\Ciemnia.Update.{request:016x}")
}
pub fn signal_busy(request: usize) {
    let raw = unsafe { OpenEventW(2, 0, wide(&reply_name(request)).as_ptr()) };
    if !raw.is_null() {
        let handle = HandleOwner(raw);
        unsafe { SetEvent(handle.0) };
    }
}
pub fn request_update(name: &str) -> io::Result<bool> {
    request_update_with_timeout(name, LIMIT)
}
fn request_update_with_timeout(name: &str, timeout: u32) -> io::Result<bool> {
    request_with_timeout(name, timeout, UPDATE)
}
pub fn request_stop(name: &str) -> io::Result<()> {
    request_with_timeout(name, LIMIT, STOP).and_then(|stopped| {
        if stopped {
            Ok(())
        } else {
            Err(io::ErrorKind::Interrupted.into())
        }
    })
}
fn request_with_timeout(name: &str, timeout: u32, message: u32) -> io::Result<bool> {
    let started = Instant::now();
    static SEQUENCE: AtomicU32 = AtomicU32::new(1);
    let request =
        ((std::process::id() as usize) << 32) | SEQUENCE.fetch_add(1, Ordering::Relaxed) as usize;
    let window = find(name)?;
    let mut pid = 0;
    unsafe { GetWindowThreadProcessId(window, &mut pid) };
    let process = HandleOwner(unsafe { OpenProcess(0x0010_0000, 0, pid) });
    if process.0.is_null() {
        return Err(io::Error::last_os_error());
    }
    let busy = HandleOwner(unsafe {
        CreateEventW(ptr::null(), 0, 0, wide(&reply_name(request)).as_ptr())
    });
    if busy.0.is_null() {
        return Err(io::Error::last_os_error());
    }
    let mut reply = 0;
    let sent =
        unsafe { SendMessageTimeoutW(window, message, request, 0, 0x23, timeout, &mut reply) };
    if sent == 0 || reply != 1 {
        return Err(io::Error::other(
            "The running instance did not accept the update request",
        ));
    }
    let remaining = Duration::from_millis(timeout.into())
        .saturating_sub(started.elapsed())
        .as_millis() as u32;
    match unsafe { WaitForMultipleObjects(2, [process.0, busy.0].as_ptr(), 0, remaining) } {
        0 => Ok(true),
        1 => Ok(false),
        0x102 => Err(io::ErrorKind::TimedOut.into()),
        _ => Err(io::Error::last_os_error()),
    }
}

#[link(name = "kernel32")]
unsafe extern "system" {
    fn CreateMutexW(security: *const c_void, owner: i32, name: *const u16) -> Handle;
    fn ReleaseMutex(handle: Handle) -> i32;
    fn CloseHandle(handle: Handle) -> i32;
    fn WaitForSingleObject(handle: Handle, timeout: u32) -> u32;
    fn WaitForMultipleObjects(count: u32, handles: *const Handle, all: i32, timeout: u32) -> u32;
    fn OpenProcess(access: u32, inherit: i32, pid: u32) -> Handle;
    fn CreateEventW(security: *const c_void, manual: i32, initial: i32, name: *const u16)
    -> Handle;
    fn OpenEventW(access: u32, inherit: i32, name: *const u16) -> Handle;
    fn SetEvent(handle: Handle) -> i32;
}
#[link(name = "user32")]
unsafe extern "system" {
    fn FindWindowW(class: *const u16, title: *const u16) -> Handle;
    fn GetWindowThreadProcessId(window: Handle, pid: *mut u32) -> u32;
    fn SendMessageTimeoutW(
        window: Handle,
        message: u32,
        wparam: usize,
        lparam: isize,
        flags: u32,
        timeout: u32,
        result: *mut usize,
    ) -> isize;
}

#[cfg(test)]
mod tests {
    mod processes;
    use super::*;
    #[test]
    fn session_shutdown_is_synchronous_and_cancelled_shutdown_keeps_running() {
        let calls = Rc::new(Cell::new(0));
        let counter = calls.clone();
        let endpoint = Endpoint::with_shutdown(
            "CiemniaSessionTest",
            Some(Box::new(move || counter.set(counter.get() + 1))),
        )
        .unwrap();
        let send = |message, wparam, flags| {
            let mut reply = 9;
            assert_ne!(
                unsafe {
                    SendMessageTimeoutW(
                        endpoint.window,
                        message,
                        wparam,
                        flags,
                        0x23,
                        1000,
                        &mut reply,
                    )
                },
                0
            );
            reply
        };
        assert_eq!(send(0x11, 0, 0), 1);
        assert_eq!(calls.get(), 0);
        assert_eq!(send(0x16, 0, 0), 0);
        assert!(!endpoint.stopping());
        assert_eq!(send(0x16, 1, 0x80000000), 0);
        assert!(endpoint.stopping());
        assert_eq!(calls.get(), 1);
        send(0x16, 1, 0);
        assert_eq!(calls.get(), 1);
    }
    #[test]
    fn mutex_excludes_another_thread_and_recovers_after_release_and_abandonment() {
        let name = format!("Local\\CiemniaMutexTest.{}", std::process::id());
        let guard = NamedMutex::acquire(&name, 0).unwrap().unwrap();
        let other = name.clone();
        assert!(
            std::thread::spawn(move || NamedMutex::acquire(&other, 0).unwrap().is_none())
                .join()
                .unwrap()
        );
        drop(guard);
        let other = name.clone();
        std::thread::spawn(move || {
            let guard = NamedMutex::acquire(&other, 0).unwrap().unwrap();
            std::mem::forget(guard);
        })
        .join()
        .unwrap();
        assert!(NamedMutex::acquire(&name, 0).unwrap().is_some());
    }
    #[test]
    fn native_window_routes_duplicates_and_busy_reply_without_polling() {
        let name = format!("CiemniaLifecycleTest.{}", std::process::id());
        let endpoint = Endpoint::new(&name).unwrap();
        notify_existing(&name).unwrap();
        while !endpoint.take_duplicate() {
            crate::platform::next_message().unwrap();
        }
        assert!(!endpoint.take_duplicate());
        let updater = std::thread::spawn(move || request_update_with_timeout(&name, 1000));
        let pid = loop {
            if let Some(pid) = endpoint.take_update() {
                break pid;
            }
            crate::platform::next_message().unwrap();
        };
        signal_busy(pid);
        assert!(!updater.join().unwrap().unwrap());
    }
}
