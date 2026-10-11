pub(crate) mod folders;

use crate::{disk::WindowsDisk, dpapi::Dpapi};
use ciemnia_core::{
    config::{ConfigStore, LoadedConfig},
    secrets::SecretFiles,
};
pub use folders::AppPaths;
use std::{io, path::Path};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum StartupNotice {
    Welcome,
    ConfigRecovered,
    OneDriveSaveRoot,
}

pub struct AppData {
    pub paths: AppPaths,
    pub config_store: ConfigStore,
    pub loaded_config: LoadedConfig,
    pub secrets: SecretFiles<Dpapi>,
    pub notices: Vec<StartupNotice>,
    pub save_root_in_onedrive: bool,
}

impl AppData {
    pub fn open(paths: AppPaths) -> io::Result<Self> {
        let config_store = ConfigStore::open(
            &paths.data_root,
            &paths.pictures_root,
            Box::new(WindowsDisk),
        )?;
        let loaded_config = config_store.load()?;
        let secrets = SecretFiles::open(&paths.data_root, Box::new(WindowsDisk), Dpapi)?;
        let save_root_in_onedrive = paths.is_onedrive(&loaded_config.config.save_root);
        let mut notices = Vec::new();
        if !paths.data_root.join("welcome.sent").try_exists()? {
            notices.push(StartupNotice::Welcome);
        }
        if loaded_config.recovered {
            notices.push(StartupNotice::ConfigRecovered);
        }
        if (loaded_config.created || loaded_config.recovered) && save_root_in_onedrive {
            notices.push(StartupNotice::OneDriveSaveRoot);
        }
        Ok(Self {
            paths,
            config_store,
            loaded_config,
            secrets,
            notices,
            save_root_in_onedrive,
        })
    }
}

pub fn mark_welcome_sent(data_root: &Path) -> io::Result<()> {
    match std::fs::OpenOptions::new()
        .write(true)
        .create_new(true)
        .open(data_root.join("welcome.sent"))
    {
        Ok(file) => file.sync_all(),
        Err(error) if error.kind() == io::ErrorKind::AlreadyExists => Ok(()),
        Err(error) => Err(error),
    }
}

pub fn is_within(path: &Path, root: &Path) -> bool {
    root.is_absolute()
        && path
            .ancestors()
            .any(|ancestor| folders::same_path(ancestor, root))
}
