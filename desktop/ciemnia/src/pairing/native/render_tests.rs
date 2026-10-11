use super::*;
use std::{fs, path::PathBuf, time::Duration};

#[link(name = "gdi32")]
unsafe extern "system" {
    fn CreateCompatibleDC(dc: Handle) -> Handle;
    fn DeleteDC(dc: Handle) -> i32;
    fn CreateDIBSection(
        dc: Handle,
        info: *const u32,
        usage: u32,
        bits: *mut *mut u32,
        section: Handle,
        offset: u32,
    ) -> Handle;
    fn GdiFlush() -> i32;
    fn SetBkMode(dc: Handle, mode: i32) -> i32;
}
#[link(name = "user32")]
unsafe extern "system" {
    fn PrintWindow(window: Handle, dc: Handle, flags: u32) -> i32;
}
struct Surface {
    dc: Handle,
    bitmap: Handle,
    previous: Handle,
    bits: *mut u32,
    width: i32,
    height: i32,
}
impl Surface {
    fn new(width: i32, height: i32) -> Self {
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
        let mut bits = ptr::null_mut();
        let bitmap =
            unsafe { CreateDIBSection(dc, header.as_ptr(), 0, &mut bits, ptr::null_mut(), 0) };
        assert!(!bitmap.is_null());
        let previous = unsafe { SelectObject(dc, bitmap) };
        Self {
            dc,
            bitmap,
            previous,
            bits,
            width,
            height,
        }
    }
    fn pixels(&self) -> &[u32] {
        unsafe {
            GdiFlush();
            std::slice::from_raw_parts(self.bits, (self.width * self.height) as usize)
        }
    }
    fn save(&self, name: &str) {
        let Some(root) = std::env::var_os("CIEMNIA_PAIRING_RENDER_DIR") else {
            return;
        };
        let root = PathBuf::from(root);
        fs::create_dir_all(&root).unwrap();
        let pixels: Vec<u8> = self
            .pixels()
            .iter()
            .flat_map(|pixel| (pixel | 0xff000000).to_le_bytes())
            .collect();
        let mut file = b"BM".to_vec();
        file.extend_from_slice(&(54 + pixels.len() as u32).to_le_bytes());
        file.extend_from_slice(&[0; 4]);
        file.extend_from_slice(&54u32.to_le_bytes());
        for value in [
            40,
            self.width as u32,
            (-self.height) as u32,
            1 | (32 << 16),
            0,
            pixels.len() as u32,
            0,
            0,
            0,
            0,
        ] {
            file.extend_from_slice(&value.to_le_bytes());
        }
        file.extend_from_slice(&pixels);
        fs::write(root.join(format!("{name}.bmp")), file).unwrap();
    }
}
impl Drop for Surface {
    fn drop(&mut self) {
        unsafe {
            SelectObject(self.dc, self.previous);
            DeleteObject(self.bitmap);
            DeleteDC(self.dc);
        }
    }
}

#[test]
fn native_pixels_decode_to_exact_uri_in_both_themes_at_four_densities() {
    let hosts = [
        std::net::Ipv4Addr::new(192, 168, 50, 20),
        std::net::Ipv4Addr::new(10, 5, 4, 3),
    ];
    let uri = ciemnia_core::server::pairing_uri(
        "Pracownia Łódź",
        &hosts,
        47123,
        "synthetic-demo-code",
        "synthetic-demo-fingerprint",
    );
    let window = PairingWindow::new(
        0,
        &uri,
        "Pracownia Łódź\r\nAdresy demonstracyjne\r\nPort: 47123",
        Instant::now() + Duration::from_secs(300),
    )
    .unwrap();
    for dark in [false, true] {
        window.context.apply_theme(window.window, dark);
        for dpi in [96, 120, 144, 192] {
            window.context.dpi.set(dpi);
            window.context.scroll.set(0);
            let (w, h, _) = window.context.dimensions();
            let surface = Surface::new(w, h);
            window.context.draw(surface.dc, [0, 0, w, h]);
            let gray: Vec<u8> = surface
                .pixels()
                .iter()
                .map(|pixel| (pixel & 0xff) as u8)
                .collect();
            let mut decoder = quircs::Quirc::default();
            let codes: Vec<_> = decoder.identify(w as usize, h as usize, &gray).collect();
            assert_eq!(codes.len(), 1);
            assert_eq!(
                codes
                    .into_iter()
                    .next()
                    .unwrap()
                    .unwrap()
                    .decode()
                    .unwrap()
                    .payload,
                uri.as_bytes()
            );
        }
        window
            .context
            .dpi
            .set(unsafe { GetDpiForWindow(window.window) });
        window.context.layout(window.window).unwrap();
        window.context.mica.set(false);
        let mut rect = [0; 4];
        unsafe { GetWindowRect(window.window, &mut rect) };
        let surface = Surface::new(rect[2] - rect[0], rect[3] - rect[1]);
        assert_ne!(unsafe { PrintWindow(window.window, surface.dc, 0) }, 0);
        surface.save(if dark {
            "pairing-dark"
        } else {
            "pairing-light"
        });
    }
}

#[test]
fn native_countdown_draws_digits_in_equal_cells_with_system_and_fallback_fonts() {
    for dpi in [96, 120, 144, 192] {
        for font in [
            create_font(scale(24, dpi), 600).unwrap(),
            named_font(scale(24, dpi), 600, "Segoe UI").unwrap(),
            named_font(scale(24, dpi), 600, "Arial").unwrap(),
        ] {
            let width = scale(300, dpi);
            let height = scale(40, dpi);
            let actual = Surface::new(width, height);
            let expected = Surface::new(width, height);
            unsafe { SelectObject(expected.dc, font.0) };
            let cell = (b'0'..=b'9')
                .map(|digit| {
                    let mut size = [0; 2];
                    assert_ne!(
                        unsafe {
                            GetTextExtentPoint32W(expected.dc, &u16::from(digit), 1, &mut size)
                        },
                        0
                    );
                    size[0]
                })
                .max()
                .unwrap();
            for text in ["0123456789", "5:00", "4:59", "1:11", "0:00"] {
                assert!(countdown_text::draw(
                    actual.dc,
                    font.0,
                    [0, 0, width, height],
                    text,
                    (0xffffff, 0)
                ));
                unsafe {
                    SetBkColor(expected.dc, 0xffffff);
                    SetTextColor(expected.dc, 0);
                    assert_ne!(
                        ExtTextOutW(
                            expected.dc,
                            0,
                            0,
                            2,
                            &[0, 0, width, height],
                            ptr::null(),
                            0,
                            ptr::null()
                        ),
                        0
                    );
                    SetBkMode(expected.dc, 1);
                }
                for (index, digit) in text.encode_utf16().enumerate() {
                    assert_ne!(
                        unsafe {
                            ExtTextOutW(
                                expected.dc,
                                index as i32 * cell,
                                0,
                                0,
                                ptr::null(),
                                &digit,
                                1,
                                ptr::null(),
                            )
                        },
                        0
                    );
                }
                assert!(actual.pixels().iter().any(|pixel| pixel & 0xffffff == 0));
                assert!(
                    actual.pixels() == expected.pixels(),
                    "dpi={dpi}, text={text}"
                );
            }
        }
    }
}

#[test]
fn native_countdown_control_repaints_and_keeps_accessible_text_after_tick() {
    let deadline = Instant::now() + Duration::from_secs(300);
    let window = PairingWindow::new(0, "klisza://synthetic", "Demo", deadline).unwrap();
    let control = window.context.remaining.get();
    let mut rect = [0; 4];
    assert_ne!(unsafe { GetClientRect(control, &mut rect) }, 0);
    let actual = Surface::new(rect[2], rect[3]);
    let expected = Surface::new(rect[2], rect[3]);
    for (seconds, text) in [(300, "5:00"), (299, "4:59"), (71, "1:11")] {
        window
            .context
            .tick(window.window, deadline - Duration::from_secs(seconds));
        let mut label = [0u16; 16];
        let length =
            unsafe { SendMessageW(control, 0xd, label.len(), label.as_mut_ptr() as isize) };
        assert_eq!(String::from_utf16(&label[..length as usize]).unwrap(), text);
        unsafe { SendMessageW(control, 0x318, actual.dc as usize, 4) };
        assert!(countdown_text::draw(
            expected.dc,
            window.context.heading_font.get(),
            rect,
            text,
            window.context.colors()
        ));
        assert!(actual.pixels() == expected.pixels(), "seconds={seconds}");
    }
}
