use ciemnia_core::server::{IdentityData, PairedDevice, SecretStore};
use std::{
    io,
    sync::{Arc, Mutex},
};

#[derive(Default)]
pub struct Saved {
    pub identity: Option<IdentityData>,
    pub device: Option<PairedDevice>,
    pub identity_saves: usize,
    pub fail_writes: bool,
}

#[derive(Clone, Default)]
pub struct MemorySecrets(pub Arc<Mutex<Saved>>);

impl SecretStore for MemorySecrets {
    fn load_identity(&mut self) -> io::Result<Option<IdentityData>> {
        Ok(self
            .0
            .lock()
            .unwrap()
            .identity
            .as_ref()
            .map(|value| IdentityData {
                certificate_der: value.certificate_der.clone(),
                private_key: value.private_key.clone_key(),
            }))
    }
    fn save_identity(&mut self, identity: &IdentityData) -> io::Result<()> {
        let mut saved = self.0.lock().unwrap();
        if saved.fail_writes {
            return Err(io::Error::other("test write failure"));
        }
        saved.identity = Some(IdentityData {
            certificate_der: identity.certificate_der.clone(),
            private_key: identity.private_key.clone_key(),
        });
        saved.identity_saves += 1;
        Ok(())
    }
    fn load_device(&mut self) -> io::Result<Option<PairedDevice>> {
        Ok(self.0.lock().unwrap().device.clone())
    }
    fn save_device(&mut self, device: Option<&PairedDevice>) -> io::Result<()> {
        let mut saved = self.0.lock().unwrap();
        if saved.fail_writes {
            return Err(io::Error::other("test write failure"));
        }
        saved.device = device.cloned();
        Ok(())
    }
}
