#[cfg(test)]
mod tests;
mod win32;
use super::{Message, wake, wide};
use crate::{about_document::Document, strings};
use std::{
    cell::{Cell, RefCell},
    ffi::c_void,
    io,
    marker::PhantomData,
    ptr,
    rc::Rc,
    sync::OnceLock,
};
use win32::*;

const STYLE: u32 = 0x02cf0000;
const THEME_KEY: &str = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";

struct Context {
    owner: usize,
    closed: Cell<bool>,
    dpi: Cell<u32>,
    dark: Cell<bool>,
    brush: Cell<Handle>,
    icon: Cell<Handle>,
    small_icon: Cell<Handle>,
    heading_font: Cell<Handle>,
    font: Cell<Handle>,
    heading: Cell<Handle>,
    version: Cell<Handle>,
    body: Cell<Handle>,
    document: RefCell<Document>,
    library: Handle,
}

impl Drop for Context {
    fn drop(&mut self) {
        unsafe {
            for object in [self.brush.get(), self.heading_font.get(), self.font.get()] {
                DeleteObject(object);
            }
            DestroyIcon(self.icon.get());
            DestroyIcon(self.small_icon.get());
            FreeLibrary(self.library);
        }
    }
}

pub struct AboutWindow {
    window: Handle,
    context: Box<Context>,
    thread: PhantomData<Rc<()>>,
}

impl AboutWindow {
    pub fn new(owner: usize) -> io::Result<Self> {
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let class_name = wide("CiemniaAboutWindow");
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
                cursor: unsafe { LoadCursorW(ptr::null_mut(), ptr::without_provenance(32512)) },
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
        if let Err(code) = registered {
            return Err(io::Error::from_raw_os_error(*code));
        }
        let library =
            unsafe { LoadLibraryExW(wide("Msftedit.dll").as_ptr(), ptr::null_mut(), 0x800) };
        if library.is_null() {
            return Err(io::Error::last_os_error());
        }
        let mut context = Box::new(Context {
            owner,
            closed: Cell::new(false),
            dpi: Cell::new(96),
            dark: Cell::new(false),
            brush: Cell::new(ptr::null_mut()),
            icon: Cell::new(ptr::null_mut()),
            small_icon: Cell::new(ptr::null_mut()),
            heading_font: Cell::new(ptr::null_mut()),
            font: Cell::new(ptr::null_mut()),
            heading: Cell::new(ptr::null_mut()),
            version: Cell::new(ptr::null_mut()),
            body: Cell::new(ptr::null_mut()),
            document: RefCell::new(Document::default()),
            library,
        });
        let window = unsafe {
            CreateWindowExW(
                0,
                class_name.as_ptr(),
                wide(strings::MENU_ABOUT).as_ptr(),
                STYLE,
                i32::MIN,
                i32::MIN,
                780,
                640,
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
        let c = &result.context;
        c.heading
            .set(control(window, "STATIC", strings::MENU_ABOUT, 0, 10)?);
        c.version.set(control(
            window,
            "STATIC",
            &strings::ABOUT_VERSION
                .replace("{version}", env!("CARGO_PKG_VERSION"))
                .replace(
                    "{protocol}",
                    &ciemnia_core::protocol::PROTOCOL_VERSION.to_string(),
                ),
            0,
            11,
        )?);
        c.body.set(control(
            window,
            "RICHEDIT50W",
            "",
            0x00200000 | 4 | 0x40 | 0x800 | 0x10000,
            12,
        )?);
        c.dpi.set(unsafe { GetDpiForWindow(window) }.max(96));
        c.theme(window)?;
        c.layout(window)?;
        let s = |value| scale(value, c.dpi.get());
        let mut rect = [0, 0, s(740), s(580)];
        unsafe {
            AdjustWindowRectExForDpi(&mut rect, STYLE, 0, 0, c.dpi.get());
            let monitor = MonitorFromWindow(window, 2);
            let mut info = MonitorInfo {
                size: size_of::<MonitorInfo>() as u32,
                ..Default::default()
            };
            GetMonitorInfoW(monitor, &mut info);
            let width = (rect[2] - rect[0]).min(info.work[2] - info.work[0]);
            let height = (rect[3] - rect[1]).min(info.work[3] - info.work[1]);
            SetWindowPos(
                window,
                ptr::null_mut(),
                info.work[0] + (info.work[2] - info.work[0] - width) / 2,
                info.work[1] + (info.work[3] - info.work[1] - height) / 2,
                width,
                height,
                4,
            );
            ShowWindow(window, 5);
            SetForegroundWindow(window);
            SetFocus(c.body.get());
        }
        Ok(result)
    }

    pub fn is_closed(&self) -> bool {
        self.context.closed.get()
    }
    pub fn show(&self) {
        unsafe {
            ShowWindow(self.window, 9);
            SetForegroundWindow(self.window);
        }
    }
    pub fn close(&self) {
        if !self.is_closed() {
            unsafe { DestroyWindow(self.window) };
        }
    }
    pub fn handle_message(&self, message: &Message) -> bool {
        if message.message == 0x100
            && message.wparam == 0x1b
            && (message.window == self.window
                || unsafe { IsChild(self.window, message.window) } != 0)
        {
            self.close();
            return true;
        }
        false
    }
}

impl Drop for AboutWindow {
    fn drop(&mut self) {
        self.close();
    }
}

impl Context {
    fn theme(&self, window: Handle) -> io::Result<()> {
        self.apply_theme(window, app_dark())
    }
    fn apply_theme(&self, window: Handle, dark: bool) -> io::Result<()> {
        self.dark.set(dark);
        let brush = unsafe { CreateSolidBrush(self.background()) };
        if brush.is_null() {
            return Err(io::Error::last_os_error());
        }
        unsafe {
            DeleteObject(self.brush.replace(brush));
        }
        let value = i32::from(dark);
        unsafe {
            DwmSetWindowAttribute(window, 20, (&value as *const i32).cast(), 4);
        }
        let document =
            Document::from_markdown(include_str!("../../../../THIRD_PARTY_NOTICES.md"), dark);
        load_document(self.body.get(), &document)?;
        self.document.replace(document);
        unsafe {
            SendMessageW(self.body.get(), 0x4e1, self.dpi.get() as usize, 96);
            SendMessageW(self.body.get(), 0x443, 0, self.surface() as isize);
            InvalidateRect(window, ptr::null(), 1);
        }
        self.place(window);
        Ok(())
    }
    fn background(&self) -> u32 {
        if self.dark.get() {
            0x00202020
        } else {
            0x00f5f5f5
        }
    }
    fn surface(&self) -> u32 {
        if self.dark.get() {
            0x00282828
        } else {
            0x00ffffff
        }
    }
    fn foreground(&self) -> u32 {
        if self.dark.get() {
            0x00ebebeb
        } else {
            0x00202020
        }
    }
    fn paint(&self, dc: Handle, rect: &[i32; 4]) {
        let s = |value| scale(value, self.dpi.get());
        unsafe {
            FillRect(dc, rect, self.brush.get());
            DrawIconEx(
                dc,
                s(24),
                s(30),
                self.icon.get(),
                s(48),
                s(48),
                0,
                ptr::null_mut(),
                3,
            );
        }
    }
    fn layout(&self, window: Handle) -> io::Result<()> {
        let dpi = self.dpi.get();
        let heading_font = font(scale(24, dpi), 600)?;
        let body_font = match font(scale(15, dpi), 400) {
            Ok(font) => font,
            Err(error) => {
                unsafe {
                    DeleteObject(heading_font);
                }
                return Err(error);
            }
        };
        unsafe {
            SendMessageW(self.heading.get(), 0x30, heading_font as usize, 1);
            SendMessageW(self.version.get(), 0x30, body_font as usize, 1);
            DeleteObject(self.heading_font.replace(heading_font));
            DeleteObject(self.font.replace(body_font));
        }
        for (slot, size, kind) in [(&self.icon, 48, 1), (&self.small_icon, 16, 0)] {
            let icon = unsafe {
                LoadImageW(
                    GetModuleHandleW(ptr::null()),
                    ptr::without_provenance(1),
                    1,
                    scale(size, dpi),
                    scale(size, dpi),
                    0,
                )
            };
            if icon.is_null() {
                return Err(io::Error::last_os_error());
            }
            unsafe {
                SendMessageW(window, 0x80, kind, icon as isize);
                DestroyIcon(slot.replace(icon));
            }
        }
        // Rich Edit uses point sizes; explicit zoom follows per-monitor DPI after a move.
        unsafe {
            SendMessageW(self.body.get(), 0x4e1, dpi as usize, 96);
        }
        self.place(window);
        Ok(())
    }
    fn place(&self, window: Handle) {
        let s = |value| scale(value, self.dpi.get());
        let mut rect = [0; 4];
        unsafe {
            GetClientRect(window, &mut rect);
            MoveWindow(
                self.heading.get(),
                s(92),
                s(24),
                (rect[2] - s(116)).max(0),
                s(34),
                1,
            );
            MoveWindow(
                self.version.get(),
                s(92),
                s(62),
                (rect[2] - s(116)).max(0),
                s(24),
                1,
            );
            MoveWindow(
                self.body.get(),
                s(24),
                s(112),
                (rect[2] - s(48)).max(0),
                (rect[3] - s(136)).max(0),
                1,
            );
            let mut body = [0; 4];
            GetClientRect(self.body.get(), &mut body);
            let content = [20, 16, (body[2] - 20).max(20), (body[3] - 16).max(16)];
            SendMessageW(
                self.body.get(),
                0xb3,
                0,
                (&content as *const [i32; 4]) as isize,
            );
            InvalidateRect(window, ptr::null(), 1);
        }
    }
    fn open_link(&self, link: &LinkNotification) -> bool {
        if link.header.window != self.body.get()
            || link.header.code != 0x70b
            || link.message != 0x202
        {
            return false;
        }
        let Some(url) = self
            .document
            .borrow()
            .links
            .iter()
            .find(|item| item.start == link.range.start && item.end == link.range.end)
            .map(|destination| wide(&destination.url))
        else {
            return false;
        };
        unsafe {
            ShellExecuteW(
                self.owner as Handle,
                wide("open").as_ptr(),
                url.as_ptr(),
                ptr::null(),
                ptr::null(),
                1,
            );
        }
        true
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
        unsafe {
            SetWindowLongPtrW(window, GWLP_USERDATA, context as isize);
        }
        return unsafe { DefWindowProcW(window, message, wparam, lparam) };
    }
    let pointer = unsafe { GetWindowLongPtrW(window, GWLP_USERDATA) } as *const Context;
    if let Some(c) = unsafe { pointer.as_ref() } {
        match message {
            5 => {
                c.place(window);
                return 0;
            }
            0x2e0 => {
                c.dpi.set((wparam & 0xffff) as u32);
                let _ = c.layout(window);
                let rect = unsafe { &*(lparam as *const [i32; 4]) };
                unsafe {
                    SetWindowPos(
                        window,
                        ptr::null_mut(),
                        rect[0],
                        rect[1],
                        rect[2] - rect[0],
                        rect[3] - rect[1],
                        4,
                    );
                }
                return 0;
            }
            0x1a => {
                let _ = c.theme(window);
            }
            0xf => {
                let mut paint = Paint::default();
                unsafe {
                    let dc = BeginPaint(window, &mut paint);
                    c.paint(dc, &paint.rect);
                    EndPaint(window, &paint);
                }
                return 0;
            }
            0x318 => {
                let mut rect = [0; 4];
                unsafe {
                    GetClientRect(window, &mut rect);
                }
                c.paint(wparam as Handle, &rect);
                return 0;
            }
            0x138 => {
                unsafe {
                    SetBkMode(wparam as Handle, 1);
                    SetTextColor(wparam as Handle, c.foreground());
                }
                return c.brush.get() as isize;
            }
            0x4e if lparam != 0 => {
                let header = unsafe { ptr::read_unaligned(lparam as *const NotificationHeader) };
                if header.code == 0x70b
                    && c.open_link(&unsafe {
                        ptr::read_unaligned(lparam as *const LinkNotification)
                    })
                {
                    return 1;
                }
            }
            WM_NCDESTROY => {
                c.closed.set(true);
                unsafe {
                    SetWindowLongPtrW(window, GWLP_USERDATA, 0);
                }
                wake(c.owner);
            }
            _ => {}
        }
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}

fn control(window: Handle, class: &str, text: &str, style: u32, id: usize) -> io::Result<Handle> {
    let handle = unsafe {
        CreateWindowExW(
            0,
            wide(class).as_ptr(),
            wide(text).as_ptr(),
            0x50000000 | style,
            0,
            0,
            0,
            0,
            window,
            id as Handle,
            GetModuleHandleW(ptr::null()),
            ptr::null_mut(),
        )
    };
    if handle.is_null() {
        Err(io::Error::last_os_error())
    } else {
        Ok(handle)
    }
}
fn scale(value: i32, dpi: u32) -> i32 {
    (i64::from(value) * i64::from(dpi) / 96) as i32
}
fn font(height: i32, weight: i32) -> io::Result<Handle> {
    let handle = unsafe {
        CreateFontW(
            -height,
            0,
            0,
            0,
            weight,
            0,
            0,
            0,
            1,
            0,
            0,
            5,
            0,
            wide("Segoe UI").as_ptr(),
        )
    };
    if handle.is_null() {
        Err(io::Error::last_os_error())
    } else {
        Ok(handle)
    }
}
fn app_dark() -> bool {
    let mut value = 1u32;
    let mut size = 4;
    let result = unsafe {
        RegGetValueW(
            0x80000001usize as Handle,
            wide(THEME_KEY).as_ptr(),
            wide("AppsUseLightTheme").as_ptr(),
            0x10,
            ptr::null_mut(),
            (&mut value as *mut u32).cast(),
            &mut size,
        )
    };
    result == 0 && value == 0
}

fn load_document(body: Handle, document: &Document) -> io::Result<()> {
    let mut input = document.rtf.as_bytes();
    let mut stream = EditStream {
        cookie: (&mut input as *mut &[u8]) as usize,
        error: 0,
        callback: stream_in,
    };
    unsafe {
        SendMessageW(body, 0x449, 2, (&mut stream as *mut EditStream) as isize);
    }
    if stream.error != 0 {
        return Err(io::Error::from_raw_os_error(stream.error as i32));
    }
    for link in &document.links {
        let range = Range {
            start: link.start,
            end: link.end,
        };
        let format = CharacterFormat {
            size: size_of::<CharacterFormat>() as u32,
            mask: 0x20,
            effects: 0x20,
            ..Default::default()
        };
        unsafe {
            SendMessageW(body, 0x437, 0, (&range as *const Range) as isize);
            SendMessageW(body, 0x444, 1, (&format as *const CharacterFormat) as isize);
        }
    }
    unsafe {
        SendMessageW(body, 0xb1, 0, 0);
        SendMessageW(body, 0x445, 0, 0);
        SendMessageW(body, 0x435, 0, 0x04000000);
        SendMessageW(body, 0x4cc, 32, 32);
    }
    Ok(())
}

unsafe extern "system" fn stream_in(
    cookie: usize,
    buffer: *mut u8,
    size: i32,
    copied: *mut i32,
) -> u32 {
    let input = unsafe { &mut *(cookie as *mut &[u8]) };
    let count = input.len().min(size.max(0) as usize);
    unsafe {
        ptr::copy_nonoverlapping(input.as_ptr(), buffer, count);
        *copied = count as i32;
    }
    *input = &input[count..];
    0
}
