pub(crate) mod win32;

use ciemnia_core::server::NetworkRefresh;
use std::{ffi::c_void, io, marker::PhantomData, ptr, rc::Rc, sync::OnceLock};
use win32::*;

struct Registration {
    handle: Handle,
    context: Option<Box<NetworkRefresh>>,
}

impl Registration {
    fn new(refresh: NetworkRefresh, register: Register, initial: bool) -> io::Result<Self> {
        let mut context = Box::new(refresh);
        let mut handle = ptr::null_mut();
        let result = unsafe {
            register(
                2,
                network_changed,
                (&mut *context as *mut NetworkRefresh).cast(),
                initial.into(),
                &mut handle,
            )
        };
        if result != 0 {
            return Err(io::Error::from_raw_os_error(result as i32));
        }
        Ok(Self {
            handle,
            context: Some(context),
        })
    }
}

impl Drop for Registration {
    fn drop(&mut self) {
        if unsafe { CancelMibChangeNotify2(self.handle) } != 0 {
            // Failed cancellation can leave Windows holding the callback pointer.
            if let Some(context) = self.context.take() {
                let _ = Box::into_raw(context);
            }
        }
    }
}

unsafe extern "system" fn network_changed(context: *mut c_void, _: *const c_void, _: i32) {
    if let Some(refresh) = unsafe { (context as *const NetworkRefresh).as_ref() } {
        refresh.request_interface_change();
    }
}

pub struct NetworkEvents {
    window: Handle,
    power: Handle,
    registrations: Vec<Registration>,
    _context: Box<NetworkRefresh>,
    thread_owner: PhantomData<Rc<()>>,
}

impl NetworkEvents {
    pub fn new(refresh: NetworkRefresh) -> io::Result<Self> {
        let mut events = Self::create_window(refresh.clone())?;
        // Modern Standby (S0ix) only sends resume broadcasts to windows registered here.
        events.power = unsafe {
            RegisterSuspendResumeNotification(events.window, DEVICE_NOTIFY_WINDOW_HANDLE)
        };
        events.registrations.push(Registration::new(
            refresh.clone(),
            NotifyIpInterfaceChange,
            false,
        )?);
        events.registrations.push(Registration::new(
            refresh,
            NotifyUnicastIpAddressChange,
            false,
        )?);
        Ok(events)
    }

    fn create_window(refresh: NetworkRefresh) -> io::Result<Self> {
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let name: Vec<u16> = "CiemniaNetworkEvents\0".encode_utf16().collect();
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
                class_name: name.as_ptr(),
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
        let mut context = Box::new(refresh);
        // Power broadcasts require a top-level window, even while it is hidden.
        let window = unsafe {
            CreateWindowExW(
                0,
                name.as_ptr(),
                ptr::null(),
                0x8000_0000,
                0,
                0,
                0,
                0,
                ptr::null_mut(),
                ptr::null_mut(),
                instance,
                (&mut *context as *mut NetworkRefresh).cast(),
            )
        };
        if window.is_null() {
            return Err(io::Error::last_os_error());
        }
        Ok(Self {
            window,
            power: ptr::null_mut(),
            registrations: vec![],
            _context: context,
            thread_owner: PhantomData,
        })
    }
}

impl Drop for NetworkEvents {
    fn drop(&mut self) {
        self.registrations.clear();
        if !self.power.is_null() {
            unsafe { UnregisterSuspendResumeNotification(self.power) };
            self.power = ptr::null_mut();
        }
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
    if message == WM_NCCREATE {
        // Only lpCreateParams is needed; Windows owns the rest of CREATESTRUCTW.
        let context = unsafe { *(lparam as *const *mut c_void) };
        unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, context as isize) };
        return 1;
    }
    if message == WM_NCDESTROY {
        unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, 0) };
    }
    if message == WM_POWERBROADCAST && wparam == PBT_APMRESUMEAUTOMATIC {
        let context = unsafe { GetWindowLongPtrW(window, GWLP_USERDATA) } as *const NetworkRefresh;
        if let Some(refresh) = unsafe { context.as_ref() } {
            refresh.request();
        }
        return 1;
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}

#[cfg(test)]
mod tests;
