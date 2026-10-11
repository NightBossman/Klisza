#![windows_subsystem = "windows"]

#[cfg(not(all(target_os = "windows", target_arch = "x86_64", target_env = "msvc")))]
compile_error!("Ciemnia requires the x86_64-pc-windows-msvc target.");

fn main() {
    if std::env::args_os().nth(1).as_deref() == Some(std::ffi::OsStr::new("--version")) {
        if ciemnia::lifecycle::print_version().is_err() {
            std::process::exit(1);
        }
        return;
    }
    if std::env::args_os().nth(1).as_deref() == Some(std::ffi::OsStr::new("--uninstall")) {
        if ciemnia::lifecycle::uninstall().is_err() {
            ciemnia::lifecycle::show_uninstall_error();
            std::process::exit(1);
        }
        return;
    }
    if ciemnia::runtime::run().is_err() {
        ciemnia::runtime::show_startup_error();
        std::process::exit(1);
    }
}
