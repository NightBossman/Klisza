pub fn ftyp(major: &[u8; 4], compatible: &[[u8; 4]]) -> Vec<u8> {
    let mut bytes = ((16 + compatible.len() * 4) as u32).to_be_bytes().to_vec();
    bytes.extend_from_slice(b"ftyp");
    bytes.extend_from_slice(major);
    bytes.extend_from_slice(&[0; 4]);
    for brand in compatible {
        bytes.extend_from_slice(brand);
    }
    bytes
}

pub fn ebml(doc_type: &[u8]) -> Vec<u8> {
    let mut bytes = b"\x1a\x45\xdf\xa3".to_vec();
    bytes.push(0x80 | (doc_type.len() + 3) as u8);
    bytes.extend_from_slice(b"\x42\x82");
    bytes.push(0x80 | doc_type.len() as u8);
    bytes.extend_from_slice(doc_type);
    bytes
}

pub fn signature_cases() -> Vec<(&'static str, &'static str, Vec<u8>)> {
    vec![
        ("jpg", "image/jpeg", b"\xff\xd8\xff".to_vec()),
        ("png", "image/png", b"\x89PNG\r\n\x1a\n".to_vec()),
        ("gif", "image/gif", b"GIF89a".to_vec()),
        ("webp", "image/webp", b"RIFF\0\0\0\0WEBP".to_vec()),
        ("bmp", "image/bmp", b"BM".to_vec()),
        ("heic", "image/heic", ftyp(b"heic", &[])),
        ("avif", "image/avif", ftyp(b"avif", &[])),
        ("tif", "image/tiff", b"II\x2a\0".to_vec()),
        ("jxl", "image/jxl", b"\xff\x0a".to_vec()),
        ("mp4", "video/mp4", ftyp(b"isom", &[])),
        ("mov", "video/quicktime", ftyp(b"qt  ", &[])),
        ("3gp", "video/3gpp", ftyp(b"3gp4", &[])),
        ("mkv", "video/x-matroska", ebml(b"matroska")),
        ("webm", "video/webm", ebml(b"webm")),
        ("gif", "image/gif", b"GIF87a".to_vec()),
        ("dng", "image/x-adobe-dng", b"MM\0\x2a".to_vec()),
        ("jxl", "image/jxl", b"\0\0\0\x0cJXL ".to_vec()),
    ]
}
