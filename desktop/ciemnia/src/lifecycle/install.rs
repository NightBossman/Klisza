use super::*;
use crate::{
    app_data::AppPaths,
    disk::WindowsDisk,
    platform::{self, Autostart},
    strings,
};
use ciemnia_core::storage::DiskOps;
use std::{
    cmp::Ordering,
    fs, io,
    os::windows::process::CommandExt,
    path::{Path, PathBuf},
    process::{Command, Stdio},
};

pub enum Bootstrap {
    Start {
        instance: NamedMutex,
        startup: NamedMutex,
    },
    Done,
}
trait InstallHost {
    fn version(&mut self, path: &Path) -> io::Result<Version>;
    fn launch(&mut self, path: &Path) -> io::Result<()>;
    fn autostart(&mut self, path: &Path, enabled: bool) -> io::Result<()>;
    fn notify(&mut self) -> io::Result<()>;
    fn stop(&mut self) -> io::Result<bool>;
    fn notice(&mut self, text: &str);
}
struct NativeHost {
    autostart: Autostart,
    window_name: String,
}
impl Default for NativeHost {
    fn default() -> Self {
        Self {
            autostart: Autostart::default(),
            window_name: WINDOW_NAME.into(),
        }
    }
}
impl InstallHost for NativeHost {
    fn version(&mut self, path: &Path) -> io::Result<Version> {
        Version::read(path)
    }
    fn launch(&mut self, path: &Path) -> io::Result<()> {
        let mut command = Command::new(path);
        command
            .args(std::env::args_os().skip(1))
            .creation_flags(0x0800_0000)
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null());
        #[cfg(test)]
        if let Some(root) = std::env::var_os("CIEMNIA_INSTALL_TEST_ROOT") {
            let output = fs::File::create(PathBuf::from(root).join("child-output.log"))?;
            command.stdout(output.try_clone()?).stderr(output);
        }
        command.spawn().map_err(|error| {
            io::Error::new(
                error.kind(),
                format!("Could not launch installed executable: {error}"),
            )
        })?;
        Ok(())
    }
    fn autostart(&mut self, path: &Path, enabled: bool) -> io::Result<()> {
        self.autostart.set(path, enabled).map_err(|error| {
            io::Error::new(
                error.kind(),
                format!("Could not register autostart: {error}"),
            )
        })
    }
    fn notify(&mut self) -> io::Result<()> {
        notify_existing(&self.window_name)
    }
    fn stop(&mut self) -> io::Result<bool> {
        request_update(&self.window_name)
    }
    fn notice(&mut self, text: &str) {
        platform::message(0, text, 0x40);
    }
}
pub fn bootstrap(paths: &AppPaths) -> io::Result<Bootstrap> {
    bootstrap_with(
        &std::env::current_exe()?,
        paths,
        Version::current(),
        INSTANCE_NAME,
        STARTUP_NAME,
        &mut NativeHost::default(),
    )
}
fn bootstrap_with(
    source: &Path,
    paths: &AppPaths,
    current: Version,
    instance_name: &str,
    startup_name: &str,
    host: &mut dyn InstallHost,
) -> io::Result<Bootstrap> {
    let startup = NamedMutex::acquire(startup_name, 10_000)?.ok_or(io::ErrorKind::TimedOut)?;
    let target = paths.install_root.join("ciemnia.exe");
    let installed = target.try_exists()?;
    let same_file = installed
        && crate::app_data::folders::same_path(
            &fs::canonicalize(source)?,
            &fs::canonicalize(&target)?,
        );
    let previous = if installed {
        Some(host.version(&target)?)
    } else {
        None
    };
    if previous.is_some_and(|version| version > current) {
        host.notice(strings::INSTALL_OLDER);
        return Ok(Bootstrap::Done);
    }
    let instance = NamedMutex::acquire(instance_name, 0)?;
    if same_file {
        return if let Some(instance) = instance {
            Ok(Bootstrap::Start { instance, startup })
        } else {
            host.notify()?;
            Ok(Bootstrap::Done)
        };
    }
    match previous.map(|version| current.cmp(&version)) {
        Some(Ordering::Equal) => {
            if instance.is_none() {
                host.notify()?;
            } else {
                host.launch(&target)?;
            }
            Ok(Bootstrap::Done)
        }
        _ => {
            let mut files = InstallFiles::stage(source, &target, installed).map_err(|error| {
                io::Error::new(error.kind(), format!("Could not stage executable: {error}"))
            })?;
            if host.version(&files.staged)? != current {
                return Err(io::ErrorKind::InvalidData.into());
            }
            let instance = if let Some(instance) = instance {
                instance
            } else {
                if !host.stop()? {
                    host.notice(strings::INSTALL_BUSY);
                    return Ok(Bootstrap::Done);
                }
                NamedMutex::acquire(instance_name, 0)?.ok_or_else(|| {
                    io::Error::other("Instance lock remains occupied after shutdown")
                })?
            };
            files.publish().map_err(|error| {
                io::Error::new(
                    error.kind(),
                    format!("Could not publish executable: {error}"),
                )
            })?;
            let mut registered = false;
            let result = if installed {
                host.launch(&target)
            } else {
                host.autostart(&target, true).and_then(|()| {
                    registered = true;
                    host.launch(&target)
                })
            };
            if let Err(error) = result {
                files.rollback()?;
                if registered {
                    host.autostart(&target, false)?;
                }
                return Err(error);
            }
            files.complete();
            drop(instance);
            Ok(Bootstrap::Done)
        }
    }
}
struct InstallFiles {
    target: PathBuf,
    staged: PathBuf,
    backup: PathBuf,
    installed: bool,
    published: bool,
}
impl InstallFiles {
    fn stage(source: &Path, target: &Path, installed: bool) -> io::Result<Self> {
        fs::create_dir_all(target.parent().ok_or(io::ErrorKind::InvalidInput)?)?;
        let files = Self {
            target: target.into(),
            staged: target.with_extension("exe.new"),
            backup: target.with_extension("exe.previous"),
            installed,
            published: false,
        };
        fs::copy(source, &files.staged)?;
        fs::OpenOptions::new()
            .write(true)
            .open(&files.staged)?
            .sync_all()?;
        if installed {
            fs::copy(target, &files.backup)?;
            fs::OpenOptions::new()
                .write(true)
                .open(&files.backup)?
                .sync_all()?;
        }
        Ok(files)
    }
    fn publish(&mut self) -> io::Result<()> {
        WindowsDisk.move_file(&self.staged, &self.target, true)?;
        self.published = true;
        Ok(())
    }
    fn rollback(&mut self) -> io::Result<()> {
        if self.installed {
            WindowsDisk.move_file(&self.backup, &self.target, true)?;
        } else {
            fs::remove_file(&self.target)?;
        }
        self.published = false;
        Ok(())
    }
    fn complete(&mut self) {
        let _ = fs::remove_file(&self.backup);
        self.published = false;
    }
}
impl Drop for InstallFiles {
    fn drop(&mut self) {
        let _ = fs::remove_file(&self.staged);
        if !self.published {
            let _ = fs::remove_file(&self.backup);
        }
    }
}

#[cfg(test)]
mod tests;
