use icon_gen::{APP_SIZES, TRAY_SIZES, generate, ico, render, vector_drawable, write_or_check};
use resvg::tiny_skia::{Pixmap, PixmapPaint, Transform};
use std::{collections::BTreeSet, fs, path::Path};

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
    assert_eq!(outputs.len(), 20);
    assert_eq!(outputs, generate(root()).unwrap());
    let (mirrors, sources): (Vec<_>, Vec<_>) = outputs
        .iter()
        .partition(|(path, _)| path.starts_with("android/app/src/main/res/"));
    for (index, (_, bytes)) in sources.iter().enumerate() {
        assert!(sources[..index].iter().all(|(_, other)| other != bytes));
    }
    assert_eq!(mirrors.len(), 5);
    for (path, bytes) in mirrors {
        let name = Path::new(path).file_name().unwrap();
        let source = root().join("assets/icons/klisza/android").join(name);
        let source = fs::read_to_string(source).unwrap().replace("\r\n", "\n");
        assert_eq!(source.as_bytes(), bytes.as_slice(), "{path}");
    }
}

#[test]
fn launcher_layers_have_depth_and_system_tinted_icons_stay_flat() {
    let xml = |name: &str| {
        fs::read_to_string(root().join(format!("assets/icons/klisza/android/{name}.xml"))).unwrap()
    };
    for name in ["ic_launcher_background", "ic_launcher_foreground"] {
        let text = xml(name);
        assert!(text.contains("android:type=\"linear\""), "{name}");
        assert!(text.contains("android:type=\"radial\""), "{name}");
        assert!(text.contains("android:fillAlpha="), "{name}");
    }
    for name in ["ic_launcher_monochrome", "ic_stat_klisza"] {
        let text = xml(name);
        assert!(
            !text.contains("gradient") && !text.contains("Alpha"),
            "{name}"
        );
        let colors: BTreeSet<_> = text
            .match_indices("Color=\"#")
            .map(|(index, _)| &text[index + 8..index + 16])
            .filter(|color| *color != "00000000")
            .collect();
        assert_eq!(colors.len(), 1, "{name}");
    }
}

#[test]
fn klisza_composite_matches_its_adaptive_layers() {
    let read = |name: &str| {
        fs::read_to_string(root().join(format!("assets/icons/klisza/{name}.svg"))).unwrap()
    };
    let image = |name: &str, size| Pixmap::decode_png(&render(&read(name), size).unwrap()).unwrap();
    let mut layers = image("adaptive-background", 108);
    let front = image("adaptive-foreground", 108);
    layers.draw_pixmap(
        0,
        0,
        front.as_ref(),
        &PixmapPaint::default(),
        Transform::identity(),
        None,
    );
    let icon = image("klisza-icon", 72);
    let mut compared = 0;
    for y in 0..72 {
        for x in 0..72 {
            let expected = icon.pixel(x, y).unwrap();
            if expected.alpha() < 255 {
                continue;
            }
            let actual = layers.pixel(x + 18, y + 18).unwrap();
            for (a, b) in [
                (expected.red(), actual.red()),
                (expected.green(), actual.green()),
                (expected.blue(), actual.blue()),
            ] {
                assert!(a.abs_diff(b) <= 2, "pixel {x},{y}: {a} vs {b}");
            }
            compared += 1;
        }
    }
    assert!(compared > 4500, "{compared}");
}

#[test]
fn vector_drawable_maps_supported_features_and_rejects_the_rest() {
    let svg = |body: &str| {
        format!(
            r##"<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10" width="10" height="10"><defs>
<linearGradient id="l" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="10" y2="0">
<stop offset="0" stop-color="#FF0000" stop-opacity="0.5"/><stop offset="1" stop-color="#0000FF"/></linearGradient>
<radialGradient id="f" gradientUnits="userSpaceOnUse" cx="5" cy="5" r="5" fx="3" fy="5">
<stop offset="0" stop-color="#FF0000"/><stop offset="1" stop-color="#0000FF"/></radialGradient>
<clipPath id="c"><path d="M0,0 L5,0 L5,5 Z"/></clipPath></defs>{body}</svg>"##
        )
    };
    let xml = vector_drawable(
        &svg(
            r##"<g clip-path="url(#c)"><path d="M0,0 L10,0 L10,10 Z M2,2 L3,2 L3,3 Z" fill="url(#l)"
fill-opacity="0.25" fill-rule="evenodd"/></g><path d="M1,1 L9,9" fill="none" stroke="#123456"
stroke-width="2" stroke-opacity="0.5" stroke-linecap="round"/>"##,
        ),
        24,
    )
    .unwrap();
    for expected in [
        "android:width=\"24dp\" android:height=\"24dp\"",
        "android:viewportWidth=\"10\" android:viewportHeight=\"10\"",
        "<clip-path android:pathData=\"M0,0 L5,0 L5,5 Z\"/>",
        "android:fillAlpha=\"0.25\" android:fillType=\"evenOdd\"",
        "android:startX=\"0\" android:startY=\"0\" android:endX=\"10\" android:endY=\"0\"",
        "<item android:offset=\"0\" android:color=\"#80FF0000\"/>",
        "<item android:offset=\"1\" android:color=\"#FF0000FF\"/>",
        "android:strokeColor=\"#FF123456\" android:strokeWidth=\"2\" android:strokeAlpha=\"0.5\" \
         android:strokeLineCap=\"round\"",
    ] {
        assert!(xml.contains(expected), "{expected}\n{xml}");
    }
    for unsupported in [
        r#"<g opacity="0.5"><path d="M0,0 L1,1 L0,1 Z"/></g>"#,
        r#"<g transform="rotate(10)"><path d="M0,0 L1,1 L0,1 Z"/></g>"#,
        r#"<path d="M0,0 L1,1 L0,1 Z" fill="none" stroke="red" stroke-dasharray="1 1"/>"#,
        r#"<path d="M0,0 L9,9 L0,9 Z" fill="url(#f)"/>"#,
    ] {
        assert!(
            vector_drawable(&svg(unsupported), 24).is_err(),
            "{unsupported}"
        );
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
    for app in ["klisza", "klisza/android", "ciemnia", "ciemnia/tray"] {
        let dir = format!("assets/icons/{app}");
        fs::create_dir_all(temp.join(&dir)).unwrap();
        for entry in fs::read_dir(root().join(&dir)).unwrap() {
            let entry = entry.unwrap();
            if entry
                .path()
                .extension()
                .is_some_and(|ext| ext == "svg" || ext == "xml")
            {
                fs::copy(entry.path(), temp.join(&dir).join(entry.file_name())).unwrap();
            }
        }
    }
    write_or_check(&temp, false).unwrap();
    write_or_check(&temp, true).unwrap();
    let res = temp.join("android/app/src/main/res/drawable/ic_launcher_foreground.xml");
    let generated = fs::read_to_string(&res).unwrap();
    fs::write(&res, generated.replace('\n', "\r\n")).unwrap();
    write_or_check(&temp, true).unwrap();
    fs::write(&res, generated.replace("#FF22180F", "#FF000000")).unwrap();
    assert!(write_or_check(&temp, true).is_err());
    fs::write(&res, &generated).unwrap();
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
