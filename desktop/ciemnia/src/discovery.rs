use ciemnia_core::server::ServerConfig;
use std::io;

#[link(name = "kernel32")]
unsafe extern "system" {
    fn GetComputerNameW(buffer: *mut u16, size: *mut u32) -> i32;
}

pub fn server_config() -> io::Result<ServerConfig> {
    let mut buffer = [0u16; 16];
    let mut size = buffer.len() as u32;
    if unsafe { GetComputerNameW(buffer.as_mut_ptr(), &mut size) } == 0 {
        return Err(io::Error::last_os_error());
    }
    let name = String::from_utf16(&buffer[..size as usize]).map_err(io::Error::other)?;
    Ok(ServerConfig {
        name,
        ..Default::default()
    })
}
