pub fn jpeg_payload(size: usize) -> Vec<u8> {
    let mut bytes = (0..size)
        .map(|index| (index % 251) as u8)
        .collect::<Vec<_>>();
    bytes[..3].copy_from_slice(&[0xff, 0xd8, 0xff]);
    bytes
}
