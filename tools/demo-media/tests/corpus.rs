use demo_media::{FIXED_MTIME_MS, Manifest, generate};
use image::{AnimationDecoder, ImageDecoder};
use ring::digest::{SHA256, digest};
use std::{
    collections::HashSet,
    fs,
    io::Cursor,
    path::PathBuf,
    sync::atomic::{AtomicUsize, Ordering},
    time::UNIX_EPOCH,
};

static NEXT: AtomicUsize = AtomicUsize::new(0);

struct CorpusDir(PathBuf);

impl CorpusDir {
    fn new() -> Self {
        let root = PathBuf::from(env!("CARGO_MANIFEST_DIR")).join("../../local/demo-media-tests");
        fs::create_dir_all(&root).unwrap();
        Self(root.canonicalize().unwrap().join(format!(
            "{}-{}",
            std::process::id(),
            NEXT.fetch_add(1, Ordering::Relaxed)
        )))
    }
}

impl Drop for CorpusDir {
    fn drop(&mut self) {
        if self.0.exists() {
            fs::remove_dir_all(&self.0).unwrap();
        }
    }
}

#[test]
fn generated_corpus_decodes_and_covers_the_specification() {
    let root = CorpusDir::new();
    let manifest = generate(&root.0).unwrap();
    assert_eq!(manifest.schema_version, 1);
    assert_eq!(manifest.items.len(), 87);
    let mut paths = HashSet::new();
    let mut formats = HashSet::new();
    for (index, item) in manifest.items.iter().enumerate() {
        assert_eq!(item.id, index as u64 + 1);
        assert!(paths.insert(&item.relative_path));
        assert!(!item.relative_path.contains('\\'));
        assert!(!item.relative_path.split('/').any(|part| part == ".."));
        let path = root.0.join(&item.relative_path);
        let bytes = fs::read(&path).unwrap();
        assert_eq!(bytes.len() as u64, item.size_bytes);
        let hash: String = digest(&SHA256, &bytes)
            .as_ref()
            .iter()
            .map(|byte| format!("{byte:02x}"))
            .collect();
        assert_eq!(hash, item.content_hash);
        assert_eq!(
            fs::metadata(&path)
                .unwrap()
                .modified()
                .unwrap()
                .duration_since(UNIX_EPOCH)
                .unwrap()
                .as_millis(),
            FIXED_MTIME_MS as u128
        );
        formats.insert(item.detected_format.as_str());
        if item.duration_ms.is_none() {
            let pixels = image::load_from_memory(&bytes).unwrap();
            assert_eq!(
                (pixels.width(), pixels.height()),
                (item.width, item.height),
                "{}",
                item.relative_path
            );
            if item.detected_format == "jpeg" {
                let exif = image::codecs::jpeg::JpegDecoder::new(Cursor::new(bytes))
                    .unwrap()
                    .exif_metadata()
                    .unwrap();
                assert_eq!(exif.is_some(), item.exif_date.is_some());
                if let Some(date) = &item.exif_date {
                    let tiff = exif.unwrap();
                    assert_eq!(&tiff[56..75], date.as_bytes());
                    assert_eq!(
                        u16::from_le_bytes(tiff[18..20].try_into().unwrap()),
                        item.orientation
                    );
                }
            }
        }
    }
    assert_eq!(
        formats,
        HashSet::from(["jpeg", "png", "webp", "gif", "bmp", "mp4", "webm"])
    );
    let scenarios: HashSet<_> = manifest
        .items
        .iter()
        .flat_map(|item| item.scenarios.iter().map(String::as_str))
        .collect();
    for scenario in [
        "miui_screenshot_name",
        "camera_name",
        "camera_video_name",
        "whatsapp_image_name",
        "whatsapp_video_name",
        "miui_screenrecorder_name",
        "dark",
        "blurry",
        "tiny",
        "exif_rotation",
        "wrong_extension",
        "date_only",
        "date_policy",
    ] {
        assert!(scenarios.contains(scenario), "{scenario}");
    }
    let cache: Vec<_> = manifest
        .items
        .iter()
        .filter(|item| {
            item.scenarios
                .iter()
                .any(|scenario| scenario == "game_cache")
        })
        .collect();
    assert_eq!(cache.len(), 64);
    assert!(cache.iter().all(|item| {
        item.relative_path
            .starts_with("Android/media/pl.klisza.demo.game/cache/")
            && item.width.is_power_of_two()
            && item.width == item.height
            && item.exif_date.is_none()
            && item.size_bytes < 10_000
    }));
    let first = &manifest.items[0];
    assert_eq!(first.content_hash, manifest.items[1].content_hash);
    assert_ne!(first.content_hash, manifest.items[2].content_hash);
    let dark = image::open(root.0.join("Pictures/Cleaner/dark.jpg"))
        .unwrap()
        .into_luma8();
    assert!(dark.pixels().map(|pixel| pixel[0] as u64).sum::<u64>() / (dark.len() as u64) < 10);
    for name in ["dark.jpg", "blurry.jpg", "tiny.png"] {
        let path = format!("Pictures/Cleaner/{name}");
        let fixture = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("fixtures/cleaner")
            .join(&path);
        assert_eq!(
            fs::read(root.0.join(&path)).unwrap(),
            fs::read(fixture).unwrap(),
            "{path}"
        );
    }
    let gif = fs::read(root.0.join("Pictures/Formats/animated.gif")).unwrap();
    let frames = image::codecs::gif::GifDecoder::new(Cursor::new(gif))
        .unwrap()
        .into_frames()
        .collect_frames()
        .unwrap();
    assert_eq!(frames.len(), 3);
    assert_eq!(frames[0].delay().numer_denom_ms(), (200, 1));
    let roundtrip: Manifest =
        serde_json::from_slice(&fs::read(root.0.join("manifest.json")).unwrap()).unwrap();
    assert_eq!(roundtrip, manifest);
}

#[test]
fn generation_is_reproducible_and_refuses_existing_directories() {
    let first = CorpusDir::new();
    let second = CorpusDir::new();
    assert_eq!(generate(&first.0).unwrap(), generate(&second.0).unwrap());
    let original = fs::read(first.0.join("manifest.json")).unwrap();
    assert!(generate(&first.0).is_err());
    assert_eq!(fs::read(first.0.join("manifest.json")).unwrap(), original);
}

#[test]
fn cli_reports_errors_without_overwriting_files() {
    let root = CorpusDir::new();
    fs::create_dir(&root.0).unwrap();
    fs::write(root.0.join("sentinel"), b"preserve").unwrap();
    let run = |args: &[&str]| {
        std::process::Command::new(env!("CARGO_BIN_EXE_demo-media"))
            .args(args)
            .output()
            .unwrap()
    };
    assert!(run(&["--help"]).status.success());
    assert_eq!(run(&["--unknown"]).status.code(), Some(2));
    assert_eq!(
        run(&["--output", root.0.to_str().unwrap()]).status.code(),
        Some(1)
    );
    assert_eq!(fs::read(root.0.join("sentinel")).unwrap(), b"preserve");
}
