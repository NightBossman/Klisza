use lucide_gen::{generate, kotlin, write_or_check};
use std::{fs, path::Path};

fn root() -> &'static Path {
    Path::new(env!("CARGO_MANIFEST_DIR"))
        .parent()
        .unwrap()
        .parent()
        .unwrap()
}

#[test]
fn design_table_and_brand_are_complete() {
    let outputs = generate(root()).unwrap();
    assert_eq!(outputs.len(), 55);
    for name in [
        "Heart",
        "Trash2",
        "Fingerprint",
        "Ciemnia",
        "Edit",
        "CircleCheck",
        "VolumeOff",
    ] {
        let source = String::from_utf8(
            outputs
                .iter()
                .find(|(path, _)| path.ends_with(&format!("/{name}.kt")))
                .unwrap()
                .1
                .clone(),
        )
        .unwrap();
        assert!(source.contains(&format!("KliszaIcons.{name}")));
        assert!(source.contains(&format!("KliszaBadgeIcons.{name}")));
        assert!(source.contains("strokeLineWidth = 1.75f"));
        assert!(source.contains("strokeLineWidth = 2.25f"));
    }
}

#[test]
fn filled_variants_keep_the_check_as_a_transparent_cutout() {
    let outputs = generate(root()).unwrap();
    for name in ["Heart", "Play", "CircleCheck"] {
        let source = String::from_utf8(
            outputs
                .iter()
                .find(|(path, _)| path.ends_with(&format!("/{name}.kt")))
                .unwrap()
                .1
                .clone(),
        )
        .unwrap();
        assert!(source.contains(&format!("KliszaIcons.{name}Filled")));
        assert!(source.contains(&format!("KliszaBadgeIcons.{name}Filled")));
        if name == "CircleCheck" {
            assert!(source.contains("pathFillType = PathFillType.EvenOdd"));
            assert!(!source.contains("Color.White"));
        }
    }
}

#[test]
fn paths_support_relative_curves_arcs_and_round_shapes() {
    let svg = r#"<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" fill="none" stroke="black" stroke-linecap="round" stroke-linejoin="round"><path d="m2 3h4v5a2 2 0 0 1 4 0q2 2 4 0z"/><circle cx="12" cy="12" r="2"/><rect x="4" y="4" width="6" height="6" rx="2"/></svg>"#;
    let output = kotlin("Sample", svg).unwrap();
    assert!(output.contains("moveTo(2f, 3f)"));
    assert!(output.contains("lineTo(6f, 3f)"));
    assert!(output.contains("curveTo("));
    assert!(output.contains("quadTo("));
    assert!(output.contains("close()"));
}

#[test]
fn unsupported_effects_and_invalid_inputs_fail() {
    assert!(kotlin("Bad", "invalid XML").is_err());
    let svg = r#"<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24"><g opacity=".5"><path d="M0 0h10v10z"/></g></svg>"#;
    assert!(kotlin("Bad", svg).is_err());
    assert!(
        kotlin(
            "Empty",
            r#"<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24"/>"#
        )
        .is_err()
    );
}

#[test]
fn generation_is_repeatable() {
    assert_eq!(generate(root()).unwrap(), generate(root()).unwrap());
}

#[test]
fn check_detects_edits_missing_and_unexpected_files_without_repairing() {
    let temp = std::env::temp_dir().join(format!("klisza-lucide-test-{}", std::process::id()));
    fs::create_dir_all(&temp).unwrap();
    for dir in ["assets/lucide/icons", "assets/icons/ui", "docs"] {
        fs::create_dir_all(temp.join(dir)).unwrap();
    }
    for file in [
        "assets/lucide/VERSION",
        "assets/lucide/LICENSE",
        "assets/icons/ui/ciemnia-glyph.svg",
        "assets/icons/ui/edit-glyph.svg",
        "docs/DESIGN.md",
    ] {
        fs::copy(root().join(file), temp.join(file)).unwrap();
    }
    for entry in fs::read_dir(root().join("assets/lucide/icons")).unwrap() {
        let entry = entry.unwrap();
        fs::copy(
            entry.path(),
            temp.join("assets/lucide/icons").join(entry.file_name()),
        )
        .unwrap();
    }
    write_or_check(&temp, false).unwrap();
    write_or_check(&temp, true).unwrap();
    let target = temp.join(lucide_gen::OUTPUT).join("Heart.kt");
    let pristine = fs::read_to_string(&target).unwrap();
    fs::write(&target, pristine.replace('\n', "\r\n")).unwrap();
    write_or_check(&temp, true).unwrap();
    fs::write(&target, "manual edit").unwrap();
    assert!(write_or_check(&temp, true).is_err());
    assert_eq!(fs::read_to_string(&target).unwrap(), "manual edit");
    fs::remove_file(&target).unwrap();
    assert!(write_or_check(&temp, true).is_err());
    write_or_check(&temp, false).unwrap();
    fs::write(temp.join(lucide_gen::OUTPUT).join("Stale.kt"), "stale").unwrap();
    assert!(write_or_check(&temp, true).is_err());
    fs::remove_dir_all(temp).unwrap();
}
