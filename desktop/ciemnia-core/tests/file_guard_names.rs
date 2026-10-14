use ciemnia_core::{file_guard::*, protocol::ErrorCode};

#[test]
fn windows_superscript_devices_and_internal_album_folder_are_sanitized() {
    for (input, expected) in [
        ("COM¹", "COM¹_"),
        ("com².jpg", "com²_.jpg"),
        ("LPT³", "LPT³_"),
        ("NUL.txt", "NUL_.txt"),
        (".ciemnia ", ".ciemnia_"),
        (".CIEMNIA.", ".CIEMNIA_"),
        (".cıemnıa", ".cıemnıa_"),
        ("COM0", "COM0"),
        ("LPT0", "LPT0"),
    ] {
        assert_eq!(sanitize_album_name(input), expected, "{input}");
    }
    for input in [
        "COM¹.jpg",
        "COM².jpg",
        "COM³.jpg",
        "lpt¹.jpg",
        "LPT².png",
        "LPT³.gif",
    ] {
        assert!(sanitize_file_name(input).unwrap().contains('_'), "{input}");
    }
    for input in [
        "",
        "   ",
        "...",
        "CON",
        "con",
        "NUL.txt",
        "COM1",
        "Wakacje.",
        "Wakacje ",
        "a/b",
        "a:b",
        "<>:\"/\\|?*",
        "a\u{1f}b",
    ] {
        let result = sanitize_album_name(input);
        assert!(!result.is_empty());
        assert!(!result.ends_with(['.', ' ']));
        assert!(
            !result
                .chars()
                .any(|c| c <= '\u{1f}' || "<>:\"/\\|?*".contains(c))
        );
    }
    for input in ["x".repeat(300), "💡".repeat(300)] {
        assert!(sanitize_album_name(&input).encode_utf16().count() <= 100);
    }
}

#[test]
fn paths_reserved_empty_and_trailing_names_are_safe() {
    for (input, expected) in [
        ("..\\..\\Windows\\x.jpg", "x.jpg"),
        ("a/b\\c.jpg", "c.jpg"),
        ("CON.jpg", "CON_.jpg"),
        ("con.JPG", "con_.JPG"),
        ("PRN.jpeg", "PRN_.jpeg"),
        ("AUX.png", "AUX_.png"),
        ("NUL.gif", "NUL_.gif"),
        ("COM1.jpg", "COM1_.jpg"),
        ("lpt9.jpg", "lpt9_.jpg"),
        ("COM10.jpg", "COM10.jpg"),
        ("CON.backup.jpg", "CON_.backup.jpg"),
        (".jpg", "plik.jpg"),
        ("photo. .jpg", "photo.jpg"),
        ("photo.jpg. ", "photo.jpg"),
        ("..", "plik"),
        ("a<>:\"|?*.jpg", "a_______.jpg"),
    ] {
        assert_eq!(sanitize_file_name(input).unwrap(), expected, "{input:?}");
    }
}

#[test]
fn unicode_nfc_polish_letters_and_direction_controls() {
    assert_eq!(sanitize_file_name("ąęłńóśźż.jpg").unwrap(), "ąęłńóśźż.jpg");
    assert_eq!(
        sanitize_file_name("a\u{328}e\u{328}.jpg").unwrap(),
        "ąę.jpg"
    );
    let controls = [
        '\u{0}', '\u{1f}', '\u{200e}', '\u{200f}', '\u{202a}', '\u{202b}', '\u{202c}', '\u{202d}',
        '\u{202e}', '\u{2066}', '\u{2067}', '\u{2068}', '\u{2069}',
    ];
    for control in controls {
        assert_eq!(
            sanitize_file_name(&format!("a{control}.jpg")).unwrap(),
            "a.jpg"
        );
    }
    assert_eq!(
        FileGuard::new("zdjecie\u{202e}gpj.exe", "image/jpeg"),
        Err(ErrorCode::F3)
    );
}

#[test]
fn file_and_album_limits_preserve_extensions_and_utf16_boundaries() {
    let file = sanitize_file_name(&format!("{}.JPEG", "a".repeat(300))).unwrap();
    assert_eq!(file.len(), 200);
    assert!(file.ends_with(".JPEG"));
    let file = sanitize_file_name(&format!("{}.jpg", "😀".repeat(300))).unwrap();
    assert_eq!(file.encode_utf16().count(), 200);
    assert_eq!(sanitize_album_name(&"a".repeat(300)).len(), 100);
    assert_eq!(
        sanitize_album_name(&"😀".repeat(100))
            .encode_utf16()
            .count(),
        100
    );
    assert_eq!(sanitize_album_name("../CON. "), "CON_");
    assert_eq!(sanitize_album_name("CON.album"), "CON_.album");
    assert_eq!(sanitize_album_name("..\\ąęłńóśźż"), "ąęłńóśźż");
    assert_eq!(sanitize_album_name("... "), "plik");
    assert_eq!(
        sanitize_file_name(&format!("a.{}", "b".repeat(200))),
        Err(ErrorCode::F3)
    );
}

#[test]
fn all_extensions_and_mimes_must_agree() {
    assert_eq!(ALLOWED_TYPES.len(), 14);
    for allowed in ALLOWED_TYPES {
        for extension in allowed.extensions {
            for mime in allowed.mime_types {
                assert_eq!(
                    FileGuard::new(&format!("a.{}", extension.to_uppercase()), mime)
                        .unwrap()
                        .file_type,
                    allowed.file_type
                );
            }
            assert_eq!(
                FileGuard::new(&format!("a.{extension}"), "application/octet-stream"),
                Err(ErrorCode::F3)
            );
        }
    }
    for (name, mime) in [
        ("a.jpg.exe", "image/jpeg"),
        ("a.jpg", "image/png"),
        ("a.exe", "application/octet-stream"),
        ("a", "image/jpeg"),
    ] {
        assert_eq!(FileGuard::new(name, mime), Err(ErrorCode::F3));
    }
    assert!(FileGuard::new("foto.exe.jpg", "image/jpeg").is_ok());
    assert!(FileGuard::has_multiple_extensions("foto.exe.jpg"));
    assert!(FileGuard::has_multiple_extensions("a.jpg.exe"));
    assert!(!FileGuard::has_multiple_extensions("a.b/c.jpg"));
    assert!(!FileGuard::has_multiple_extensions(".jpg"));
}

#[test]
fn allowed_types_match_protocol_table() {
    let protocol = include_str!("../../../docs/PROTOCOL.md");
    let table = protocol
        .split("## 8. Lista dozwolonych typów")
        .nth(1)
        .unwrap()
        .split("## 9.")
        .next()
        .unwrap();
    let rows: Vec<_> = table
        .lines()
        .filter(|line| line.starts_with('|') && line.contains('`'))
        .skip(1)
        .collect();
    assert_eq!(rows.len(), ALLOWED_TYPES.len());
    for (row, allowed) in rows.iter().zip(ALLOWED_TYPES) {
        let cells: Vec<_> = row.split('|').collect();
        assert_eq!(
            cells[2]
                .replace('`', "")
                .split(',')
                .map(str::trim)
                .collect::<Vec<_>>(),
            allowed.mime_types
        );
        assert_eq!(
            cells[3].split(',').map(str::trim).collect::<Vec<_>>(),
            allowed.extensions
        );
    }
}
