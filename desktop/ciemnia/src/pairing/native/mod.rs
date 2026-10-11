mod countdown_text;
#[cfg(test)]
mod render_tests;
#[cfg(test)]
mod tests;
mod win32;
use super::{PairingQr, countdown, scale, seconds_left};
use crate::{
    platform::{Message, wake, wide},
    strings,
};
use std::{cell::Cell, io, marker::PhantomData, ptr, rc::Rc, sync::OnceLock, time::Instant};
use win32::*;

const STYLE: u32 = 0x02c80000;
const TIMER: usize = 1;
const CANCEL: usize = 2;
const THEME_KEY: &str = "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize";

struct Object(Handle);
impl Drop for Object {
    fn drop(&mut self) {
        unsafe { DeleteObject(self.0) };
    }
}
struct Icon(Handle);
impl Drop for Icon {
    fn drop(&mut self) {
        unsafe { DestroyIcon(self.0) };
    }
}
struct Context {
    owner: usize,
    qr: PairingQr,
    deadline: Instant,
    closed: Cell<bool>,
    dpi: Cell<u32>,
    dark: Cell<bool>,
    mica: Cell<bool>,
    background: Cell<Handle>,
    title: Cell<Handle>,
    instruction: Cell<Handle>,
    details: Cell<Handle>,
    remaining: Cell<Handle>,
    cancel: Cell<Handle>,
    font: Cell<Handle>,
    heading_font: Cell<Handle>,
    icon: Cell<Handle>,
    seconds: Cell<u64>,
    scroll: Cell<i32>,
    viewport: Cell<i32>,
}
impl Drop for Context {
    fn drop(&mut self) {
        drop(Object(self.background.get()));
        drop(Object(self.font.get()));
        drop(Object(self.heading_font.get()));
        drop(Icon(self.icon.get()));
        unsafe { BufferedPaintUnInit() };
    }
}

pub struct PairingWindow {
    window: Handle,
    context: Box<Context>,
    thread: PhantomData<Rc<()>>,
}
impl PairingWindow {
    pub fn new(owner: usize, uri: &str, details: &str, deadline: Instant) -> io::Result<Self> {
        let qr = PairingQr::new(uri)?;
        if seconds_left(deadline, Instant::now()) == 0 {
            return Err(io::Error::other("Pairing session has expired"));
        }
        static CLASS: OnceLock<Result<(), i32>> = OnceLock::new();
        let class_name = wide("CiemniaPairingWindow");
        let instance = unsafe { GetModuleHandleW(ptr::null()) };
        let registered = CLASS.get_or_init(|| {
            let class = WindowClass {
                size: size_of::<WindowClass>() as u32,
                style: 3,
                procedure: Some(procedure),
                class_extra: 0,
                window_extra: 0,
                instance,
                icon: ptr::null_mut(),
                cursor: unsafe { LoadCursorW(ptr::null_mut(), 32512usize as *const u16) },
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
        if unsafe { BufferedPaintInit() } < 0 {
            return Err(io::Error::other("Buffered painting unavailable"));
        }
        let mut context = Box::new(Context {
            owner,
            qr,
            deadline,
            closed: Cell::new(false),
            dpi: Cell::new(96),
            dark: Cell::new(false),
            mica: Cell::new(false),
            background: Cell::new(ptr::null_mut()),
            title: Cell::new(ptr::null_mut()),
            instruction: Cell::new(ptr::null_mut()),
            details: Cell::new(ptr::null_mut()),
            remaining: Cell::new(ptr::null_mut()),
            cancel: Cell::new(ptr::null_mut()),
            font: Cell::new(ptr::null_mut()),
            heading_font: Cell::new(ptr::null_mut()),
            icon: Cell::new(ptr::null_mut()),
            seconds: Cell::new(seconds_left(deadline, Instant::now())),
            scroll: Cell::new(0),
            viewport: Cell::new(0),
        });
        let mut cursor = [0; 2];
        unsafe { GetCursorPos(&mut cursor) };
        let point = Point {
            x: cursor[0],
            y: cursor[1],
        };
        let window = unsafe {
            CreateWindowExW(
                8,
                class_name.as_ptr(),
                wide(strings::PAIR_TITLE).as_ptr(),
                STYLE,
                point.x,
                point.y,
                100,
                100,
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
        c.title
            .set(control(window, "STATIC", strings::PAIR_TITLE, 0, 10)?);
        c.instruction
            .set(control(window, "STATIC", strings::PAIR_INSTRUCTION, 0, 11)?);
        // A read-only multiline edit keeps every adapter address accessible without growing the dialog.
        c.details.set(control(
            window,
            "EDIT",
            details,
            4 | 0x40 | 0x800 | 0x00200000 | 0x10000,
            12,
        )?);
        c.remaining.set(control(
            window,
            "STATIC",
            &countdown(c.seconds.get()),
            0x0d,
            13,
        )?);
        c.cancel.set(control(
            window,
            "BUTTON",
            strings::PAIR_CANCEL,
            0x10001,
            CANCEL,
        )?);
        c.dpi.set(unsafe { GetDpiForWindow(window) }.max(96));
        c.theme(window);
        c.layout(window)?;
        let mut monitor = MonitorInfo {
            size: size_of::<MonitorInfo>() as u32,
            monitor: [0; 4],
            work: [0; 4],
            flags: 0,
        };
        unsafe {
            if GetMonitorInfoW(MonitorFromPoint(point, 2), &mut monitor) != 0 {
                let mut rect = [0; 4];
                GetWindowRect(window, &mut rect);
                let w = rect[2] - rect[0];
                let h = rect[3] - rect[1];
                SetWindowPos(
                    window,
                    -1isize as Handle,
                    monitor.work[0] + (monitor.work[2] - monitor.work[0] - w) / 2,
                    monitor.work[1] + (monitor.work[3] - monitor.work[1] - h) / 2,
                    w,
                    h,
                    0x10,
                );
            }
            if SetTimer(window, TIMER, 1000, None) == 0 {
                return Err(io::Error::last_os_error());
            }
            ShowWindow(window, 5);
            SetForegroundWindow(window);
            SetFocus(c.cancel.get());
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
    pub fn activate(&self) {
        unsafe {
            SetForegroundWindow(self.window);
            SetFocus(self.context.cancel.get());
        }
    }
    pub fn handle_message(&self, message: &Message) -> bool {
        let belongs = message.window == self.window
            || [self.context.cancel.get(), self.context.details.get()].contains(&message.window);
        if belongs && message.message == 0x100 {
            match message.wparam {
                0x1b => {
                    self.close();
                    return true;
                }
                0x0d if message.window != self.context.details.get() => {
                    self.close();
                    return true;
                }
                9 => {
                    let next = if message.window == self.context.details.get() {
                        self.context.cancel.get()
                    } else {
                        self.context.details.get()
                    };
                    unsafe { SetFocus(next) };
                    self.context.reveal(self.window, next);
                    return true;
                }
                _ => {}
            }
        }
        false
    }
}
impl Drop for PairingWindow {
    fn drop(&mut self) {
        self.close();
    }
}

fn control(parent: Handle, class: &str, text: &str, style: u32, id: usize) -> io::Result<Handle> {
    let handle = unsafe {
        CreateWindowExW(
            0,
            wide(class).as_ptr(),
            wide(text).as_ptr(),
            0x50000000 | style,
            0,
            0,
            1,
            1,
            parent,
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

impl Context {
    fn colors(&self) -> (u32, u32) {
        if self.dark.get() {
            (0x202020, 0xf0f0f0)
        } else {
            (0xf3f3f3, 0x191919)
        }
    }
    fn theme(&self, window: Handle) {
        self.apply_theme(window, app_dark(THEME_KEY));
    }
    fn apply_theme(&self, window: Handle, dark_mode: bool) {
        self.dark.set(dark_mode);
        let (background, _) = self.colors();
        let brush = unsafe { CreateSolidBrush(background) };
        if !brush.is_null() {
            drop(Object(self.background.replace(brush)));
        }
        let dark = i32::from(self.dark.get());
        let backdrop = 2i32;
        unsafe {
            DwmSetWindowAttribute(window, 20, (&dark as *const i32).cast(), 4);
            let mica = DwmSetWindowAttribute(window, 38, (&backdrop as *const i32).cast(), 4) >= 0
                && DwmExtendFrameIntoClientArea(window, &[-1; 4]) >= 0;
            self.mica.set(mica);
            InvalidateRect(window, ptr::null(), 1);
            for child in [
                self.title.get(),
                self.instruction.get(),
                self.details.get(),
                self.remaining.get(),
            ] {
                if !child.is_null() {
                    InvalidateRect(child, ptr::null(), 1);
                }
            }
        }
    }
    fn dimensions(&self) -> (i32, i32, i32) {
        let dpi = self.dpi.get();
        let panel = self.qr.pixel_size(dpi) + scale(24, dpi);
        let width = scale(460, dpi).max(panel + scale(48, dpi));
        (width, panel + scale(320, dpi), panel)
    }
    fn layout(&self, window: Handle) -> io::Result<()> {
        let dpi = self.dpi.get();
        let s = |value| scale(value, dpi);
        let font = create_font(s(16), 400)?;
        let heading = create_font(s(24), 600)?;
        let icon = unsafe {
            LoadImageW(
                GetModuleHandleW(ptr::null()),
                ptr::without_provenance(1),
                1,
                s(32),
                s(32),
                0,
            )
        };
        if icon.is_null() {
            return Err(io::Error::last_os_error());
        }
        let (width, height, panel) = self.dimensions();
        let mut rect = [0, 0, width, height];
        let old_font = Object(self.font.replace(font.0));
        std::mem::forget(font);
        let old_heading = Object(self.heading_font.replace(heading.0));
        std::mem::forget(heading);
        drop(Icon(self.icon.replace(icon)));
        unsafe {
            AdjustWindowRectExForDpi(&mut rect, STYLE, 0, 8, dpi);
            let mut monitor = MonitorInfo {
                size: size_of::<MonitorInfo>() as u32,
                monitor: [0; 4],
                work: [0; 4],
                flags: 0,
            };
            let mut outer_height = rect[3] - rect[1];
            if GetMonitorInfoW(MonitorFromWindow(window, 2), &mut monitor) != 0 {
                outer_height = outer_height.min(monitor.work[3] - monitor.work[1]);
            }
            SetWindowPos(
                window,
                ptr::null_mut(),
                0,
                0,
                rect[2] - rect[0],
                outer_height,
                0x16,
            );
            let mut client = [0; 4];
            GetClientRect(window, &mut client);
            self.viewport.set(client[3]);
            self.scroll
                .set(self.scroll.get().min((height - client[3]).max(0)));
            ShowScrollBar(window, 1, i32::from(client[3] < height));
            SetScrollInfo(
                window,
                1,
                &ScrollInfo {
                    size: size_of::<ScrollInfo>() as u32,
                    mask: 7,
                    min: 0,
                    max: height - 1,
                    page: client[3] as u32,
                    position: self.scroll.get(),
                    track: 0,
                },
                1,
            );
            let below = s(72) + panel;
            for (handle, x, y, w, h) in [
                (self.title.get(), s(68), s(24), width - s(92), s(36)),
                (
                    self.instruction.get(),
                    s(24),
                    below + s(20),
                    width - s(48),
                    s(48),
                ),
                (
                    self.details.get(),
                    s(24),
                    below + s(80),
                    width - s(48),
                    s(64),
                ),
                (self.remaining.get(), s(24), below + s(160), s(100), s(32)),
                (
                    self.cancel.get(),
                    width - s(152),
                    below + s(160),
                    s(128),
                    s(48),
                ),
            ] {
                SetWindowPos(
                    handle,
                    ptr::null_mut(),
                    x,
                    y - self.scroll.get(),
                    w,
                    h,
                    0x14,
                );
                SendMessageW(handle, 0x30, self.font.get() as usize, 1);
            }
            SendMessageW(self.title.get(), 0x30, self.heading_font.get() as usize, 1);
            SendMessageW(
                self.remaining.get(),
                0x30,
                self.heading_font.get() as usize,
                1,
            );
            SendMessageW(window, 0x80, 0, icon as isize);
            SendMessageW(window, 0x80, 1, icon as isize);
            InvalidateRect(window, ptr::null(), 1);
        }
        drop(old_font);
        drop(old_heading);
        Ok(())
    }
    fn scroll_to(&self, window: Handle, position: i32) {
        let maximum = (self.dimensions().1 - self.viewport.get()).max(0);
        self.scroll.set(position.clamp(0, maximum));
        let _ = self.layout(window);
    }
    fn reveal(&self, window: Handle, child: Handle) {
        let below = scale(72, self.dpi.get()) + self.dimensions().2;
        let (top, height) = if child == self.cancel.get() {
            (
                below + scale(160, self.dpi.get()),
                scale(48, self.dpi.get()),
            )
        } else {
            (below + scale(80, self.dpi.get()), scale(64, self.dpi.get()))
        };
        if top < self.scroll.get() {
            self.scroll_to(window, top);
        } else if top + height > self.scroll.get() + self.viewport.get() {
            self.scroll_to(window, top + height - self.viewport.get());
        }
    }
    fn tick(&self, window: Handle, now: Instant) {
        let seconds = seconds_left(self.deadline, now);
        if seconds == 0 {
            unsafe { DestroyWindow(window) };
        } else if self.seconds.replace(seconds) != seconds {
            unsafe { SetWindowTextW(self.remaining.get(), wide(&countdown(seconds)).as_ptr()) };
        }
    }
    fn paint(&self, window: Handle, target: Handle) {
        let mut rect = [0; 4];
        unsafe { GetClientRect(window, &mut rect) };
        let mut dc = ptr::null_mut();
        let buffer = unsafe { BeginBufferedPaint(target, &rect, 2, ptr::null(), &mut dc) };
        if buffer.is_null() {
            self.draw(target, rect);
            return;
        }
        self.draw(dc, rect);
        let mut bits = ptr::null_mut();
        let mut stride = 0;
        if unsafe { GetBufferedPaintBits(buffer, &mut bits, &mut stride) } >= 0 && !bits.is_null() {
            let (background, _) = self.colors();
            for y in 0..rect[3] {
                for x in 0..rect[2] {
                    let pixel = unsafe { &mut *bits.offset((y * stride + x) as isize) };
                    if self.mica.get() && *pixel & 0xffffff == background {
                        *pixel = 0;
                    } else {
                        *pixel |= 0xff000000;
                    }
                }
            }
        }
        unsafe { EndBufferedPaint(buffer, 1) };
    }
    fn draw(&self, dc: Handle, rect: [i32; 4]) {
        let dpi = self.dpi.get();
        let s = |value| scale(value, dpi);
        let (_, _, panel) = self.dimensions();
        let left = (rect[2] - panel) / 2;
        let top = s(72) - self.scroll.get();
        unsafe {
            FillRect(dc, &rect, self.background.get());
            let old_brush = SelectObject(dc, GetStockObject(0));
            let old_pen = SelectObject(dc, GetStockObject(8));
            RoundRect(dc, left, top, left + panel, top + panel, s(32), s(32));
            SelectObject(dc, old_pen);
            SelectObject(dc, old_brush);
            let unit = self.qr.pixel_size(dpi) / self.qr.modules();
            for y in 0..self.qr.modules() {
                for x in 0..self.qr.modules() {
                    if self.qr.dark(x, y) {
                        let px = left + s(12) + x * unit;
                        let py = top + s(12) + y * unit;
                        FillRect(dc, &[px, py, px + unit, py + unit], GetStockObject(4));
                    }
                }
            }
            DrawIconEx(
                dc,
                s(24),
                s(24) - self.scroll.get(),
                self.icon.get(),
                s(32),
                s(32),
                0,
                ptr::null_mut(),
                3,
            );
        }
    }
}

fn create_font(height: i32, weight: i32) -> io::Result<Object> {
    let font = named_font(height, weight, "Segoe UI Variable Text")?;
    let dc = unsafe { GetDC(ptr::null_mut()) };
    if !dc.is_null() {
        let mut name = [0u16; 64];
        let previous = unsafe { SelectObject(dc, font.0) };
        let length = unsafe { GetTextFaceW(dc, name.len() as i32, name.as_mut_ptr()) };
        unsafe {
            SelectObject(dc, previous);
            ReleaseDC(ptr::null_mut(), dc);
        }
        if length > 0
            && String::from_utf16_lossy(&name[..length as usize]).starts_with("Segoe UI Variable")
        {
            return Ok(font);
        }
    }
    named_font(height, weight, "Segoe UI")
}
fn named_font(height: i32, weight: i32, face: &str) -> io::Result<Object> {
    let font = unsafe {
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
            wide(face).as_ptr(),
        )
    };
    if font.is_null() {
        Err(io::Error::last_os_error())
    } else {
        Ok(Object(font))
    }
}
fn app_dark(subkey: &str) -> bool {
    let mut value = 1u32;
    let mut size = 4u32;
    let result = unsafe {
        RegGetValueW(
            0x80000001u32 as i32 as isize as Handle,
            wide(subkey).as_ptr(),
            wide("AppsUseLightTheme").as_ptr(),
            0x10,
            ptr::null_mut(),
            (&mut value as *mut u32).cast(),
            &mut size,
        )
    };
    result == 0 && size == 4 && value == 0
}

unsafe extern "system" fn procedure(
    window: Handle,
    message: u32,
    wparam: usize,
    lparam: isize,
) -> isize {
    if message == WM_NCCREATE {
        let context = unsafe { *(lparam as *const *mut std::ffi::c_void) };
        unsafe { SetWindowLongPtrW(window, GWLP_USERDATA, context as isize) };
        return 1;
    }
    let pointer = unsafe { GetWindowLongPtrW(window, GWLP_USERDATA) } as *const Context;
    if let Some(c) = unsafe { pointer.as_ref() } {
        match message {
            0x2b if wparam == 13 => {
                if let Some(item) = unsafe { (lparam as *const DrawItem).as_ref() }
                    && item.window == c.remaining.get()
                {
                    countdown_text::draw(
                        item.dc,
                        c.heading_font.get(),
                        item.rect,
                        &countdown(c.seconds.get()),
                        c.colors(),
                    );
                    return 1;
                }
            }
            0x0f => {
                let mut paint = Paint::default();
                let dc = unsafe { BeginPaint(window, &mut paint) };
                c.paint(window, dc);
                unsafe { EndPaint(window, &paint) };
                return 0;
            }
            0x14 => return 1,
            0x138 | 0x133 => {
                let (background, foreground) = c.colors();
                unsafe {
                    SetTextColor(wparam as Handle, foreground);
                    SetBkColor(wparam as Handle, background);
                }
                return c.background.get() as isize;
            }
            0x113 if wparam == TIMER => {
                c.tick(window, Instant::now());
                return 0;
            }
            0x115 => {
                let step = scale(40, c.dpi.get());
                let mut info = ScrollInfo {
                    size: size_of::<ScrollInfo>() as u32,
                    mask: 0x10,
                    min: 0,
                    max: 0,
                    page: 0,
                    position: 0,
                    track: 0,
                };
                unsafe { GetScrollInfo(window, 1, &mut info) };
                let next = match wparam & 0xffff {
                    0 => c.scroll.get() - step,
                    1 => c.scroll.get() + step,
                    2 => c.scroll.get() - c.viewport.get(),
                    3 => c.scroll.get() + c.viewport.get(),
                    4 | 5 => info.track,
                    6 => 0,
                    7 => c.dimensions().1,
                    _ => c.scroll.get(),
                };
                c.scroll_to(window, next);
                return 0;
            }
            0x20a => {
                let delta = (wparam >> 16) as i16 as i32;
                c.scroll_to(
                    window,
                    c.scroll.get() - delta * scale(40, c.dpi.get()) / 120,
                );
                return 0;
            }
            0x111 if wparam & 0xffff == CANCEL => {
                unsafe { DestroyWindow(window) };
                return 0;
            }
            0x1a | 0x31e => {
                c.theme(window);
                return 0;
            }
            0x2e0 => {
                c.dpi.set((wparam as u32 & 0xffff).clamp(96, 768));
                let rect = unsafe { *(lparam as *const [i32; 4]) };
                unsafe { SetWindowPos(window, ptr::null_mut(), rect[0], rect[1], 0, 0, 0x15) };
                if c.layout(window).is_err() {
                    unsafe { DestroyWindow(window) };
                }
                return 0;
            }
            WM_NCDESTROY => {
                unsafe {
                    KillTimer(window, TIMER);
                    SetWindowLongPtrW(window, GWLP_USERDATA, 0);
                }
                c.closed.set(true);
                wake(c.owner);
            }
            _ => {}
        }
    }
    unsafe { DefWindowProcW(window, message, wparam, lparam) }
}
