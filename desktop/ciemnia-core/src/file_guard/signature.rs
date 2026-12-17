use super::FileType;
use crate::protocol::ErrorCode;

enum State {
    Prefix(Vec<u8>),
    Ftyp {
        remaining: u64,
        to_eof: bool,
        word: Vec<u8>,
        matched: bool,
    },
    Ebml {
        remaining: u64,
        element: Element,
        doc_type: bool,
    },
    Accepted,
    Rejected,
}

enum Element {
    Header(Vec<u8>),
    Data {
        remaining: u64,
        doc_type: bool,
        position: u64,
    },
}

pub struct SignatureGuard {
    file_type: FileType,
    state: State,
}

impl SignatureGuard {
    pub(super) fn new(file_type: FileType) -> Self {
        Self {
            file_type,
            state: State::Prefix(Vec::new()),
        }
    }

    pub fn push(&mut self, bytes: &[u8]) -> Result<(), ErrorCode> {
        for &byte in bytes {
            if matches!(self.state, State::Accepted) {
                return Ok(());
            }
            if self.step(byte).is_err() {
                self.state = State::Rejected;
                return Err(ErrorCode::F3);
            }
        }
        if matches!(self.state, State::Rejected) {
            Err(ErrorCode::F3)
        } else {
            Ok(())
        }
    }

    pub fn is_accepted(&self) -> bool {
        matches!(self.state, State::Accepted)
    }

    pub fn finish(&self) -> Result<(), ErrorCode> {
        if matches!(self.state, State::Accepted)
            || matches!(&self.state, State::Ftyp { to_eof: true, matched: true, word, .. } if word.is_empty())
        {
            Ok(())
        } else {
            Err(ErrorCode::F3)
        }
    }

    fn step(&mut self, byte: u8) -> Result<(), ()> {
        let next = match &mut self.state {
            State::Prefix(prefix) => {
                prefix.push(byte);
                inspect_prefix(self.file_type, prefix)?
            }
            State::Ftyp {
                remaining,
                to_eof,
                word,
                matched,
            } => {
                word.push(byte);
                if !*to_eof {
                    *remaining -= 1;
                }
                if word.len() == 4 {
                    *matched |= brand_matches(self.file_type, word);
                    word.clear();
                }
                if !*to_eof && *remaining == 0 {
                    if !*matched {
                        return Err(());
                    }
                    Some(State::Accepted)
                } else {
                    None
                }
            }
            State::Ebml {
                remaining,
                element,
                doc_type,
            } => {
                *remaining -= 1;
                match element {
                    Element::Header(header) => {
                        header.push(byte);
                        if let Some((id, size)) = element_header(header)? {
                            if size > *remaining {
                                return Err(());
                            }
                            let is_doc_type = id == 0x4282;
                            if is_doc_type
                                && (*doc_type || size < doc_type_bytes(self.file_type).len() as u64)
                            {
                                return Err(());
                            }
                            *doc_type |= is_doc_type;
                            *element = if size == 0 {
                                Element::Header(Vec::new())
                            } else {
                                Element::Data {
                                    remaining: size,
                                    doc_type: is_doc_type,
                                    position: 0,
                                }
                            };
                        }
                    }
                    Element::Data {
                        remaining: size,
                        doc_type: is_doc_type,
                        position,
                    } => {
                        if *is_doc_type {
                            let expected = doc_type_bytes(self.file_type)
                                .get(*position as usize)
                                .copied()
                                .unwrap_or(0);
                            if byte != expected {
                                return Err(());
                            }
                        }
                        *position += 1;
                        *size -= 1;
                        if *size == 0 {
                            *element = Element::Header(Vec::new());
                        }
                    }
                }
                if *remaining == 0 {
                    if !*doc_type || !matches!(element, Element::Header(h) if h.is_empty()) {
                        return Err(());
                    }
                    Some(State::Accepted)
                } else {
                    None
                }
            }
            State::Accepted => None,
            State::Rejected => return Err(()),
        };
        if let Some(next) = next {
            self.state = next;
        }
        Ok(())
    }
}

fn inspect_prefix(file_type: FileType, bytes: &[u8]) -> Result<Option<State>, ()> {
    let signatures: &[&[u8]] = match file_type {
        FileType::Jpeg => &[b"\xff\xd8\xff"],
        FileType::Png => &[b"\x89PNG\r\n\x1a\n"],
        FileType::Gif => &[b"GIF87a", b"GIF89a"],
        FileType::Bmp => &[b"BM"],
        FileType::Tiff => &[b"II\x2a\0", b"MM\0\x2a"],
        FileType::JpegXl => &[b"\xff\x0a", b"\0\0\0\x0cJXL "],
        FileType::WebP => {
            if bytes.len() <= 4 && !b"RIFF".starts_with(bytes) {
                return Err(());
            }
            if bytes.len() > 8 && !b"WEBP".starts_with(&bytes[8..]) {
                return Err(());
            }
            return Ok((bytes.len() == 12).then_some(State::Accepted));
        }
        FileType::Mkv | FileType::WebM => {
            if bytes.len() <= 4 {
                return if b"\x1a\x45\xdf\xa3".starts_with(bytes) {
                    Ok(None)
                } else {
                    Err(())
                };
            }
            return match vint(&bytes[4..], false)? {
                None => Ok(None),
                Some((size, _)) if size > 0 => Ok(Some(State::Ebml {
                    remaining: size,
                    element: Element::Header(Vec::new()),
                    doc_type: false,
                })),
                _ => Err(()),
            };
        }
        FileType::Heif | FileType::Avif | FileType::Mp4 | FileType::Mov | FileType::ThreeGp => {
            return inspect_ftyp(file_type, bytes);
        }
    };
    if signatures.contains(&bytes) {
        return Ok(Some(State::Accepted));
    }
    if signatures
        .iter()
        .any(|signature| signature.starts_with(bytes))
    {
        Ok(None)
    } else {
        Err(())
    }
}

fn inspect_ftyp(file_type: FileType, bytes: &[u8]) -> Result<Option<State>, ()> {
    if bytes.len() > 4 && bytes.len() <= 8 && !b"ftyp".starts_with(&bytes[4..]) {
        return Err(());
    }
    if bytes.len() < 8 {
        return Ok(None);
    }
    let size = u32::from_be_bytes(bytes[..4].try_into().unwrap());
    let (size, header) = if size == 1 {
        if bytes.len() < 16 {
            return Ok(None);
        }
        (u64::from_be_bytes(bytes[8..16].try_into().unwrap()), 24)
    } else {
        (u64::from(size), 16)
    };
    let to_eof = size == 0 && header == 16;
    if !to_eof && (size < header as u64 || !(size - header as u64).is_multiple_of(4)) {
        return Err(());
    }
    if bytes.len() < header {
        return Ok(None);
    }
    let matched = brand_matches(file_type, &bytes[header - 8..header - 4]);
    let remaining = size.saturating_sub(header as u64);
    if !to_eof && remaining == 0 {
        return if matched {
            Ok(Some(State::Accepted))
        } else {
            Err(())
        };
    }
    Ok(Some(State::Ftyp {
        remaining,
        to_eof,
        word: Vec::new(),
        matched,
    }))
}

fn brand_matches(file_type: FileType, brand: &[u8]) -> bool {
    match file_type {
        FileType::Heif => matches!(brand, b"heic" | b"heix" | b"mif1" | b"msf1"),
        FileType::Avif => matches!(brand, b"avif" | b"avis"),
        FileType::Mp4 => matches!(
            brand,
            b"isom" | b"iso2" | b"mp41" | b"mp42" | b"avc1" | b"M4V "
        ),
        FileType::Mov => brand == b"qt  ",
        FileType::ThreeGp => matches!(brand, b"3gp4" | b"3gp5" | b"3gp6"),
        _ => false,
    }
}

fn doc_type_bytes(file_type: FileType) -> &'static [u8] {
    if file_type == FileType::Mkv {
        b"matroska"
    } else {
        b"webm"
    }
}

fn vint(bytes: &[u8], id: bool) -> Result<Option<(u64, usize)>, ()> {
    let Some(&first) = bytes.first() else {
        return Ok(None);
    };
    let width = first.leading_zeros() as usize + 1;
    if width > if id { 4 } else { 8 } {
        return Err(());
    }
    if bytes.len() < width {
        return Ok(None);
    }
    let mut value = u64::from(if id {
        first
    } else {
        first & (0x7f >> (width - 1))
    });
    for &byte in &bytes[1..width] {
        value = (value << 8) | u64::from(byte);
    }
    if !id && value == (1u64 << (7 * width)) - 1 {
        return Err(());
    }
    Ok(Some((value, width)))
}

fn element_header(bytes: &[u8]) -> Result<Option<(u64, u64)>, ()> {
    let Some((id, width)) = vint(bytes, true)? else {
        return Ok(None);
    };
    Ok(vint(&bytes[width..], false)?.map(|(size, _)| (id, size)))
}
