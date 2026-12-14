mod vector;

use resvg::{
    tiny_skia,
    usvg::{self, fontdb},
};
use std::{fs, path::Path, sync::Arc};
pub use vector::vector_drawable;

pub type Result<T> = std::result::Result<T, Box<dyn std::error::Error>>;
pub const APP_SIZES: &[u32] = &[16, 20, 24, 32, 48, 64, 256];
/// Gradients and soft rings turn into noise at these sizes, so Ciemnia takes
/// them from the flat `ciemnia-icon-small.svg` (DS-GRAFIKA-1).
pub const SMALL_APP_SIZES: &[u32] = &[16, 20, 24];
pub const TRAY_SIZES: &[u32] = &[16, 20, 24, 32, 40, 48];
const KLISZA_ICONS: &str = "assets/icons/klisza";
const ANDROID_RES: &str = "android/app/src/main/res";
pub const FONT: &str = "android/core/designsystem/src/main/res/font/instrument_sans.ttf";
/// README banners follow GitHub's colour scheme through `<picture>`, so each
/// theme has its own source; all of them embed the icon composites by path.
pub const GRAPHICS: &[(&str, &str)] = &[
    (
        "assets/readme/banner-light.svg",
        "docs/img/banner-light.png",
    ),
    ("assets/readme/banner-dark.svg", "docs/img/banner-dark.png"),
    (
        "assets/social/social-preview.svg",
        "assets/social/social-preview.png",
    ),
];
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

/// Only the bundled Instrument Sans is loaded, so the PNG never depends on the
/// fonts of the machine; usvg drops text it cannot shape, which is an error here.
pub fn render_graphic(root: &Path, source: &str) -> Result<Vec<u8>> {
    let path = root.join(source);
    let svg = fs::read_to_string(&path)?;
    let mut fonts = fontdb::Database::new();
    fonts.load_font_data(fs::read(root.join(FONT))?);
    let options = usvg::Options {
        resources_dir: path.parent().map(Path::to_path_buf),
        font_family: "Instrument Sans".into(),
        fontdb: Arc::new(fonts),
        ..Default::default()
    };
    let tree = usvg::Tree::from_str(&svg, &options)?;
    if text_nodes(tree.root()) != svg.matches("<text").count() {
        return Err(format!("Text in {source} could not be set in Instrument Sans").into());
    }
    let size = tree.size().to_int_size();
    let mut pixmap =
        tiny_skia::Pixmap::new(size.width(), size.height()).ok_or("Invalid graphic size")?;
    resvg::render(&tree, tiny_skia::Transform::default(), &mut pixmap.as_mut());
    Ok(pixmap.encode_png()?)
}

fn text_nodes(group: &usvg::Group) -> usize {
    group
        .children()
        .iter()
        .map(|node| match node {
            usvg::Node::Group(group) => text_nodes(group),
            usvg::Node::Text(_) => 1,
            _ => 0,
        })
        .sum()
}

pub fn ico(svg: &str, sizes: &[u32]) -> Result<Vec<u8>> {
    ico_frames(&sizes.iter().map(|size| (svg, *size)).collect::<Vec<_>>())
}

pub fn ico_frames(frames: &[(&str, u32)]) -> Result<Vec<u8>> {
    let sizes: Vec<_> = frames.iter().map(|(_, size)| *size).collect();
    if sizes.is_empty()
        || sizes.iter().any(|size| *size == 0 || *size > 256)
        || sizes.windows(2).any(|pair| pair[0] >= pair[1])
    {
        return Err("ICO sizes must be increasing, unique and between 1 and 256".into());
    }
    let images = frames
        .iter()
        .map(|(svg, size)| render(svg, *size))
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
            let small =
                fs::read_to_string(root.join("assets/icons/ciemnia/ciemnia-icon-small.svg"))?;
            let frames: Vec<_> = APP_SIZES
                .iter()
                .map(|size| match SMALL_APP_SIZES.contains(size) {
                    true => (small.as_str(), *size),
                    false => (svg.as_str(), *size),
                })
                .collect();
            outputs.push((
                "desktop/ciemnia/resources/ciemnia.ico".into(),
                ico_frames(&frames)?,
            ));
        }
    }
    for (source, target) in GRAPHICS {
        outputs.push(((*target).into(), render_graphic(root, source)?));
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
        let header =
            |from: &str| format!("<!-- Generated by icon-gen from {from}; do not edit. -->\n");
        let xml = match svg {
            Some(svg) => {
                let svg = format!("{KLISZA_ICONS}/{svg}.svg");
                let body = vector_drawable(&fs::read_to_string(root.join(&svg))?, 108)?;
                let xml = header(&svg) + &body;
                outputs.push((source, xml.clone().into_bytes()));
                xml
            }
            None => {
                header(&source) + &fs::read_to_string(root.join(&source))?.replace("\r\n", "\n")
            }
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
