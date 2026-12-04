mod identity;
mod menu;
mod win32;

#[cfg(test)]
pub(crate) use identity::app_id as notification_app_id;
pub use identity::{NotificationSenders, write_notification_icon};

use super::{TaskbarTheme, TrayStatus};
use crate::{
    notifications::{Notification, NotificationAction, push_bounded, text_utf16},
    strings,
};
use std::{
    collections::VecDeque,
    ffi::c_void,
    io,
    marker::PhantomData,
    ptr,
    rc::Rc,
    sync::{Arc, Mutex, OnceLock},
    time::{Duration, Instant},
};
use win32::*;

struct Icon(Handle);

impl Drop for Icon {
    fn drop(&mut self) {
        unsafe { DestroyIcon(self.0) };
    }
}

trait Shell {
    fn theme(&self) -> TaskbarTheme;
    fn icon_size(&self) -> (i32, i32);
    fn load_icon(&self, id: u16, size: (i32, i32)) -> io::Result<Icon>;
    fn notify(&mut self, operation: u32, data: &NotifyIconData) -> io::Result<()>;
}

struct WindowsShell;

pub fn remove_for_shutdown(window: usize, guid: Option<[u8; 16]>) {
    let mut data = NotifyIconData {
        size: size_of::<NotifyIconData>() as u32,
        window: window as Handle,
        id: TRAY_ID,
        ..unsafe { std::mem::zeroed() }
    };
    if let Some(guid) = guid {
        data.flags = NIF_GUID;
        data.guid = guid;
    }
    unsafe { Shell_NotifyIconW(NIM_DELETE, &data) };
}

impl Shell for WindowsShell {
    fn theme(&self) -> TaskbarTheme {
        system_theme()
    }

    fn icon_size(&self) -> (i32, i32) {
        let class = wide("Shell_TrayWnd");
        let window = unsafe { FindWindowW(class.as_ptr(), ptr::null()) };
        let mut dpi = unsafe { GetDpiForWindow(window) };
        if dpi == 0 {
            dpi = unsafe { GetDpiForSystem() }.max(96);
        }
        unsafe {
            (
                GetSystemMetricsForDpi(49, dpi),
                GetSystemMetricsForDpi(50, dpi),
            )
        }
    }

    fn load_icon(&self, id: u16, size: (i32, i32)) -> io::Result<Icon> {
        let module = unsafe { GetModuleHandleW(ptr::null()) };
        let icon =
            unsafe { LoadImageW(module, usize::from(id) as *const u16, 1, size.0, size.1, 0) };
        if icon.is_null() {
            Err(io::Error::last_os_error())
        } else {
            Ok(Icon(icon))
        }
    }

    fn notify(&mut self, operation: u32, data: &NotifyIconData) -> io::Result<()> {
        if unsafe { Shell_NotifyIconW(operation, data) } == 0 {
            Err(io::Error::other("Windows notification area is unavailable"))
        } else {
            Ok(())
        }
    }
}

fn system_theme() -> TaskbarTheme {
    theme_from_subkey("Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize")
}

fn theme_from_subkey(subkey: &str) -> TaskbarTheme {
    let key = 0x80000001u32 as i32 as isize as Handle;
    let subkey = wide(subkey);
    let name = wide("SystemUsesLightTheme");
    let mut value = 1u32;
    let mut size = size_of::<u32>() as u32;
    let result = unsafe {
        RegGetValueW(
            key,
            subkey.as_ptr(),
            name.as_ptr(),
            0x10,
            ptr::null_mut(),
            (&mut value as *mut u32).cast(),
            &mut size,
        )
    };
    TaskbarTheme::from_system_value((result == 0 && size == 4).then_some(value))
}

#[derive(Default)]
struct Mailbox {
    window: usize,
    pending: Option<TrayStatus>,
}

#[derive(Clone)]
pub struct TraySender(Arc<Mutex<Mailbox>>);

impl TraySender {
    pub fn send(&self, status: TrayStatus) -> io::Result<()> {
        let mut mailbox = self
            .0
            .lock()
            .map_err(|_| io::Error::other("Tray mailbox is poisoned"))?;
        if mailbox.window == 0 {
            return Err(io::ErrorKind::BrokenPipe.into());
        }
        let already_posted = mailbox.pending.is_some();
        mailbox.pending = Some(status);
        if !already_posted
            && unsafe { PostMessageW(mailbox.window as Handle, WM_TRAY_UPDATE, 0, 0) } == 0
        {
            mailbox.pending = None;
            return Err(io::Error::last_os_error());
        }
        Ok(())
    }
}

struct Context {
    window: Handle,
    taskbar_created: u32,
    status: TrayStatus,
    icon: Option<Icon>,
    resource: Option<(u16, (i32, i32))>,
    shell: Box<dyn Shell>,
    present: bool,
    last_error: Option<io::Error>,
    mailbox: Arc<Mutex<Mailbox>>,
    action: Option<TrayInteraction>,
    suppress_select: Option<Instant>,
    click_pending: bool,
    notifications: VecDeque<Notification>,
    active_notification: Option<Notification>,
    notification_icon: Option<Icon>,
    guid: Option<[u8; 16]>,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum TrayInteraction {
    Menu,
    OpenFolder,
    Notification(NotificationAction),
}

impl Context {
    fn show_next(&mut self) -> io::Result<()> {
        if self.active_notification.is_some() || self.notifications.is_empty() {
            return Ok(());
        }
        if !self.present {
            self.refresh()?;
        }
        if self.notification_icon.is_none() {
            self.notification_icon = Some(self.shell.load_icon(1, (32, 32))?);
        }
        let notification = self.notifications.front().unwrap();
        let mut data = self.data();
        data.flags = NIF_INFO | (data.flags & NIF_GUID);
        data.info = text_utf16(&notification.text);
        data.info_title = text_utf16(strings::APP_TITLE);
        data.info_flags = 4 | 0x20 | 0x80;
        data.balloon_icon = self.notification_icon.as_ref().unwrap().0;
        self.shell.notify(NIM_MODIFY, &data)?;
        self.active_notification = self.notifications.pop_front();
        Ok(())
    }
    // Explorer delivers icon callbacks with SendNotifyMessage, which GetMessageW handles
    // internally without returning; a posted wake-up lets the loop act on the request.
    fn request(&mut self, interaction: TrayInteraction) {
        self.action = Some(interaction);
        crate::platform::wake(self.window as usize);
    }
    fn finish_notification(&mut self, clicked: bool) {
        if let Some(notification) = self.active_notification.take() {
            if clicked && notification.action != NotificationAction::None {
                self.action = Some(TrayInteraction::Notification(notification.action));
            }
            unsafe { PostMessageW(self.window, WM_NOTIFICATION_NEXT, 0, 0) };
        }
    }
    fn data(&self) -> NotifyIconData {
        NotifyIconData {
            size: size_of::<NotifyIconData>() as u32,
            window: self.window,
            id: TRAY_ID,
            flags: 1 | 2 | 4 | 0x80 | self.guid.map_or(0, |_| NIF_GUID),
            callback_message: WM_TRAY_CALLBACK,
            icon: self.icon.as_ref().map_or(ptr::null_mut(), |icon| icon.0),
            tip: self.status.tooltip_utf16(),
            state: 0,
            state_mask: 0,
            info: [0; 256],
            version: 4,
            info_title: [0; 64],
            info_flags: 0,
            guid: self.guid.unwrap_or_default(),
            balloon_icon: ptr::null_mut(),
        }
    }

    fn add(&mut self) -> io::Result<()> {
        let data = self.data();
        let Err(error) = self.shell.notify(NIM_ADD, &data) else {
            return Ok(());
        };
        let Some(guid) = self.guid.take() else {
            return Err(error);
        };
        // Explorer refuses a GUID held by a crashed instance's icon or bound to another
        // path; the window and ID still identify the icon, only without a known toast name.
        let data = self.data();
        if self.shell.notify(NIM_ADD, &data).is_ok() {
            return Ok(());
        }
        self.guid = Some(guid);
        Err(error)
    }

    fn refresh(&mut self) -> io::Result<()> {
        let resource = (
            self.status.resource_id(self.shell.theme()),
            self.shell.icon_size(),
        );
        if self.resource != Some(resource) {
            let icon = self.shell.load_icon(resource.0, resource.1)?;
            self.icon = Some(icon);
            self.resource = Some(resource);
        }
        if self.present {
            let data = self.data();
            let result = self.shell.notify(NIM_MODIFY, &data);
            if result.is_ok() {
                return result;
            }
            let _ = self.shell.notify(NIM_DELETE, &data);
            self.present = false;
            return result;
        }
        self.add()?;
        let data = self.data();
        if let Err(error) = self.shell.notify(NIM_SETVERSION, &data) {
            let _ = self.shell.notify(NIM_DELETE, &data);
            return Err(error);
        }
        self.present = true;
        Ok(())
    }

    fn handle_message(&mut self, message: u32) {
        if message == self.taskbar_created {
            self.present = false;
            self.active_notification = None;
        } else if message == WM_NOTIFICATION_NEXT {
            self.last_error = self.show_next().err();
            return;
        } else if message == WM_TRAY_UPDATE {
            let pending = match self.mailbox.lock() {
                Ok(mut mailbox) => mailbox.pending.take(),
                Err(_) => {
                    self.last_error = Some(io::Error::other("Tray mailbox is poisoned"));
                    return;
                }
            };
            if let Some(status) = pending {
                self.status = status;
            }
        } else if !matches!(message, WM_SETTINGCHANGE | WM_DISPLAYCHANGE | WM_DPICHANGED) {
            return;
        }
        self.last_error = self.refresh().err();
        if self.last_error.is_none() {
            self.last_error = self.show_next().err();
        }
    }

    fn remove(&mut self) {
        let data = self.data();
        let _ = self.shell.notify(NIM_DELETE, &data);
        self.present = false;
    }
}

pub struct TrayIcon {
    context: Box<Context>,
    thread_owner: PhantomData<Rc<()>>,
    _slot: Option<identity::Slot>,
}

impl TrayIcon {
    pub fn new(status: TrayStatus) -> io::Result<Self> {
        let slot = identity::Slot::acquire();
        let guid = slot
            .as_ref()
            .zip(std::env::current_exe().ok())
            .map(|(slot, executable)| slot.guid(&executable));
        let mut tray = Self::with_shell(status, Box::new(WindowsShell), guid)?;
        tray._slot = slot;
        Ok(tray)
    }

    fn with_shell(
        status: TrayStatus,
        shell: Box<dyn Shell>,
        guid: Option<[u8; 16]>,
    ) -> io::Result<Self> {
        let class_name = wide("CiemniaTray");
        let instance = unsafe { GetModuleHandleW(ptr::null()) };
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let registered = CLASS.get_or_init(|| {
            let class = WindowClass {
                size: size_of::<WindowClass>() as u32,
                style: 8,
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
        let taskbar_name = wide("TaskbarCreated");
        let taskbar_created = unsafe { RegisterWindowMessageW(taskbar_name.as_ptr()) };
        if taskbar_created == 0 {
            return Err(io::Error::last_os_error());
        }
        let mut context = Box::new(Context {
            window: ptr::null_mut(),
            taskbar_created,
            status,
            icon: None,
            resource: None,
            shell,
            present: false,
            last_error: None,
            mailbox: Arc::new(Mutex::new(Mailbox::default())),
            action: None,
            suppress_select: None,
            click_pending: false,
            notifications: VecDeque::new(),
            active_notification: None,
            notification_icon: None,
            guid,
        });
        // Explorer and theme broadcasts do not reach message-only windows.
        let window = unsafe {
            CreateWindowExW(
                0,
                class_name.as_ptr(),
                ptr::null(),
                0x8000_0000,
                0,
                0,
                0,
                0,
                ptr::null_mut(),
                ptr::null_mut(),
                instance,
                (&mut *context as *mut Context).cast(),
            )
        };
        if window.is_null() {
            return Err(io::Error::last_os_error());
        }
        context.window = window;
        context
            .mailbox
            .lock()
            .map_err(|_| io::Error::other("Tray mailbox is poisoned"))?
            .window = window as usize;
        let mut tray = Self {
            context,
            thread_owner: PhantomData,
            _slot: None,
        };
        tray.context.last_error = tray.context.refresh().err();
        Ok(tray)
    }

    pub fn sender(&self) -> TraySender {
        TraySender(self.context.mailbox.clone())
    }

    pub fn take_error(&mut self) -> Option<io::Error> {
        self.context.last_error.take()
    }

    pub fn is_present(&self) -> bool {
        self.context.present
    }

    pub fn window(&self) -> usize {
        self.context.window as usize
    }

    /// The GUID that names this icon's toasts, or none while Explorer only knows the window.
    pub fn notification_guid(&self) -> Option<[u8; 16]> {
        self.context.guid
    }

    pub fn take_interaction(&mut self) -> Option<TrayInteraction> {
        self.context.action.take()
    }
    /// Drops menu requests made while the modal menu was open, such as WM_CONTEXTMENU
    /// following WM_RBUTTONUP, so closing the menu does not open it again.
    pub fn discard_menu_requests(&mut self) {
        unsafe { KillTimer(self.context.window, 1) };
        self.context.click_pending = false;
        if self.context.action == Some(TrayInteraction::Menu) {
            self.context.action = None;
        }
    }
    pub fn notify(&mut self, notification: Notification) -> io::Result<()> {
        push_bounded(&mut self.context.notifications, notification);
        self.context.show_next()
    }

    pub fn show_menu(
        window: usize,
        items: &[crate::tray::menu::MenuItem],
    ) -> io::Result<Option<crate::tray::menu::MenuAction>> {
        Ok(menu::Popup::new(items)?.show(window as Handle))
    }
}

impl Drop for TrayIcon {
    fn drop(&mut self) {
        let mut mailbox = self
            .context
            .mailbox
            .lock()
            .unwrap_or_else(|error| error.into_inner());
        mailbox.window = 0;
        mailbox.pending = None;
        drop(mailbox);
        unsafe { SetWindowLongPtrW(self.context.window, GWLP_USERDATA, 0) };
        self.context.remove();
        unsafe { DestroyWindow(self.context.window) };
    }
}

unsafe extern "system" fn window_proc(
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
    if message == WM_NCDESTROY {
        unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, 0) };
    }
    let context = unsafe { GetWindowLongPtrW(window, GWLP_USERDATA) } as *mut Context;
    if let Some(context) = unsafe { context.as_mut() }
        && !context.window.is_null()
    {
        if message == WM_TRAY_CALLBACK {
            let notification = lparam as u32 & 0xffff;
            if lparam as u32 >> 16 == TRAY_ID {
                match notification {
                    NIN_BALLOONUSERCLICK => context.finish_notification(true),
                    NIN_BALLOONHIDE | NIN_BALLOONTIMEOUT => context.finish_notification(false),
                    0x0203 => {
                        unsafe { KillTimer(window, 1) };
                        context.click_pending = false;
                        context.suppress_select = Some(
                            Instant::now()
                                + Duration::from_millis(u64::from(unsafe { GetDoubleClickTime() })),
                        );
                        context.request(TrayInteraction::OpenFolder);
                    }
                    0x0202 | 0x0400
                        if context
                            .suppress_select
                            .as_ref()
                            .is_some_and(|deadline| Instant::now() < *deadline) => {}
                    0x0202 | 0x0400 => {
                        context.suppress_select = None;
                        context.click_pending = true;
                        if unsafe { SetTimer(window, 1, GetDoubleClickTime(), None) } == 0 {
                            context.click_pending = false;
                            context.request(TrayInteraction::Menu);
                        }
                    }
                    0x0205 | 0x007b | 0x0401 => {
                        context.suppress_select = None;
                        context.click_pending = false;
                        unsafe { KillTimer(window, 1) };
                        context.request(TrayInteraction::Menu);
                    }
                    _ => {}
                }
            }
            return 0;
        }
        if message == 0x0113 && wparam == 1 {
            unsafe { KillTimer(window, 1) };
            if context.click_pending {
                context.click_pending = false;
                context.action = Some(TrayInteraction::Menu);
            }
            return 0;
        }
        context.handle_message(message);
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}

fn wide(value: &str) -> Vec<u16> {
    value.encode_utf16().chain(Some(0)).collect()
}

#[cfg(test)]
mod tests;
