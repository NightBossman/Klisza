use image::{DynamicImage, ImageEncoder, ImageFormat, Rgb, RgbImage};
use std::io::Cursor;

pub fn scene(width: u32, height: u32, variant: u32) -> RgbImage {
    RgbImage::from_fn(width, height, |x, y| {
        let u = x * 1000 / width;
        let v = y * 1000 / height;
        let shift = variant * 37 % 180;
        let color = if (u as i32 - 730).pow(2) + (v as i32 - 220).pow(2) < 80 * 80 {
            [252, 213, 130]
        } else if v > 780 + u / 12 {
            [38 + (shift / 4) as u8, 93, 99]
        } else if v > 600 - (u as i32 - 600).unsigned_abs() / 2 {
            [75, 109 + (shift / 6) as u8, 133]
        } else if v > 630 - (u as i32 - 200).unsigned_abs() / 2 {
            [106, 127, 157]
        } else {
            [130 + (shift / 5) as u8, 164 + (v / 30) as u8, 185]
        };
        Rgb(color)
    })
}

pub fn encode(image: RgbImage, format: ImageFormat, quality: u8) -> image::ImageResult<Vec<u8>> {
    let mut output = Cursor::new(Vec::new());
    if format == ImageFormat::Jpeg {
        image::codecs::jpeg::JpegEncoder::new_with_quality(&mut output, quality).write_image(
            image.as_raw(),
            image.width(),
            image.height(),
            image::ExtendedColorType::Rgb8,
        )?;
    } else {
        DynamicImage::ImageRgb8(image).write_to(&mut output, format)?;
    }
    Ok(output.into_inner())
}

pub fn with_exif(jpeg: Vec<u8>, date: &str, orientation: u16) -> Vec<u8> {
    let mut tiff = b"II\x2a\0\x08\0\0\0".to_vec();
    tiff.extend_from_slice(&2_u16.to_le_bytes());
    entry(&mut tiff, 0x0112, 3, 1, orientation as u32);
    entry(&mut tiff, 0x8769, 4, 1, 38);
    tiff.extend_from_slice(&0_u32.to_le_bytes());
    tiff.extend_from_slice(&1_u16.to_le_bytes());
    entry(&mut tiff, 0x9003, 2, 20, 56);
    tiff.extend_from_slice(&0_u32.to_le_bytes());
    assert_eq!(date.len(), 19);
    tiff.extend_from_slice(date.as_bytes());
    tiff.push(0);
    let mut output = b"\xff\xd8\xff\xe1".to_vec();
    output.extend_from_slice(&((tiff.len() + 8) as u16).to_be_bytes());
    output.extend_from_slice(b"Exif\0\0");
    output.extend(tiff);
    output.extend_from_slice(&jpeg[2..]);
    output
}

fn entry(output: &mut Vec<u8>, tag: u16, kind: u16, count: u32, value: u32) {
    output.extend_from_slice(&tag.to_le_bytes());
    output.extend_from_slice(&kind.to_le_bytes());
    output.extend_from_slice(&count.to_le_bytes());
    output.extend_from_slice(&value.to_le_bytes());
}
