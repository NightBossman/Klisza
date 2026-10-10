use ciemnia_core::secrets::SecretProtection;
use std::{ffi::c_void, io, ptr};

#[repr(C)]
struct DataBlob {
    length: u32,
    data: *mut u8,
}

#[link(name = "crypt32")]
unsafe extern "system" {
    fn CryptProtectData(
        input: *const DataBlob,
        description: *const u16,
        entropy: *const DataBlob,
        reserved: *const c_void,
        prompt: *const c_void,
        flags: u32,
        output: *mut DataBlob,
    ) -> i32;
    fn CryptUnprotectData(
        input: *const DataBlob,
        description: *mut *mut u16,
        entropy: *const DataBlob,
        reserved: *const c_void,
        prompt: *const c_void,
        flags: u32,
        output: *mut DataBlob,
    ) -> i32;
}

#[link(name = "kernel32")]
unsafe extern "system" {
    fn LocalFree(memory: *mut c_void) -> *mut c_void;
}

pub struct Dpapi;

impl SecretProtection for Dpapi {
    fn protect(&self, bytes: &[u8]) -> io::Result<Vec<u8>> {
        transform(bytes, true)
    }
    fn unprotect(&self, bytes: &[u8]) -> io::Result<Vec<u8>> {
        transform(bytes, false)
    }
}

fn transform(bytes: &[u8], protect: bool) -> io::Result<Vec<u8>> {
    let input = DataBlob {
        length: u32::try_from(bytes.len()).map_err(|_| io::ErrorKind::InvalidInput)?,
        data: bytes.as_ptr().cast_mut(),
    };
    let mut output = DataBlob {
        length: 0,
        data: ptr::null_mut(),
    };
    // Omitting LOCAL_MACHINE binds the key to the current user; UI is forbidden.
    let success = unsafe {
        if protect {
            CryptProtectData(
                &input,
                ptr::null(),
                ptr::null(),
                ptr::null(),
                ptr::null(),
                1,
                &mut output,
            )
        } else {
            CryptUnprotectData(
                &input,
                ptr::null_mut(),
                ptr::null(),
                ptr::null(),
                ptr::null(),
                1,
                &mut output,
            )
        }
    };
    if success == 0 {
        return Err(io::Error::last_os_error());
    }
    if output.data.is_null() {
        return Err(io::ErrorKind::InvalidData.into());
    }
    // DPAPI owns this allocation until LocalFree; erase its decrypted copy first.
    let result = unsafe {
        let result = std::slice::from_raw_parts(output.data, output.length as usize).to_vec();
        for index in 0..output.length as usize {
            ptr::write_volatile(output.data.add(index), 0);
        }
        LocalFree(output.data.cast());
        result
    };
    Ok(result)
}
