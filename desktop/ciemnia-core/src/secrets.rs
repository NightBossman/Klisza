use crate::{
    data::{atomic_write, ensure_directory, read_optional, reject_link},
    server::{IdentityData, PairedDevice, SecretStore, validation},
    storage::DiskOps,
};
use std::{
    io,
    path::{Path, PathBuf},
};

pub trait SecretProtection: Send {
    fn protect(&self, bytes: &[u8]) -> io::Result<Vec<u8>>;
    fn unprotect(&self, bytes: &[u8]) -> io::Result<Vec<u8>>;
}

pub struct SecretFiles<P> {
    root: PathBuf,
    disk: Box<dyn DiskOps>,
    protection: P,
}

impl<P: SecretProtection> SecretFiles<P> {
    pub fn open(root: &Path, disk: Box<dyn DiskOps>, protection: P) -> io::Result<Self> {
        ensure_directory(root)?;
        ensure_directory(&root.join("logs"))?;
        Ok(Self {
            root: root.to_path_buf(),
            disk,
            protection,
        })
    }

    fn read_identity(&self, directory: &Path) -> io::Result<IdentityData> {
        reject_link(directory)?;
        let certificate_der = read_optional(&directory.join("certificate.der"), 64 * 1024)?
            .ok_or(io::ErrorKind::InvalidData)?;
        let encrypted = read_optional(&directory.join("private-key.dpapi"), 64 * 1024)?
            .ok_or(io::ErrorKind::InvalidData)?;
        let key = self.protection.unprotect(&encrypted)?;
        if certificate_der.is_empty() || key.is_empty() {
            return Err(io::ErrorKind::InvalidData.into());
        }
        Ok(IdentityData {
            certificate_der,
            private_key: key.into(),
        })
    }
}

impl<P: SecretProtection> SecretStore for SecretFiles<P> {
    fn load_identity(&mut self) -> io::Result<Option<IdentityData>> {
        let directory = self.root.join("cert");
        let pending = self.root.join("cert.pending");
        reject_link(&directory)?;
        reject_link(&pending)?;
        if directory.try_exists()? {
            return self.read_identity(&directory).map(Some);
        }
        if pending.try_exists()? {
            let identity = self.read_identity(&pending)?;
            self.disk.move_file(&pending, &directory, false)?;
            return Ok(Some(identity));
        }
        Ok(None)
    }

    fn save_identity(&mut self, identity: &IdentityData) -> io::Result<()> {
        let directory = self.root.join("cert");
        let pending = self.root.join("cert.pending");
        if directory.try_exists()? || pending.try_exists()? {
            return Err(io::ErrorKind::AlreadyExists.into());
        }
        let encrypted = self
            .protection
            .protect(identity.private_key.secret_pkcs8_der())?;
        ensure_directory(&pending)?;
        atomic_write(
            self.disk.as_ref(),
            &pending.join("private-key.dpapi"),
            &encrypted,
        )?;
        atomic_write(
            self.disk.as_ref(),
            &pending.join("certificate.der"),
            &identity.certificate_der,
        )?;
        self.disk.move_file(&pending, &directory, false)
    }

    fn load_device(&mut self) -> io::Result<Option<PairedDevice>> {
        let Some(bytes) = read_optional(&self.root.join("device.json"), 16 * 1024)? else {
            return Ok(None);
        };
        let device: Option<PairedDevice> =
            serde_json::from_slice(&bytes).map_err(|_| io::ErrorKind::InvalidData)?;
        if let Some(device) = &device {
            validate_device(device)?;
        }
        Ok(device)
    }

    fn save_device(&mut self, device: Option<&PairedDevice>) -> io::Result<()> {
        if let Some(device) = device {
            validate_device(device)?;
        }
        let bytes = serde_json::to_vec(&device).map_err(|_| io::ErrorKind::InvalidData)?;
        atomic_write(self.disk.as_ref(), &self.root.join("device.json"), &bytes)
    }
}

fn validate_device(device: &PairedDevice) -> io::Result<()> {
    if !validation::uuid_v4(&device.device_id)
        || device.device_name.trim().is_empty()
        || device.device_name.len() > 1024
        || device.device_name.chars().any(char::is_control)
        || time::OffsetDateTime::parse(
            &device.paired_at,
            &time::format_description::well_known::Rfc3339,
        )
        .is_err()
    {
        return Err(io::ErrorKind::InvalidData.into());
    }
    Ok(())
}
