mod vector;

use resvg::{tiny_skia, usvg};
use std::{fs, path::Path};
pub use vector::vector_drawable;

pub type Result<T> = std::result::Result<T, Box<dyn std::error::Error>>;
pub const APP_SIZES: &[u32] = &[16, 20, 24, 32, 48, 64, 256];
pub const TRAY_SIZES: &[u32] = &[16, 20, 24, 32, 40, 48];
const KLISZA_ICONS: &str = "assets/icons/klisza";
const ANDROID_RES: &str = "android/app/src/main/res";
/// Launcher layers are converted from the depth SVGs; the flat monochrome and
/// notification icons stay hand-written. Every file is mirrored into `res/`.
pub const ANDROID_ICONS: &[(&str, &str, Option<&str>)] = &[
    ("ic_launcher", "mipmap-anydpi-v26", None),
    (
        "ic_launcher_background",
        "drawable",
        Some("adaptive-background"),
    ),
    (
        "ic_launcher_foreground",
        "drawable",
        Some("adaptive-foreground"),
    ),
    ("ic_launcher_monochrome", "drawable", None),
    ("ic_stat_klisza", "drawable", None),
];

pub fn render(svg: &str, size: u32) -> Result<Vec<u8>> {
    let tree = usvg::Tree::from_str(svg, &usvg::Options::default())?;
    if tree.size().width() != tree.size().height() {
        return Err("Icon source must be square".into());
    }
    let mut pixmap = tiny_skia::Pixmap::new(size, size).ok_or("Invalid icon size")?;
    let scale = size as f32 / tree.size().width();
    resvg::render(
        &tree,
        tiny_skia::Transform::from_scale(scale, scale),
        &mut pixmap.as_mut(),
    );
    Ok(pixmap.encode_png()?)
}

pub fn ico(svg: &str, sizes: &[u32]) -> Result<Vec<u8>> {
    if sizes.is_empty()
        || sizes.iter().any(|size| *size == 0 || *size > 256)
        || sizes.windows(2).any(|pair| pair[0] >= pair[1])
    {
        return Err("ICO sizes must be increasing, unique and between 1 and 256".into());
    }
    let images = sizes
        .iter()
        .map(|size| render(svg, *size))
        .collect::<Result<Vec<_>>>()?;
    let mut result = vec![0, 0, 1, 0];
    result.extend_from_slice(&(sizes.len() as u16).to_le_bytes());
    let mut offset = 6 + 16 * sizes.len() as u32;
    for (size, png) in sizes.iter().zip(&images) {
        result.extend_from_slice(&[*size as u8, *size as u8, 0, 0]);
        result.extend_from_slice(&1u16.to_le_bytes());
        result.extend_from_slice(&32u16.to_le_bytes());
        result.extend_from_slice(&(png.len() as u32).to_le_bytes());
        result.extend_from_slice(&offset.to_le_bytes());
        offset += png.len() as u32;
    }
    for png in images {
        result.extend_from_slice(&png);
    }
    Ok(result)
}

pub fn generate(root: &Path) -> Result<Vec<(String, Vec<u8>)>> {
    let mut outputs = Vec::new();
    for app in ["klisza", "ciemnia"] {
        let svg = fs::read_to_string(root.join(format!("assets/icons/{app}/{app}-icon.svg")))?;
        outputs.push((format!("docs/img/{app}-icon.png"), render(&svg, 512)?));
        if app == "ciemnia" {
            outputs.push((
                "desktop/ciemnia/resources/ciemnia.ico".into(),
                ico(&svg, APP_SIZES)?,
            ));
        }
    }
    for state in ["idle", "receiving", "paused", "unpaired", "error"] {
        for theme in ["light", "dark"] {
            let name = format!("tray-{state}-{theme}");
            let svg =
                fs::read_to_string(root.join(format!("assets/icons/ciemnia/tray/{name}.svg")))?;
            outputs.push((
                format!("desktop/ciemnia/resources/{name}.ico"),
                ico(&svg, TRAY_SIZES)?,
            ));
        }
    }
    for (name, folder, svg) in ANDROID_ICONS {
        let source = format!("{KLISZA_ICONS}/android/{name}.xml");
        let xml = match svg {
            Some(svg) => {
                let svg = fs::read_to_string(root.join(format!("{KLISZA_ICONS}/{svg}.svg")))?;
                let xml = vector_drawable(&svg, 108)?;
                outputs.push((source, xml.clone().into_bytes()));
                xml
            }
            None => fs::read_to_string(root.join(&source))?.replace("\r\n", "\n"),
        };
        outputs.push((
            format!("{ANDROID_RES}/{folder}/{name}.xml"),
            xml.into_bytes(),
        ));
    }
    Ok(outputs)
}

/// Git may check text files out with CRLF, so XML is compared by content lines.
fn same_output(relative: &str, actual: Option<Vec<u8>>, expected: &[u8]) -> bool {
    match actual {
        Some(actual) if relative.ends_with(".xml") => {
            String::from_utf8_lossy(&actual)
                .replace("\r\n", "\n")
                .as_bytes()
                == expected
        }
        actual => actual.as_deref() == Some(expected),
    }
}

pub fn write_or_check(root: &Path, check: bool) -> Result<()> {
    let outputs = generate(root)?;
    for (relative, expected) in &outputs {
        let path = root.join(relative);
        if check {
            if !same_output(relative, fs::read(&path).ok(), expected) {
                return Err(format!(
                    "Generated file differs or is missing: {relative}; run cargo run -p icon-gen"
                )
                .into());
            }
        } else {
            fs::create_dir_all(path.parent().unwrap())?;
            fs::write(path, expected)?;
        }
    }
    for entry in fs::read_dir(root.join("desktop/ciemnia/resources"))? {
        let path = entry?.path();
        if path.extension().is_some_and(|extension| extension == "ico")
            && !outputs
                .iter()
                .any(|(relative, _)| root.join(relative) == path)
        {
            return Err(format!("Unexpected generated ICO file: {}", path.display()).into());
        }
    }
    Ok(())
}
