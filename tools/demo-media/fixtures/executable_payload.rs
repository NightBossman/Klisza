pub fn executable_payload(size: usize) -> Vec<u8> {
    let mut bytes = vec![0; size];
    bytes[..2].copy_from_slice(b"MZ");
    bytes
}
