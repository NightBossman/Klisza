use super::*;
use std::{fs, path::PathBuf};

#[link(name = "user32")]
unsafe extern "system" {
    fn GetWindowTextLengthW(window: Handle) -> i32;
    fn GetWindowTextW(window: Handle, text: *mut u16, size: i32) -> i32;
    fn GetWindowRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    fn MapWindowPoints(from: Handle, to: Handle, points: *mut [i32; 4], count: u32) -> i32;
    fn SetThreadDpiAwarenessContext(context: Handle) -> Handle;
}
#[link(name = "gdi32")]
unsafe extern "system" {
    fn CreateCompatibleDC(dc: Handle) -> Handle;
    fn DeleteDC(dc: Handle) -> i32;
    fn SelectObject(dc: Handle, object: Handle) -> Handle;
    fn CreateDIBSection(
        dc: Handle,
        info: *const u32,
        usage: u32,
        bits: *mut *mut u32,
        section: Handle,
        offset: u32,
    ) -> Handle;
    fn GdiFlush() -> i32;
    fn SaveDC(dc: Handle) -> i32;
    fn RestoreDC(dc: Handle, saved: i32) -> i32;
    fn SetViewportOrgEx(dc: Handle, x: i32, y: i32, previous: *mut [i32; 2]) -> i32;
    fn IntersectClipRect(dc: Handle, left: i32, top: i32, right: i32, bottom: i32) -> i32;
}

fn text(window: Handle) -> String {
    let length = unsafe { GetWindowTextLengthW(window) };
    let mut buffer = vec![0; length as usize + 1];
    let length = unsafe { GetWindowTextW(window, buffer.as_mut_ptr(), buffer.len() as i32) };
    String::from_utf16(&buffer[..length as usize])
        .unwrap()
        .replace("\r\n", "\r")
}

#[test]
fn native_about_has_title_icons_readonly_formatted_licenses_and_exact_link_ranges() {
    let window = AboutWindow::new(0).unwrap();
    let c = &window.context;
    assert_eq!(text(window.window), strings::MENU_ABOUT);
    assert_eq!(text(c.heading.get()), strings::MENU_ABOUT);
    assert!(text(c.version.get()).contains(env!("CARGO_PKG_VERSION")));
    assert!(text(c.version.get()).contains(&ciemnia_core::protocol::PROTOCOL_VERSION.to_string()));
    assert_ne!(unsafe { SendMessageW(window.window, 0x7f, 0, 0) }, 0);
    assert_ne!(unsafe { SendMessageW(window.window, 0x7f, 1, 0) }, 0);
    let actual = text(c.body.get());
    assert_eq!(
        actual.trim_end_matches('\r'),
        c.document.borrow().text.trim_end_matches('\r')
    );
    assert!(!actual.contains("|---"));
    assert!(!actual.contains("]("));
    assert_ne!(unsafe { GetWindowLongPtrW(c.body.get(), -16) } & 0x800, 0);
    unsafe {
        SendMessageW(c.body.get(), 0x102, b'x' as usize, 0);
    }
    assert_eq!(text(c.body.get()), actual);
    let range = Range { start: 0, end: 1 };
    let mut format = CharacterFormat {
        size: size_of::<CharacterFormat>() as u32,
        ..Default::default()
    };
    unsafe {
        SendMessageW(c.body.get(), 0x437, 0, (&range as *const Range) as isize);
        SendMessageW(
            c.body.get(),
            0x43a,
            1,
            (&mut format as *mut CharacterFormat) as isize,
        );
    }
    assert_eq!(format.height, 340);
    assert_ne!(format.effects & 1, 0);
    let document = c.document.borrow();
    let units: Vec<_> = document.text.encode_utf16().collect();
    for link in &document.links {
        let range = Range {
            start: link.start,
            end: link.end,
        };
        let mut buffer = vec![0u16; (link.end - link.start) as usize + 1];
        unsafe {
            SendMessageW(c.body.get(), 0x437, 0, (&range as *const Range) as isize);
            SendMessageW(c.body.get(), 0x43e, 0, buffer.as_mut_ptr() as isize);
            SendMessageW(
                c.body.get(),
                0x43a,
                1,
                (&mut format as *mut CharacterFormat) as isize,
            );
        }
        assert_eq!(
            &buffer[..buffer.len() - 1],
            &units[link.start as usize..link.end as usize]
        );
        assert_ne!(format.effects & 0x20, 0, "Missing hyperlink {}", link.url);
    }
    drop(document);
    window.close();
    assert!(window.is_closed());
    assert_eq!(size_of::<EditStream>(), 20);
    assert_eq!(size_of::<LinkNotification>(), 52);
}

#[test]
fn native_about_renders_both_themes_at_four_dpi_scales_and_closes_on_escape() {
    struct DpiContext(Handle);
    impl Drop for DpiContext {
        fn drop(&mut self) {
            unsafe {
                SetThreadDpiAwarenessContext(self.0);
            }
        }
    }
    let _dpi_context = DpiContext(unsafe { SetThreadDpiAwarenessContext((-4isize) as Handle) });
    let window = AboutWindow::new(0).unwrap();
    window.context.apply_theme(window.window, false).unwrap();
    capture(&window, 0, false);
    for dpi in [96, 120, 144, 192] {
        window.context.dpi.set(dpi);
        window.context.layout(window.window).unwrap();
        unsafe {
            SetWindowPos(
                window.window,
                ptr::null_mut(),
                0,
                0,
                scale(780, dpi),
                scale(640, dpi),
                4,
            );
        }
        for dark in [false, true] {
            window.context.apply_theme(window.window, dark).unwrap();
            let mut numerator = 0i32;
            let mut denominator = 0i32;
            unsafe {
                SendMessageW(
                    window.context.body.get(),
                    0x4e0,
                    (&mut numerator as *mut i32) as usize,
                    (&mut denominator as *mut i32) as isize,
                );
            }
            assert_eq!(numerator * 96, denominator * dpi as i32);
            assert!(text(window.context.body.get()).contains("Lucide"));
            capture(&window, dpi, dark);
        }
    }
    assert!(window.handle_message(&Message {
        window: window.context.body.get(),
        message: 0x100,
        wparam: 0x1b,
        ..Default::default()
    }));
    assert!(window.is_closed());
}

fn capture(window: &AboutWindow, dpi: u32, dark: bool) {
    let mut rect = [0; 4];
    unsafe {
        GetClientRect(window.window, &mut rect);
    }
    let width = rect[2];
    let height = rect[3];
    let dc = unsafe { CreateCompatibleDC(ptr::null_mut()) };
    assert!(!dc.is_null());
    let header = [
        40,
        width as u32,
        (-height) as u32,
        1 | (32 << 16),
        0,
        0,
        0,
        0,
        0,
        0,
    ];
    let mut pixels = ptr::null_mut();
    let bitmap =
        unsafe { CreateDIBSection(dc, header.as_ptr(), 0, &mut pixels, ptr::null_mut(), 0) };
    assert!(!bitmap.is_null());
    let previous = unsafe { SelectObject(dc, bitmap) };
    window.context.paint(dc, &rect);
    for child in [
        window.context.heading.get(),
        window.context.version.get(),
        window.context.body.get(),
    ] {
        let mut child_rect = [0; 4];
        unsafe {
            GetWindowRect(child, &mut child_rect);
            MapWindowPoints(ptr::null_mut(), window.window, &mut child_rect, 2);
            let saved = SaveDC(dc);
            SetViewportOrgEx(dc, child_rect[0], child_rect[1], ptr::null_mut());
            IntersectClipRect(
                dc,
                0,
                0,
                child_rect[2] - child_rect[0],
                child_rect[3] - child_rect[1],
            );
            SendMessageW(child, 0x317, dc as usize, 0xe);
            RestoreDC(dc, saved);
        }
    }
    unsafe {
        GdiFlush();
    }
    let pixels = unsafe { std::slice::from_raw_parts(pixels, (width * height) as usize) };
    assert_eq!(
        pixels[(height - 4) as usize * width as usize + 4] & 0xffffff,
        window.context.background(),
        "DPI {dpi}, dark {dark}, width {width}, height {height}"
    );
    assert!(
        pixels
            .iter()
            .any(|pixel| pixel & 0xffffff == window.context.foreground())
    );
    if let Some(root) = std::env::var_os("CIEMNIA_ABOUT_RENDER_DIR") {
        let root = PathBuf::from(root);
        fs::create_dir_all(&root).unwrap();
        let bytes: Vec<_> = pixels
            .iter()
            .flat_map(|pixel| (pixel | 0xff000000).to_le_bytes())
            .collect();
        let mut file = b"BM".to_vec();
        file.extend_from_slice(&(54 + bytes.len() as u32).to_le_bytes());
        file.extend_from_slice(&[0; 4]);
        file.extend_from_slice(&54u32.to_le_bytes());
        for value in header {
            file.extend_from_slice(&value.to_le_bytes());
        }
        file.extend_from_slice(&bytes);
        fs::write(
            root.join(format!(
                "about-{dpi}-{}.bmp",
                if dark { "dark" } else { "light" }
            )),
            file,
        )
        .unwrap();
    }
    unsafe {
        SelectObject(dc, previous);
        DeleteObject(bitmap);
        DeleteDC(dc);
    }
}
