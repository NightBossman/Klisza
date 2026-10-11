use ciemnia_core::protocol::PROTOCOL_VERSION;
use std::{
    ffi::c_void,
    io::{self, Write},
};

pub fn print_version() -> io::Result<()> {
    let output = unsafe { GetStdHandle(-11i32 as u32) };
    if output.is_null() || output as isize == -1 {
        unsafe { AttachConsole(u32::MAX) };
    }
    writeln!(
        io::stdout().lock(),
        "{}",
        crate::strings::CLI_VERSION
            .replace("{version}", env!("CARGO_PKG_VERSION"))
            .replace("{protocol}", &PROTOCOL_VERSION.to_string())
            .replace("\\n", "\n")
    )
}

#[link(name = "kernel32")]
unsafe extern "system" {
    fn GetStdHandle(kind: u32) -> *mut c_void;
    fn AttachConsole(process: u32) -> i32;
}
