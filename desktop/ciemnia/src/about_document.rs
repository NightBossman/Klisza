use std::fmt::Write;

#[derive(Debug)]
pub(crate) struct Link {
    pub start: i32,
    pub end: i32,
    pub url: String,
}

#[derive(Default)]
pub(crate) struct Document {
    pub rtf: String,
    pub text: String,
    pub links: Vec<Link>,
    position: i32,
}

impl Document {
    pub fn from_markdown(markdown: &str, dark: bool) -> Self {
        let mut document = Self::default();
        let (text, link) = if dark {
            ("235;235;235", "135;190;255")
        } else {
            ("32;32;32", "0;91;164")
        };
        document.rtf = format!(
            "{{\\rtf1\\ansi\\deff0\\uc1{{\\fonttbl{{\\f0 Segoe UI;}}{{\\f1 Consolas;}}}}{{\\colortbl;{};{};}}",
            color(text),
            color(link)
        );
        let mut paragraph = String::new();
        let mut columns = Vec::new();
        for line in markdown.lines().map(str::trim) {
            if line.is_empty() {
                document.flush_paragraph(&mut paragraph);
            } else if let Some(heading) = line.strip_prefix('#') {
                document.flush_paragraph(&mut paragraph);
                let level = line.bytes().take_while(|byte| *byte == b'#').count();
                document.paragraph(
                    heading.trim_start_matches('#').trim(),
                    if level == 1 { 34 } else { 28 },
                    true,
                );
            } else if line.starts_with('|') && line.ends_with('|') {
                document.flush_paragraph(&mut paragraph);
                let cells: Vec<_> = line.trim_matches('|').split('|').map(str::trim).collect();
                if cells
                    .iter()
                    .all(|cell| cell.bytes().all(|byte| matches!(byte, b'-' | b':' | b' ')))
                {
                    continue;
                }
                if cells.first() == Some(&"Składnik") {
                    columns = cells.iter().map(|cell| cell.to_string()).collect();
                } else if cells.len() == 3 {
                    document.paragraph(cells[0], 22, true);
                    let version = columns.get(1).map(String::as_str).unwrap_or("");
                    document.paragraph(&format!("{version}: {}", cells[1]), 22, false);
                    document.paragraph(cells[2], 22, false);
                } else {
                    document.paragraph(&cells.join(" · "), 22, false);
                }
            } else {
                if !paragraph.is_empty() {
                    paragraph.push(' ');
                }
                paragraph.push_str(line);
            }
        }
        document.flush_paragraph(&mut paragraph);
        document.rtf.push('}');
        document
    }

    fn flush_paragraph(&mut self, paragraph: &mut String) {
        if !paragraph.is_empty() {
            self.paragraph(paragraph, 22, false);
            paragraph.clear();
        }
    }

    fn paragraph(&mut self, text: &str, size: u32, bold: bool) {
        let before = if size > 22 { 240 } else { 0 };
        write!(
            self.rtf,
            "\\pard\\f0\\cf1\\fs{size}\\sb{before}\\sa120\\sl276\\slmult1\\b{} ",
            u8::from(bold)
        )
        .unwrap();
        self.inline(text);
        self.rtf.push_str("\\b0\\par\n");
        self.text.push('\r');
        self.position += 1;
    }

    fn inline(&mut self, mut text: &str) {
        while !text.is_empty() {
            if let Some(rest) = text.strip_prefix('`')
                && let Some(end) = rest.find('`')
            {
                self.rtf.push_str("{\\f1 ");
                self.literal(&rest[..end]);
                self.rtf.push('}');
                text = &rest[end + 1..];
                continue;
            }
            if let Some(rest) = text.strip_prefix("**")
                && let Some(end) = rest.find("**")
            {
                self.rtf.push_str("{\\b ");
                self.inline(&rest[..end]);
                self.rtf.push('}');
                text = &rest[end + 2..];
                continue;
            }
            if let Some(rest) = text.strip_prefix('[')
                && let Some(end) = rest.find("](")
            {
                let destination = &rest[end + 2..];
                let mut depth = 1;
                let close = destination.char_indices().find_map(|(index, character)| {
                    match character {
                        '(' => depth += 1,
                        ')' => depth -= 1,
                        _ => {}
                    }
                    (depth == 0).then_some(index)
                });
                if let Some(close) = close {
                    let url = &destination[..close];
                    let start = self.position;
                    self.rtf.push_str("{\\ul\\cf2 ");
                    self.literal(&rest[..end]);
                    self.rtf.push('}');
                    if url.starts_with("https://") || url.starts_with("http://") {
                        self.links.push(Link {
                            start,
                            end: self.position,
                            url: url.into(),
                        });
                    }
                    text = &destination[close + 1..];
                    continue;
                }
            }
            let character = text.chars().next().unwrap();
            self.literal(&text[..character.len_utf8()]);
            text = &text[character.len_utf8()..];
        }
    }

    fn literal(&mut self, text: &str) {
        self.text.push_str(text);
        for unit in text.encode_utf16() {
            match unit {
                92 | 123 | 125 => {
                    self.rtf.push('\\');
                    self.rtf.push(char::from_u32(u32::from(unit)).unwrap());
                }
                32..=126 => self.rtf.push(char::from_u32(u32::from(unit)).unwrap()),
                _ => {
                    write!(self.rtf, "\\u{}?", unit as i16).unwrap();
                }
            }
            self.position += 1;
        }
    }
}

fn color(rgb: &str) -> String {
    let parts: Vec<_> = rgb.split(';').collect();
    format!("\\red{}\\green{}\\blue{}", parts[0], parts[1], parts[2])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn notices_keep_every_dependency_and_link_without_markdown_tables() {
        let source = include_str!("../../../THIRD_PARTY_NOTICES.md");
        let document = Document::from_markdown(source, false);
        assert!(!document.text.contains("|---"));
        assert!(!document.text.contains("]("));
        assert!(!document.text.contains('`'));
        for line in source
            .lines()
            .filter(|line| line.starts_with("| ") && !line.starts_with("| Składnik"))
        {
            let cells: Vec<_> = line.trim_matches('|').split('|').map(str::trim).collect();
            for cell in cells.iter().take(2) {
                assert!(document.text.contains(cell), "Missing {cell}");
            }
        }
        assert!(document.links.len() > 50);
        for link in &document.links {
            assert!(source.contains(&link.url));
            assert!(link.end > link.start);
        }
    }

    #[test]
    fn unicode_links_bold_and_rtf_metacharacters_are_preserved() {
        let document = Document::from_markdown(
            "# Licencje\n\nŻółć 🖼 **ważne** `a{b}\\c` [źródło](https://example.test/a_(b))",
            true,
        );
        assert_eq!(document.text, "Licencje\rŻółć 🖼 ważne a{b}\\c źródło\r");
        let link = &document.links[0];
        let units: Vec<_> = document.text.encode_utf16().collect();
        assert_eq!(
            String::from_utf16(&units[link.start as usize..link.end as usize]).unwrap(),
            "źródło"
        );
        assert_eq!(link.url, "https://example.test/a_(b)");
        assert!(document.rtf.contains("{\\b wa"));
        assert!(document.rtf.contains("a\\{b\\}\\\\c"));
        assert!(document.rtf.is_ascii());
    }
}
