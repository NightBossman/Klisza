mod names;
mod signature;

use crate::protocol::ErrorCode;

pub(crate) use names::{fold_char, is_internal_album_name, same_windows_name};
pub use names::{sanitize_album_name, sanitize_file_name};
pub use signature::SignatureGuard;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FileType {
    Jpeg,
    Png,
    Gif,
    WebP,
    Bmp,
    Heif,
    Avif,
    Tiff,
    JpegXl,
    Mp4,
    Mov,
    ThreeGp,
    Mkv,
    WebM,
}

pub struct AllowedType {
    pub file_type: FileType,
    pub extensions: &'static [&'static str],
    pub mime_types: &'static [&'static str],
}

pub const ALLOWED_TYPES: &[AllowedType] = &[
    AllowedType {
        file_type: FileType::Jpeg,
        extensions: &["jpg", "jpeg"],
        mime_types: &["image/jpeg"],
    },
    AllowedType {
        file_type: FileType::Png,
        extensions: &["png"],
        mime_types: &["image/png"],
    },
    AllowedType {
        file_type: FileType::Gif,
        extensions: &["gif"],
        mime_types: &["image/gif"],
    },
    AllowedType {
        file_type: FileType::WebP,
        extensions: &["webp"],
        mime_types: &["image/webp"],
    },
    AllowedType {
        file_type: FileType::Bmp,
        extensions: &["bmp"],
        mime_types: &["image/bmp"],
    },
    AllowedType {
        file_type: FileType::Heif,
        extensions: &["heic", "heif"],
        mime_types: &["image/heic", "image/heif"],
    },
    AllowedType {
        file_type: FileType::Avif,
        extensions: &["avif"],
        mime_types: &["image/avif"],
    },
    AllowedType {
        file_type: FileType::Tiff,
        extensions: &["dng", "tif", "tiff"],
        mime_types: &["image/x-adobe-dng", "image/tiff"],
    },
    AllowedType {
        file_type: FileType::JpegXl,
        extensions: &["jxl"],
        mime_types: &["image/jxl"],
    },
    AllowedType {
        file_type: FileType::Mp4,
        extensions: &["mp4", "m4v"],
        mime_types: &["video/mp4"],
    },
    AllowedType {
        file_type: FileType::Mov,
        extensions: &["mov"],
        mime_types: &["video/quicktime"],
    },
    AllowedType {
        file_type: FileType::ThreeGp,
        extensions: &["3gp"],
        mime_types: &["video/3gpp"],
    },
    AllowedType {
        file_type: FileType::Mkv,
        extensions: &["mkv"],
        mime_types: &["video/x-matroska"],
    },
    AllowedType {
        file_type: FileType::WebM,
        extensions: &["webm"],
        mime_types: &["video/webm"],
    },
];

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FileGuard {
    pub file_name: String,
    pub file_type: FileType,
}

impl FileGuard {
    pub fn signature_guard(&self) -> SignatureGuard {
        SignatureGuard::new(self.file_type)
    }

    pub fn verify_content(&self, bytes: &[u8]) -> Result<(), ErrorCode> {
        let mut signature = self.signature_guard();
        signature.push(bytes)?;
        signature.finish()
    }

    pub fn new(file_name: &str, mime_type: &str) -> Result<Self, ErrorCode> {
        let file_name = sanitize_file_name(file_name)?;
        let extension = file_name.rsplit_once('.').ok_or(ErrorCode::F3)?.1;
        let allowed = ALLOWED_TYPES
            .iter()
            .find(|allowed| {
                allowed
                    .extensions
                    .iter()
                    .any(|value| extension.eq_ignore_ascii_case(value))
                    && allowed.mime_types.contains(&mime_type)
            })
            .ok_or(ErrorCode::F3)?;
        Ok(Self {
            file_name,
            file_type: allowed.file_type,
        })
    }

    pub fn has_multiple_extensions(file_name: &str) -> bool {
        names::clean_leaf(file_name)
            .trim_start_matches('.')
            .matches('.')
            .count()
            > 1
    }
}
