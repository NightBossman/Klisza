use std::{
    io,
    time::{Duration, Instant},
};

use serde::{Deserialize, Serialize};
use subtle::ConstantTimeEq;

use super::{
    SecretStore,
    identity::{random_token, sha256, timestamp},
    validation::uuid_v4,
};
use crate::protocol::{ErrorCode, PairingRequest};

pub const PAIRING_LIFETIME: Duration = Duration::from_secs(300);

#[derive(Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PairedDevice {
    pub device_id: String,
    pub device_name: String,
    pub token_hash: [u8; 32],
    pub paired_at: String,
}

pub struct PairingCode {
    pub token: String,
    pub expires_at: Instant,
}

struct PendingPairing {
    token_hash: [u8; 32],
    expires_at: Instant,
    failures: u8,
}

pub struct Pairing {
    device: Option<PairedDevice>,
    pending: Option<PendingPairing>,
    store: Box<dyn SecretStore>,
}

impl Pairing {
    pub fn load(mut store: Box<dyn SecretStore>) -> io::Result<Self> {
        let device = store.load_device()?;
        if device
            .as_ref()
            .is_some_and(|device| !uuid_v4(&device.device_id))
        {
            return Err(io::Error::other("invalid stored device ID"));
        }
        Ok(Self {
            device,
            pending: None,
            store,
        })
    }

    pub fn device(&self) -> Option<&PairedDevice> {
        self.device.as_ref()
    }

    pub fn begin(
        &mut self,
        now: Instant,
        replace_confirmed: bool,
    ) -> Result<PairingCode, ErrorCode> {
        if self.device.is_some() && !replace_confirmed {
            return Err(ErrorCode::S2);
        }
        let token = random_token::<16>().map_err(|_| ErrorCode::X1)?;
        let expires_at = now + PAIRING_LIFETIME;
        self.pending = Some(PendingPairing {
            token_hash: sha256(token.as_bytes()),
            expires_at,
            failures: 0,
        });
        Ok(PairingCode { token, expires_at })
    }

    #[cfg(feature = "test-faults")]
    pub(crate) fn set_lifetime(&mut self, code: &mut PairingCode, lifetime: Duration) {
        let expires_at = code.expires_at - PAIRING_LIFETIME + lifetime;
        self.pending.as_mut().expect("pending pairing").expires_at = expires_at;
        code.expires_at = expires_at;
    }

    pub fn is_open(&self, now: Instant) -> bool {
        self.pending
            .as_ref()
            .is_some_and(|code| now < code.expires_at)
    }

    pub fn deadline(&self) -> Option<Instant> {
        self.pending.as_ref().map(|code| code.expires_at)
    }

    pub fn cancel(&mut self) {
        self.pending = None;
    }

    pub fn complete(&mut self, request: PairingRequest, now: Instant) -> Result<String, ErrorCode> {
        if !self.is_open(now) {
            self.cancel();
            return Err(ErrorCode::S4);
        }
        let pending = self.pending.as_mut().ok_or(ErrorCode::S4)?;
        if !bool::from(
            pending
                .token_hash
                .ct_eq(&sha256(request.pairing_token.as_bytes())),
        ) {
            pending.failures += 1;
            if pending.failures >= 5 {
                self.cancel();
            }
            return Err(ErrorCode::S4);
        }
        if !uuid_v4(&request.device_id) || request.device_name.trim().is_empty() {
            return Err(ErrorCode::X1);
        }
        let token = random_token::<32>().map_err(|_| ErrorCode::X1)?;
        let device = PairedDevice {
            device_id: request.device_id,
            device_name: request.device_name,
            token_hash: sha256(token.as_bytes()),
            paired_at: timestamp(),
        };
        self.store
            .save_device(Some(&device))
            .map_err(|_| ErrorCode::C6)?;
        self.device = Some(device);
        self.cancel();
        Ok(token)
    }

    pub fn authorize(&self, device_id: &str, token: &str) -> bool {
        self.device.as_ref().is_some_and(|device| {
            device.device_id == device_id
                && bool::from(device.token_hash.ct_eq(&sha256(token.as_bytes())))
        })
    }

    /// Returns whether the stored name changed; an unusable name keeps the previous one.
    pub fn rename(&mut self, name: &str) -> bool {
        let name = name.trim();
        let Some(device) = self.device.as_ref() else {
            return false;
        };
        if name.is_empty()
            || name.len() > 1024
            || name.chars().any(char::is_control)
            || device.device_name == name
        {
            return false;
        }
        let renamed = PairedDevice {
            device_name: name.into(),
            ..device.clone()
        };
        if self.store.save_device(Some(&renamed)).is_err() {
            return false;
        }
        self.device = Some(renamed);
        true
    }

    pub fn forget(&mut self) -> Result<(), ErrorCode> {
        self.store.save_device(None).map_err(|_| ErrorCode::C6)?;
        self.device = None;
        self.cancel();
        Ok(())
    }
}
