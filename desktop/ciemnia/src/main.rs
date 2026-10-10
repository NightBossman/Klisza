#![windows_subsystem = "windows"]

#[cfg(not(all(target_os = "windows", target_arch = "x86_64", target_env = "msvc")))]
compile_error!("Ciemnia requires the x86_64-pc-windows-msvc target.");

fn main() {
    if ciemnia::runtime::run().is_err() {
        ciemnia::runtime::show_startup_error();
        std::process::exit(1);
    }
}
