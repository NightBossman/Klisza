use icon_gen::{APP_SIZES, TRAY_SIZES, generate, ico, render, write_or_check};
use resvg::tiny_skia::Pixmap;
use std::{fs, path::Path};

fn root() -> &'static Path {
    Path::new(env!("CARGO_MANIFEST_DIR"))
        .parent()
        .unwrap()
        .parent()
        .unwrap()
}
fn svg(name: &str) -> String {
    fs::read_to_string(root().join(format!("assets/icons/ciemnia/tray/tray-{name}.svg"))).unwrap()
}

#[test]
fn ico_directory_and_every_png_frame_have_correct_sizes_and_alpha() {
    for sizes in [APP_SIZES, TRAY_SIZES] {
        let bytes = ico(&svg("idle-light"), sizes).unwrap();
        assert_eq!(&bytes[..4], &[0, 0, 1, 0]);
        assert_eq!(
            u16::from_le_bytes(bytes[4..6].try_into().unwrap()) as usize,
            sizes.len()
        );
        let mut end = 6 + sizes.len() * 16;
        for (index, size) in sizes.iter().enumerate() {
            let pos = 6 + index * 16;
            assert_eq!(bytes[pos], *size as u8);
            assert_eq!(bytes[pos + 1], *size as u8);
            let length = u32::from_le_bytes(bytes[pos + 8..pos + 12].try_into().unwrap()) as usize;
            let offset = u32::from_le_bytes(bytes[pos + 12..pos + 16].try_into().unwrap()) as usize;
            assert_eq!(offset, end);
            let image = Pixmap::decode_png(&bytes[offset..offset + length]).unwrap();
            assert_eq!((image.width(), image.height()), (*size, *size));
            assert!(image.pixels().iter().any(|pixel| pixel.alpha() == 0));
            assert!(image.pixels().iter().any(|pixel| pixel.alpha() > 0));
            end += length;
        }
        assert_eq!(end, bytes.len());
    }
}

#[test]
fn all_states_and_themes_are_generated_deterministically() {
    let outputs = generate(root()).unwrap();
    assert_eq!(outputs.len(), 13);
    assert_eq!(outputs, generate(root()).unwrap());
    for (index, (_, bytes)) in outputs.iter().enumerate() {
        assert!(outputs[..index].iter().all(|(_, other)| other != bytes));
    }
}

#[test]
fn tray_state_pixels_match_design() {
    for theme in ["light", "dark"] {
        let image = |state| {
            Pixmap::decode_png(&render(&svg(&format!("{state}-{theme}")), 32).unwrap()).unwrap()
        };
        let idle = image("idle");
        let paused = image("paused");
        let unpaired = image("unpaired");
        let receiving = image("receiving");
        let error = image("error");
        assert_eq!(idle.pixel(10, 10).unwrap().alpha(), 255);
        assert_eq!(unpaired.pixel(10, 10).unwrap().alpha(), 0);
        let alpha = paused
            .pixels()
            .iter()
            .map(|pixel| pixel.alpha())
            .max()
            .unwrap();
        assert!((113..=116).contains(&alpha));
        let lamp = receiving.pixel(10, 10).unwrap().demultiply();
        assert_eq!((lamp.red(), lamp.green(), lamp.blue()), (242, 84, 45));
        assert!(
            error
                .pixels()
                .iter()
                .any(|p| p.alpha() == 255 && u16::from(p.red()) > u16::from(p.green()) * 2)
        );
    }
}

#[test]
fn invalid_sizes_and_svg_are_rejected() {
    for sizes in [&[][..], &[0][..], &[257][..], &[24, 16][..], &[16, 16][..]] {
        assert!(ico(&svg("idle-light"), sizes).is_err());
    }
    assert!(render("invalid", 16).is_err());
}

#[test]
fn check_detects_binary_edits_missing_and_extra_icons_without_repairing() {
    let temp = std::env::temp_dir().join(format!("klisza-icon-test-{}", std::process::id()));
    for app in ["klisza", "ciemnia", "ciemnia/tray"] {
        let dir = format!("assets/icons/{app}");
        fs::create_dir_all(temp.join(&dir)).unwrap();
        for entry in fs::read_dir(root().join(&dir)).unwrap() {
            let entry = entry.unwrap();
            if entry.path().extension().is_some_and(|ext| ext == "svg") {
                fs::copy(entry.path(), temp.join(&dir).join(entry.file_name())).unwrap();
            }
        }
    }
    write_or_check(&temp, false).unwrap();
    write_or_check(&temp, true).unwrap();
    let target = temp.join("desktop/ciemnia/resources/ciemnia.ico");
    fs::write(&target, "manual edit").unwrap();
    assert!(write_or_check(&temp, true).is_err());
    assert_eq!(fs::read(&target).unwrap(), b"manual edit");
    fs::remove_file(&target).unwrap();
    assert!(write_or_check(&temp, true).is_err());
    write_or_check(&temp, false).unwrap();
    fs::write(temp.join("desktop/ciemnia/resources/stale.ico"), "stale").unwrap();
    assert!(write_or_check(&temp, true).is_err());
    fs::remove_dir_all(temp).unwrap();
}
