use super::{INSTANCE_NAME, NamedMutex, STARTUP_NAME, WINDOW_NAME, request_stop};
use crate::{
    app_data::AppPaths,
    platform::{self, Autostart},
    strings,
    tray::NotificationSenders,
};
use base64::Engine;
use ciemnia_core::data::reject_link;
use std::{
    fs, io,
    os::windows::process::CommandExt,
    path::Path,
    process::{Child, Command, Stdio},
};

const PROGRAM_FILES: &[&str] = &[
    "ciemnia.exe",
    "ciemnia.exe.new",
    "ciemnia.exe.previous",
    "ciemnia.png",
];
const DATA_FILES: &[&str] = &[
    "config.toml",
    "config.toml.bak",
    "device.json",
    "welcome.sent",
    "pairing-debug.txt",
    "receipts.jsonl",
    "albums.json",
    "batches.json",
    "storage-roots.json",
    "batch-rejections.json",
    "album-rename.json",
    "cert/certificate.der",
    "cert/private-key.dpapi",
    "cert.pending/certificate.der",
    "cert.pending/private-key.dpapi",
    "logs/ciemnia.log",
    "logs/ciemnia.1.log",
    "logs/ciemnia.2.log",
    "logs/events.log",
];

pub fn uninstall() -> io::Result<()> {
    let paths = AppPaths::resolve()?;
    let _startup = NamedMutex::acquire(STARTUP_NAME, 10_000)?.ok_or(io::ErrorKind::TimedOut)?;
    let _instance = stop_instance(INSTANCE_NAME, WINDOW_NAME)?;
    if let Ok(log) = ciemnia_core::event_log::EventLog::open(&paths.data_root) {
        let _ = log.record("INFO", "uninstall requested");
        let _ = log.sync();
    }
    let purge = platform::message(0, strings::UNINSTALL_DATA, 4 | 0x20 | 0x100);
    remove(
        &paths,
        purge,
        &Autostart::default(),
        &NotificationSenders::default(),
    )
}
pub fn show_uninstall_error() {
    platform::message(0, strings::UNINSTALL_FAILED, 0x10);
}
fn stop_instance(instance: &str, window: &str) -> io::Result<NamedMutex> {
    if let Some(instance) = NamedMutex::acquire(instance, 0)? {
        return Ok(instance);
    }
    request_stop(window)?;
    NamedMutex::acquire(instance, 0)?.ok_or_else(|| io::ErrorKind::WouldBlock.into())
}
fn remove(
    paths: &AppPaths,
    purge: bool,
    autostart: &Autostart,
    senders: &NotificationSenders,
) -> io::Result<()> {
    validate_root(&paths.install_root)?;
    validate_root(&paths.data_root)?;
    for relative in PROGRAM_FILES {
        reject_link(&paths.install_root.join(relative))?;
    }
    if purge {
        for relative in DATA_FILES {
            let path = paths.data_root.join(relative);
            reject_link(path.parent().unwrap())?;
            reject_link(&path)?;
            reject_link(&path.with_file_name(format!(
                "{}.new",
                path.file_name().unwrap().to_string_lossy()
            )))?;
        }
    }
    autostart.set(&paths.install_root.join("ciemnia.exe"), false)?;
    // A leftover toast name is harmless and must not block removing the program.
    let _ = senders.unregister(&paths.install_root.join("ciemnia.exe"));
    let current = fs::canonicalize(std::env::current_exe()?)?;
    let installed = paths.install_root.join("ciemnia.exe");
    let self_removal = installed.try_exists()?
        && crate::app_data::folders::same_path(&current, &fs::canonicalize(&installed)?);
    if !self_removal {
        remove_program(&paths.install_root)?;
    }
    if purge {
        for relative in DATA_FILES {
            let path = paths.data_root.join(relative);
            remove_file(&path)?;
            remove_file(&path.with_file_name(format!(
                "{}.new",
                path.file_name().unwrap().to_string_lossy()
            )))?;
        }
        for relative in ["cert", "cert.pending", "logs"] {
            remove_empty(&paths.data_root.join(relative))?;
        }
        remove_empty(&paths.data_root)?;
    }
    if self_removal {
        schedule_program_removal(
            &paths.install_root,
            std::process::id(),
            STARTUP_NAME,
            INSTANCE_NAME,
        )?;
    }
    Ok(())
}
fn validate_root(root: &Path) -> io::Result<()> {
    if !root.is_absolute() || root.parent().is_none() || root.file_name().is_none() {
        return Err(io::ErrorKind::InvalidInput.into());
    }
    for ancestor in root.ancestors() {
        reject_link(ancestor)?;
    }
    Ok(())
}
fn remove_file(path: &Path) -> io::Result<()> {
    match fs::remove_file(path) {
        Err(error) if error.kind() == io::ErrorKind::NotFound => Ok(()),
        result => result,
    }
}
fn remove_empty(path: &Path) -> io::Result<()> {
    match fs::remove_dir(path) {
        Err(error)
            if matches!(
                error.kind(),
                io::ErrorKind::NotFound | io::ErrorKind::DirectoryNotEmpty
            ) =>
        {
            Ok(())
        }
        result => result,
    }
}
fn remove_program(root: &Path) -> io::Result<()> {
    for relative in PROGRAM_FILES {
        remove_file(&root.join(relative))?;
    }
    remove_empty(root)
}
fn schedule_program_removal(
    root: &Path,
    parent: u32,
    startup: &str,
    instance: &str,
) -> io::Result<Child> {
    validate_root(root)?;
    let literal = |value: &str| format!("'{}'", value.replace('\'', "''"));
    let script = include_str!("uninstall/cleanup.ps1")
        .replace(
            "__ROOT__",
            &literal(root.to_str().ok_or(io::ErrorKind::InvalidInput)?),
        )
        .replace("__PARENT__", &parent.to_string())
        .replace("__STARTUP__", &literal(startup))
        .replace("__INSTANCE__", &literal(instance))
        .replace("__ERROR__", &literal(strings::UNINSTALL_FAILED))
        .replace("__TITLE__", &literal(strings::APP_TITLE));
    let mut system = [0u16; 32768];
    let length = unsafe { GetSystemDirectoryW(system.as_mut_ptr(), system.len() as u32) } as usize;
    if length == 0 || length >= system.len() {
        return Err(io::Error::last_os_error());
    }
    let powershell = std::path::PathBuf::from(
        String::from_utf16(&system[..length]).map_err(|_| io::ErrorKind::InvalidData)?,
    )
    .join("WindowsPowerShell/v1.0/powershell.exe");
    let mut command = Command::new(powershell);
    let encoded = base64::engine::general_purpose::STANDARD.encode(
        script
            .encode_utf16()
            .flat_map(u16::to_le_bytes)
            .collect::<Vec<_>>(),
    );
    command
        .args([
            "-NoProfile",
            "-NonInteractive",
            "-WindowStyle",
            "Hidden",
            "-EncodedCommand",
            &encoded,
        ])
        .creation_flags(0x0800_0000)
        .current_dir(std::env::temp_dir())
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null());
    #[cfg(test)]
    if std::env::var_os("CIEMNIA_SELF_UNLINK_TEST").is_some() {
        let output = fs::File::create(root.parent().unwrap().join("cleanup-output.log"))?;
        command.stdout(output.try_clone()?).stderr(output);
    }
    command.spawn()
}
#[link(name = "kernel32")]
unsafe extern "system" {
    fn GetSystemDirectoryW(buffer: *mut u16, length: u32) -> u32;
}

#[cfg(test)]
mod tests;
