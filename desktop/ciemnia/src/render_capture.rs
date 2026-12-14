use crate::network_events::win32::Handle;
use std::{fs, path::PathBuf, ptr};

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
    fn SelectObject(dc: Handle, object: Handle) -> Handle;
    fn DeleteObject(object: Handle) -> i32;
}
#[link(name = "user32")]
unsafe extern "system" {
    fn PrintWindow(window: Handle, dc: Handle, flags: u32) -> i32;
    fn GetWindowRect(window: Handle, rect: *mut [i32; 4]) -> i32;
    fn GetClientRect(window: Handle, rect: *mut [i32; 4]) -> i32;
}

pub struct Surface {
    pub dc: Handle,
    bitmap: Handle,
    previous: Handle,
    bits: *mut u32,
    pub width: i32,
    pub height: i32,
}

impl Surface {
    pub fn new(width: i32, height: i32) -> Self {
        let dc = unsafe { CreateCompatibleDC(ptr::null_mut()) };
        assert!(!dc.is_null());
        let header = Self::header(width, height, 0);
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
    /// PrintWindow makes the window paint itself, so windows covering it on
    /// screen stay out of the image. It draws a fallback frame instead of the
    /// DWM one, which `client_only` leaves out.
    pub fn print(window: Handle, client_only: bool) -> Self {
        let mut rect = [0; 4];
        let read = match client_only {
            true => unsafe { GetClientRect(window, &mut rect) },
            false => unsafe { GetWindowRect(window, &mut rect) },
        };
        assert_ne!(read, 0);
        let surface = Self::new(rect[2] - rect[0], rect[3] - rect[1]);
        let flags = u32::from(client_only);
        assert_ne!(unsafe { PrintWindow(window, surface.dc, flags) }, 0);
        surface
    }
    fn header(width: i32, height: i32, size: u32) -> [u32; 10] {
        [
            40,
            width as u32,
            (-height) as u32,
            1 | (32 << 16),
            0,
            size,
            0,
            0,
            0,
            0,
        ]
    }
    pub fn pixels(&self) -> &[u32] {
        unsafe {
            GdiFlush();
            std::slice::from_raw_parts(self.bits, (self.width * self.height) as usize)
        }
    }
    /// Saves a BMP only when `variable` names a folder, which keeps test runs
    /// free of files unless someone asks for the images.
    pub fn save(&self, variable: &str, name: &str) {
        let Some(root) = std::env::var_os(variable) else {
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
        for value in Self::header(self.width, self.height, pixels.len() as u32) {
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
