use crate::{
    data::{atomic_write, ensure_directory, read_optional, reject_link},
    protocol::SubfolderLayout,
    storage::{DiskOps, DuplicateStrategy},
};
use serde::{Deserialize, Serialize};
use std::{
    io,
    path::{Path, PathBuf},
};

#[derive(Debug, Clone, Copy, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum NotificationMode {
    /// The old default was stored as `ALL`, so only an explicit choice keeps the start notice.
    #[serde(rename = "START_AND_COMPLETION")]
    All,
    #[default]
    #[serde(alias = "ALL")]
    CompletionOnly,
    Off,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default, deny_unknown_fields)]
pub struct Config {
    pub receiving: bool,
    pub save_root: PathBuf,
    pub subfolder_layout: SubfolderLayout,
    pub notifications: NotificationMode,
    pub max_file_bytes: u64,
    pub duplicate_strategy: DuplicateStrategy,
    pub preferred_port: u16,
}

impl Default for Config {
    fn default() -> Self {
        Self {
            receiving: true,
            save_root: PathBuf::new(),
            subfolder_layout: SubfolderLayout::ByAlbum,
            notifications: NotificationMode::CompletionOnly,
            max_file_bytes: 4 * 1024 * 1024 * 1024,
            duplicate_strategy: DuplicateStrategy::Copy,
            preferred_port: 50850,
        }
    }
}

impl Config {
    pub fn defaults(pictures: &Path) -> Self {
        Self {
            save_root: pictures.join("Ciemnia"),
            ..Self::default()
        }
    }

    pub fn validate(&self) -> io::Result<()> {
        if !self.save_root.is_absolute()
            || self.save_root.as_os_str().to_string_lossy().contains('\0')
            || self.max_file_bytes == 0
            || self.max_file_bytes > i64::MAX as u64
            || self.preferred_port == 0
        {
            return Err(io::ErrorKind::InvalidData.into());
        }
        Ok(())
    }
}

pub struct LoadedConfig {
    pub config: Config,
    pub created: bool,
    pub recovered: bool,
}

pub struct ConfigStore {
    path: PathBuf,
    defaults: Config,
    disk: Box<dyn DiskOps>,
}

impl ConfigStore {
    pub fn open(data_root: &Path, pictures: &Path, disk: Box<dyn DiskOps>) -> io::Result<Self> {
        let defaults = Config::defaults(pictures);
        defaults.validate()?;
        ensure_directory(data_root)?;
        Ok(Self {
            path: data_root.join("config.toml"),
            defaults,
            disk,
        })
    }

    pub fn load(&self) -> io::Result<LoadedConfig> {
        match read_optional(&self.path, 64 * 1024) {
            Ok(None) => {
                let backup = self.path.with_extension("toml.bak");
                reject_link(&backup)?;
                let recovered = backup.is_file();
                self.restore_defaults(!recovered, recovered)
            }
            Ok(Some(bytes)) => match self.parse(&bytes) {
                Ok(config) => Ok(LoadedConfig {
                    config,
                    created: false,
                    recovered: false,
                }),
                Err(_) => self.recover(),
            },
            Err(error) if error.kind() == io::ErrorKind::InvalidData => self.recover(),
            Err(error) => Err(error),
        }
    }

    fn parse(&self, bytes: &[u8]) -> io::Result<Config> {
        let text = std::str::from_utf8(bytes).map_err(|_| io::ErrorKind::InvalidData)?;
        let table: toml::Table = toml::from_str(text).map_err(|_| io::ErrorKind::InvalidData)?;
        let missing_root = !table.contains_key("save_root");
        let mut config: Config = table.try_into().map_err(|_| io::ErrorKind::InvalidData)?;
        if missing_root {
            config.save_root.clone_from(&self.defaults.save_root);
        }
        config.validate()?;
        Ok(config)
    }

    pub fn save(&self, config: &Config) -> io::Result<()> {
        config.validate()?;
        let text = toml::to_string_pretty(config).map_err(|_| io::ErrorKind::InvalidData)?;
        atomic_write(self.disk.as_ref(), &self.path, text.as_bytes())
    }

    fn recover(&self) -> io::Result<LoadedConfig> {
        let backup = self.path.with_extension("toml.bak");
        reject_link(&backup)?;
        self.disk.move_file(&self.path, &backup, true)?;
        self.restore_defaults(false, true)
    }

    fn restore_defaults(&self, created: bool, recovered: bool) -> io::Result<LoadedConfig> {
        self.save(&self.defaults)?;
        Ok(LoadedConfig {
            config: self.defaults.clone(),
            created,
            recovered,
        })
    }
}
