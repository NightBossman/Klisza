use crate::protocol::ErrorCode;
use unicode_normalization::UnicodeNormalization;

pub(crate) fn fold_char(character: char) -> char {
    let mut upper = character.to_uppercase();
    match (upper.next(), upper.next()) {
        (Some(single), None) => single,
        _ => character,
    }
}

pub(crate) fn same_windows_name(left: &str, right: &str) -> bool {
    left.chars().map(fold_char).eq(right.chars().map(fold_char))
}

pub(crate) fn is_internal_album_name(name: &str) -> bool {
    same_windows_name(&clean_leaf(name), ".ciemnia")
}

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
        || matches!(
            name.strip_prefix("COM")
                .or_else(|| name.strip_prefix("LPT")),
            Some("1" | "2" | "3" | "4" | "5" | "6" | "7" | "8" | "9" | "¹" | "²" | "³")
        )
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
    let mut result = safe_stem(&clean_leaf(name), 100);
    if same_windows_name(&result, ".ciemnia") {
        result.push('_');
    }
    result
}
