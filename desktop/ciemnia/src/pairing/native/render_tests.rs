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
    fn GetTextExtentPoint32W(dc: Handle, text: *const u16, length: i32, size: *mut [i32; 2])
    -> i32;
    fn GdiFlush() -> i32;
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
fn native_countdown_font_has_equal_digit_advances() {
    let surface = Surface::new(100, 100);
    for dpi in [96, 120, 144, 192] {
        let font = create_font(scale(24, dpi), 600).unwrap();
        let previous = unsafe { SelectObject(surface.dc, font.0) };
        let widths: Vec<_> = ('0'..='9')
            .map(|digit| {
                let mut size = [0; 2];
                assert_ne!(
                    unsafe {
                        GetTextExtentPoint32W(
                            surface.dc,
                            wide(&digit.to_string()).as_ptr(),
                            1,
                            &mut size,
                        )
                    },
                    0
                );
                size[0]
            })
            .collect();
        unsafe { SelectObject(surface.dc, previous) };
        assert!(widths.iter().all(|width| *width == widths[0]));
    }
}
