mod pictures;

use image::{ImageFormat, Rgb, RgbImage};
use ring::digest::{SHA256, digest};
use serde::{Deserialize, Serialize};
use std::{
    error::Error,
    fs::{self, File},
    io::Write,
    path::Path,
    time::{Duration, UNIX_EPOCH},
};

pub type Result<T> = std::result::Result<T, Box<dyn Error>>;
pub const FIXED_MTIME_MS: u64 = 1_791_028_800_000;

#[derive(Debug, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct Manifest {
    pub schema_version: u32,
    pub items: Vec<DemoMediaRecord>,
}

#[derive(Debug, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct DemoMediaRecord {
    pub id: u64,
    pub relative_path: String,
    pub detected_format: String,
    pub width: u32,
    pub height: u32,
    pub duration_ms: Option<u32>,
    pub mtime_ms: u64,
    pub exif_date: Option<String>,
    pub orientation: u16,
    pub source_app: Option<String>,
    pub size_bytes: u64,
    pub content_hash: String,
    pub scenarios: Vec<String>,
}

struct Corpus<'a> {
    root: &'a Path,
    manifest: Manifest,
}

impl Corpus<'_> {
    fn image(
        &mut self,
        path: &str,
        pixels: RgbImage,
        format: ImageFormat,
        quality: u8,
        scenarios: &[&str],
    ) -> Result<()> {
        let (width, height) = pixels.dimensions();
        let bytes = pictures::encode(pixels, format, quality)?;
        let detected = match format {
            ImageFormat::Jpeg => "jpeg",
            ImageFormat::Png => "png",
            ImageFormat::WebP => "webp",
            ImageFormat::Bmp => "bmp",
            _ => unreachable!(),
        };
        self.add(path, &bytes, detected, (width, height), scenarios)?;
        Ok(())
    }

    fn exif(
        &mut self,
        path: &str,
        pixels: RgbImage,
        date: &str,
        orientation: u16,
        scenarios: &[&str],
    ) -> Result<()> {
        let dimensions = pixels.dimensions();
        let bytes = pictures::with_exif(
            pictures::encode(pixels, ImageFormat::Jpeg, 92)?,
            date,
            orientation,
        );
        let item = self.add(path, &bytes, "jpeg", dimensions, scenarios)?;
        item.exif_date = Some(date.to_owned());
        item.orientation = orientation;
        Ok(())
    }

    fn add(
        &mut self,
        path: &str,
        bytes: &[u8],
        format: &str,
        dimensions: (u32, u32),
        scenarios: &[&str],
    ) -> Result<&mut DemoMediaRecord> {
        let target = self.root.join(path);
        fs::create_dir_all(target.parent().unwrap())?;
        let mut file = File::create_new(target)?;
        file.write_all(bytes)?;
        file.set_modified(UNIX_EPOCH + Duration::from_millis(FIXED_MTIME_MS))?;
        self.manifest.items.push(DemoMediaRecord {
            id: self.manifest.items.len() as u64 + 1,
            relative_path: path.to_owned(),
            detected_format: format.to_owned(),
            width: dimensions.0,
            height: dimensions.1,
            duration_ms: None,
            mtime_ms: FIXED_MTIME_MS,
            exif_date: None,
            orientation: 1,
            source_app: None,
            size_bytes: bytes.len() as u64,
            content_hash: digest(&SHA256, bytes)
                .as_ref()
                .iter()
                .map(|byte| format!("{byte:02x}"))
                .collect(),
            scenarios: scenarios.iter().map(|value| (*value).to_owned()).collect(),
        });
        Ok(self.manifest.items.last_mut().unwrap())
    }
}

pub fn generate(output: &Path) -> Result<Manifest> {
    if let Some(parent) = output.parent().filter(|path| !path.as_os_str().is_empty()) {
        fs::create_dir_all(parent)?;
    }
    fs::create_dir(output)?;
    let mut corpus = Corpus {
        root: output,
        manifest: Manifest {
            schema_version: 1,
            items: Vec::new(),
        },
    };
    let base = pictures::scene(960, 640, 0);
    for path in [
        "DCIM/Camera/IMG_20261003_091011.jpg",
        "Pictures/Duplicates/camera-copy.jpg",
    ] {
        corpus.exif(
            path,
            base.clone(),
            "2026:10:03 09:10:11",
            1,
            &["camera_name", "exif", "exact_duplicate"],
        )?;
    }
    corpus.image(
        "Pictures/Duplicates/recompressed.jpg",
        base.clone(),
        ImageFormat::Jpeg,
        45,
        &["recompressed", "no_exif"],
    )?;
    corpus.image(
        "Pictures/Duplicates/resized.jpg",
        image::imageops::resize(&base, 480, 320, image::imageops::FilterType::Triangle),
        ImageFormat::Jpeg,
        80,
        &["similar", "resized"],
    )?;
    corpus.image(
        "Pictures/Cleaner/dark.jpg",
        RgbImage::from_fn(640, 480, |x, y| Rgb([((x + y) % 6) as u8; 3])),
        ImageFormat::Jpeg,
        90,
        &["dark", "no_exif"],
    )?;
    corpus.image(
        "Pictures/Cleaner/blurry.jpg",
        image::imageops::blur(&base, 24.0),
        ImageFormat::Jpeg,
        90,
        &["blurry", "no_exif"],
    )?;
    corpus.image(
        "Pictures/Cleaner/tiny.png",
        pictures::scene(48, 32, 1),
        ImageFormat::Png,
        90,
        &["tiny"],
    )?;
    corpus.image(
        "Pictures/WhatsApp/IMG-20260920-WA0001.jpg",
        pictures::scene(640, 480, 2),
        ImageFormat::Jpeg,
        80,
        &["whatsapp_image_name", "date_only", "no_exif"],
    )?;
    let screenshot = pictures::encode(pictures::scene(360, 800, 3), ImageFormat::Jpeg, 90)?;
    corpus
        .add(
            "Pictures/Screenshots/Screenshot_2026-10-03-03-50-09-785_com.instagram.android.jpg",
            &screenshot,
            "jpeg",
            (360, 800),
            &["miui_screenshot_name", "no_exif"],
        )?
        .source_app = Some("com.instagram.android".to_owned());
    corpus.exif(
        "DCIM/Camera/IMG_20260901_121314_rotated.jpg",
        pictures::scene(640, 960, 4),
        "2026:09:01 12:13:14",
        6,
        &["exif_rotation"],
    )?;
    for (name, date) in [
        ("epoch", "1970:01:01 00:00:00"),
        ("old", "1980:01:01 00:00:00"),
        ("future", "2099:01:01 00:00:00"),
        ("dst", "2026:10:25 02:30:00"),
    ] {
        corpus.exif(
            &format!("Pictures/Dates/{name}.jpg"),
            pictures::scene(320, 240, 5),
            date,
            1,
            &["date_policy"],
        )?;
    }
    for (extension, format, width, height) in [
        ("png", ImageFormat::Png, 800, 600),
        ("webp", ImageFormat::WebP, 600, 800),
        ("bmp", ImageFormat::Bmp, 256, 128),
    ] {
        corpus.image(
            &format!("Pictures/Formats/scene.{extension}"),
            pictures::scene(width, height, 6),
            format,
            90,
            &["format", "no_exif"],
        )?;
    }
    let webp = pictures::encode(pictures::scene(320, 200, 7), ImageFormat::WebP, 90)?;
    corpus.add(
        "Pictures/Formats/webp-with-jpg-extension.jpg",
        &webp,
        "webp",
        (320, 200),
        &["wrong_extension"],
    )?;
    let mut gif = Vec::new();
    {
        let mut encoder = image::codecs::gif::GifEncoder::new_with_speed(&mut gif, 10);
        encoder.set_repeat(image::codecs::gif::Repeat::Infinite)?;
        for variant in [0, 4, 8] {
            let rgba =
                image::DynamicImage::ImageRgb8(pictures::scene(160, 120, variant)).into_rgba8();
            encoder.encode_frame(image::Frame::from_parts(
                rgba,
                0,
                0,
                image::Delay::from_numer_denom_ms(200, 1),
            ))?;
        }
    }
    corpus.add(
        "Pictures/Formats/animated.gif",
        &gif,
        "gif",
        (160, 120),
        &["animated"],
    )?;
    for (path, scenarios) in [
        (
            "DCIM/Camera/VID_20261003_101112.mp4",
            &["camera_video_name"][..],
        ),
        (
            "Movies/WhatsApp/VID-20260920-WA0002.mp4",
            &["whatsapp_video_name", "date_only"][..],
        ),
        (
            "Movies/ScreenRecorder/Screenrecorder-2026-10-03-11-12-13-456.mp4",
            &["miui_screenrecorder_name"][..],
        ),
    ] {
        corpus
            .add(
                path,
                include_bytes!("../fixtures/landscape.mp4"),
                "mp4",
                (320, 180),
                scenarios,
            )?
            .duration_ms = Some(2000);
    }
    corpus
        .add(
            "Movies/Demo/portrait.webm",
            include_bytes!("../fixtures/portrait.webm"),
            "webm",
            (180, 320),
            &["video", "silent"],
        )?
        .duration_ms = Some(1000);
    for index in 0..64 {
        let dimension = [32, 64, 128, 256][index as usize % 4];
        let format = if index % 2 == 0 {
            ImageFormat::Png
        } else {
            ImageFormat::WebP
        };
        let extension = if index % 2 == 0 { "png" } else { "webp" };
        corpus.image(
            &format!("Android/media/pl.klisza.demo.game/cache/{index:032x}.{extension}"),
            pictures::scene(dimension, dimension, index),
            format,
            90,
            &["game_cache", "no_exif"],
        )?;
    }
    serde_json::to_writer_pretty(
        File::create(output.join("manifest.json"))?,
        &corpus.manifest,
    )?;
    Ok(corpus.manifest)
}
