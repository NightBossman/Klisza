use crate::protocol::ErrorCode;
use unicode_normalization::UnicodeNormalization;

pub(super) fn clean_leaf(name: &str) -> String {
    name.rsplit(['/', '\\']).next().unwrap_or_default().nfc()
        .filter(|c| !matches!(*c, '\u{0}'..='\u{1f}' | '\u{200e}' | '\u{200f}' | '\u{202a}'..='\u{202e}' | '\u{2066}'..='\u{2069}'))
        .map(|c| if "<>:\"/\\|?*".contains(c) { '_' } else { c })
        .collect::<String>().trim_end_matches(['.', ' ']).to_owned()
}

fn reserved(stem: &str) -> bool {
    let name = stem
        .split('.')
        .next()
        .unwrap_or_default()
        .trim_end_matches(' ')
        .to_ascii_uppercase();
    matches!(name.as_str(), "CON" | "PRN" | "AUX" | "NUL")
        || (name.len() == 4
            && (name.starts_with("COM") || name.starts_with("LPT"))
            && matches!(name.as_bytes()[3], b'1'..=b'9'))
}

fn safe_stem(stem: &str, budget: usize) -> String {
    let stem = stem.trim_end_matches(['.', ' ']);
    let mut adjusted = stem.to_owned();
    if reserved(stem) {
        adjusted.insert(stem.find('.').unwrap_or(stem.len()), '_');
    }
    let mut remaining = budget;
    let mut result: String = adjusted
        .chars()
        .take_while(|c| {
            if c.len_utf16() > remaining {
                return false;
            }
            remaining -= c.len_utf16();
            true
        })
        .collect();
    result = result.trim_end_matches(['.', ' ']).to_owned();
    if result.is_empty() {
        result = "plik".chars().take(budget).collect();
    }
    if reserved(&result) {
        if result.encode_utf16().count() == budget {
            result.pop();
        }
        result.insert(result.find('.').unwrap_or(result.len()), '_');
    }
    result
}

pub fn sanitize_file_name(name: &str) -> Result<String, ErrorCode> {
    let leaf = clean_leaf(name);
    let (stem, extension) = leaf
        .rsplit_once('.')
        .map_or((leaf.as_str(), String::new()), |(stem, extension)| {
            (stem, format!(".{extension}"))
        });
    let budget = 200usize
        .checked_sub(extension.encode_utf16().count())
        .filter(|n| *n >= 4)
        .ok_or(ErrorCode::F3)?;
    Ok(format!("{}{extension}", safe_stem(stem, budget)))
}

pub fn sanitize_album_name(name: &str) -> String {
    safe_stem(&clean_leaf(name), 100)
}
