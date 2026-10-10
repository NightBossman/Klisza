use ciemnia_core::{file_guard::*, protocol::ErrorCode};
#[path = "../../../tools/demo-media/fixtures/executable_payload.rs"]
mod executable;
#[path = "../../../tools/demo-media/fixtures/guard_payload.rs"]
mod media;

#[test]
fn every_signature_works_across_all_chunk_boundaries() {
    for (extension, mime, bytes) in media::signature_cases() {
        let guard = FileGuard::new(&format!("a.{extension}"), mime).unwrap();
        assert_eq!(guard.verify_content(&bytes), Ok(()), "{extension}");
        for split in 0..=bytes.len() {
            let mut signature = guard.signature_guard();
            signature.push(&bytes[..split]).unwrap();
            signature.push(&bytes[split..]).unwrap();
            assert_eq!(signature.finish(), Ok(()), "{extension} at {split}");
        }
        let mut signature = guard.signature_guard();
        for byte in &bytes {
            signature.push(&[*byte]).unwrap();
        }
        signature.finish().unwrap();
    }
}

#[test]
fn mismatched_truncated_and_disguised_executable_signatures_are_rejected() {
    for (extension, mime, bytes) in media::signature_cases() {
        let guard = FileGuard::new(&format!("a.{extension}"), mime).unwrap();
        assert_eq!(guard.verify_content(&[]), Err(ErrorCode::F3));
        assert_eq!(
            guard.verify_content(&bytes[..bytes.len() - 1]),
            Err(ErrorCode::F3)
        );
        assert_eq!(
            guard.verify_content(&executable::executable_payload(128)),
            Err(ErrorCode::F3)
        );
        let mut bad = bytes.clone();
        if matches!(
            guard.file_type,
            FileType::Heif | FileType::Avif | FileType::Mp4 | FileType::Mov | FileType::ThreeGp
        ) {
            bad[4] = 0;
        } else {
            bad[0] = 0x7f;
        }
        assert_eq!(
            guard.verify_content(&bad),
            Err(ErrorCode::F3),
            "{extension}"
        );
    }
    let jpeg = FileGuard::new("foto.exe.jpg", "image/jpeg").unwrap();
    assert_eq!(jpeg.verify_content(&media::signature_cases()[0].2), Ok(()));
    assert_eq!(
        jpeg.verify_content(&media::signature_cases()[1].2),
        Err(ErrorCode::F3)
    );
    let mut rejected = jpeg.signature_guard();
    assert_eq!(rejected.push(b"MZ"), Err(ErrorCode::F3));
    assert_eq!(rejected.push(&[]), Err(ErrorCode::F3));
    assert_eq!(
        rejected.push(&media::signature_cases()[0].2),
        Err(ErrorCode::F3)
    );
}

#[test]
fn ftyp_accepts_every_known_major_or_compatible_brand() {
    for (extension, mime, brands) in [
        (
            "heif",
            "image/heif",
            vec![*b"heic", *b"heix", *b"mif1", *b"msf1"],
        ),
        ("avif", "image/avif", vec![*b"avif", *b"avis"]),
        (
            "m4v",
            "video/mp4",
            vec![*b"isom", *b"iso2", *b"mp41", *b"mp42", *b"avc1", *b"M4V "],
        ),
        ("mov", "video/quicktime", vec![*b"qt  "]),
        ("3gp", "video/3gpp", vec![*b"3gp4", *b"3gp5", *b"3gp6"]),
    ] {
        let guard = FileGuard::new(&format!("a.{extension}"), mime).unwrap();
        for brand in brands {
            assert_eq!(guard.verify_content(&media::ftyp(&brand, &[])), Ok(()));
            assert_eq!(
                guard.verify_content(&media::ftyp(b"zzzz", &[*b"xxxx", brand])),
                Ok(())
            );
        }
        assert_eq!(
            guard.verify_content(&media::ftyp(b"zzzz", &[*b"xxxx"])),
            Err(ErrorCode::F3)
        );
    }
}

#[test]
fn ftyp_checks_boundaries_extended_sizes_and_does_not_scan_payload() {
    let guard = FileGuard::new("a.mp4", "video/mp4").unwrap();
    let mut bytes = media::ftyp(b"zzzz", &[]);
    bytes.extend_from_slice(b"isom");
    assert_eq!(guard.verify_content(&bytes), Err(ErrorCode::F3));
    for size in [8u32, 15, 17, u32::MAX] {
        let mut bytes = media::ftyp(b"isom", &[]);
        bytes[..4].copy_from_slice(&size.to_be_bytes());
        assert_eq!(guard.verify_content(&bytes), Err(ErrorCode::F3));
    }
    let normal = media::ftyp(b"zzzz", &[*b"isom"]);
    let mut to_eof = normal.clone();
    to_eof[..4].copy_from_slice(&0u32.to_be_bytes());
    assert_eq!(guard.verify_content(&to_eof), Ok(()));
    to_eof.push(0);
    assert_eq!(guard.verify_content(&to_eof), Err(ErrorCode::F3));
    let mut extended = 1u32.to_be_bytes().to_vec();
    extended.extend_from_slice(b"ftyp");
    extended.extend_from_slice(&28u64.to_be_bytes());
    extended.extend_from_slice(&normal[8..]);
    assert_eq!(guard.verify_content(&extended), Ok(()));
    extended[8..16].copy_from_slice(&0u64.to_be_bytes());
    assert_eq!(guard.verify_content(&extended), Err(ErrorCode::F3));
    extended[8..16].copy_from_slice(&u64::MAX.to_be_bytes());
    assert_eq!(guard.verify_content(&extended), Err(ErrorCode::F3));
}

#[test]
fn ebml_doc_type_distinguishes_mkv_and_webm() {
    let mkv = FileGuard::new("a.mkv", "video/x-matroska").unwrap();
    let webm = FileGuard::new("a.webm", "video/webm").unwrap();
    assert_eq!(
        mkv.verify_content(&media::ebml(b"webm")),
        Err(ErrorCode::F3)
    );
    assert_eq!(
        webm.verify_content(&media::ebml(b"matroska")),
        Err(ErrorCode::F3)
    );
    for doc_type in [b"other".as_slice(), b"", b"webmX", b"matroskaX"] {
        assert_eq!(
            webm.verify_content(&media::ebml(doc_type)),
            Err(ErrorCode::F3)
        );
    }
    assert_eq!(webm.verify_content(&media::ebml(b"webm\0\0")), Ok(()));
    let mut bytes = media::ebml(b"webm");
    bytes[4] = 0xff;
    assert_eq!(webm.verify_content(&bytes), Err(ErrorCode::F3));
    bytes[4] = 0;
    assert_eq!(webm.verify_content(&bytes), Err(ErrorCode::F3));
    let mut duplicate = media::ebml(b"webm");
    duplicate[4] = 0x8e;
    duplicate.extend_from_slice(&media::ebml(b"webm")[5..]);
    assert_eq!(webm.verify_content(&duplicate), Err(ErrorCode::F3));
    let mut fake = media::ebml(b"webm");
    fake[5..7].copy_from_slice(&[0x42, 0x86]);
    assert_eq!(webm.verify_content(&fake), Err(ErrorCode::F3));
}

#[test]
fn large_headers_and_eight_byte_ebml_sizes_stream_without_a_size_limit() {
    let guard = FileGuard::new("a.mp4", "video/mp4").unwrap();
    let brands = vec![*b"xxxx"; 20_000];
    let mut bytes = media::ftyp(b"zzzz", &brands);
    let end = bytes.len();
    bytes[end - 4..].copy_from_slice(b"isom");
    let mut signature = guard.signature_guard();
    for chunk in bytes.chunks(3) {
        signature.push(chunk).unwrap();
    }
    signature.finish().unwrap();
    let webm = FileGuard::new("a.webm", "video/webm").unwrap();
    let payload = &media::ebml(b"webm")[5..];
    let mut bytes = b"\x1a\x45\xdf\xa3\x01\0\0\0\0\0\0\x07".to_vec();
    bytes.extend_from_slice(payload);
    assert_eq!(webm.verify_content(&bytes), Ok(()));
    let mut signature = webm.signature_guard();
    for byte in bytes {
        signature.push(&[byte]).unwrap();
    }
    signature.finish().unwrap();
}
