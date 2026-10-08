use std::path::Path;

#[derive(Debug, PartialEq, Eq)]
pub struct Violation {
    pub line: usize,
    pub message: String,
}

pub fn forbidden_path(path: &str) -> bool {
    let name = path.rsplit('/').next().unwrap_or(path).to_ascii_lowercase();
    matches!(
        name.as_str(),
        "keystore.properties" | "local.properties" | ".env"
    ) || name.starts_with(".env.")
        || [".jks", ".keystore", ".p12", ".pfx", ".pem", ".key"]
            .iter()
            .any(|suffix| name.ends_with(suffix))
}

pub fn needs_content(path: &str) -> bool {
    path == "STATUS.md" || matches!(extension(path), Some("kt" | "kts" | "rs"))
}

fn extension(path: &str) -> Option<&str> {
    Path::new(path).extension().and_then(|value| value.to_str())
}

pub fn inspect(path: &str, text: &str) -> Vec<Violation> {
    if path == "STATUS.md" {
        let count = text.lines().count();
        return if count > 60 {
            vec![Violation {
                line: 61,
                message: format!("STATUS.md has {count} lines; maximum is 60"),
            }]
        } else {
            Vec::new()
        };
    }
    if !matches!(extension(path), Some("kt" | "kts" | "rs")) {
        return Vec::new();
    }
    let mut scanner = Scanner {
        text,
        position: 0,
        kotlin: extension(path) != Some("rs"),
        comments: Vec::new(),
    };
    scanner.code(false);
    let mut groups: Vec<Comment> = Vec::new();
    for comment in scanner.comments {
        if let Some(previous) = groups.last_mut()
            && previous.line_style
            && comment.line_style
            && text[previous.end..comment.start].trim().is_empty()
            && text[previous.end..comment.start]
                .bytes()
                .filter(|b| *b == b'\n')
                .count()
                == 1
        {
            previous.end = comment.end;
            continue;
        }
        groups.push(comment);
    }
    groups
        .into_iter()
        .filter_map(|comment| {
            let count = text[comment.start..comment.end]
                .bytes()
                .filter(|b| *b == b'\n')
                .count()
                + 1;
            (count > 3).then(|| Violation {
                line: text[..comment.start]
                    .bytes()
                    .filter(|b| *b == b'\n')
                    .count()
                    + 1,
                message: format!("comment has {count} lines; maximum is 3"),
            })
        })
        .collect()
}

struct Comment {
    start: usize,
    end: usize,
    line_style: bool,
}

struct Scanner<'a> {
    text: &'a str,
    position: usize,
    kotlin: bool,
    comments: Vec<Comment>,
}

impl Scanner<'_> {
    fn starts(&self, value: &str) -> bool {
        self.text[self.position..].starts_with(value)
    }

    fn advance(&mut self) {
        self.position += self.text[self.position..]
            .chars()
            .next()
            .unwrap()
            .len_utf8();
    }

    fn code(&mut self, interpolation: bool) {
        let mut braces = 0;
        while self.position < self.text.len() {
            if self.starts("//") || self.starts("/*") {
                self.comment();
            } else if !self.kotlin && self.raw_string() {
                continue;
            } else if self.starts("\"") {
                self.string();
            } else if self.starts("'") && self.character() {
                continue;
            } else if interpolation && self.starts("}") && braces == 0 {
                self.position += 1;
                return;
            } else {
                if self.starts("{") {
                    braces += 1;
                }
                if self.starts("}") {
                    braces -= 1;
                }
                self.advance();
            }
        }
    }

    fn comment(&mut self) {
        let start = self.position;
        let line_style = self.starts("//");
        self.position += 2;
        if line_style {
            while self.position < self.text.len() && !self.starts("\n") && !self.starts("\r") {
                self.advance();
            }
        } else {
            let mut depth = 1;
            while self.position < self.text.len() {
                if self.starts("/*") {
                    depth += 1;
                    self.position += 2;
                } else if self.starts("*/") {
                    depth -= 1;
                    self.position += 2;
                    if depth == 0 {
                        break;
                    }
                } else {
                    self.advance();
                }
            }
        }
        self.comments.push(Comment {
            start,
            end: self.position,
            line_style,
        });
    }

    fn string(&mut self) {
        let triple = self.kotlin && self.starts("\"\"\"");
        let delimiter = if triple { "\"\"\"" } else { "\"" };
        self.position += delimiter.len();
        while self.position < self.text.len() {
            if self.starts(delimiter) {
                self.position += delimiter.len();
                return;
            }
            if self.kotlin && self.starts("${") {
                self.position += 2;
                self.code(true);
            } else if !triple && self.starts("\\") {
                self.position += 1;
                if self.position < self.text.len() {
                    self.advance();
                }
            } else {
                self.advance();
            }
        }
    }

    fn raw_string(&mut self) -> bool {
        let rest = &self.text[self.position..];
        let prefix = if rest.starts_with("br") || rest.starts_with("cr") {
            2
        } else if rest.starts_with('r') {
            1
        } else {
            return false;
        };
        let hashes = rest[prefix..].bytes().take_while(|b| *b == b'#').count();
        if rest.as_bytes().get(prefix + hashes) != Some(&b'"') {
            return false;
        }
        self.position += prefix + hashes + 1;
        let delimiter = format!("\"{}", "#".repeat(hashes));
        self.position = self.text[self.position..]
            .find(&delimiter)
            .map_or(self.text.len(), |end| self.position + end + delimiter.len());
        true
    }

    fn character(&mut self) -> bool {
        let start = self.position;
        self.position += 1;
        if self.position == self.text.len() {
            self.position = start;
            return false;
        }
        if self.starts("\\") {
            self.position += 1;
            if self.starts("u{") {
                if let Some(end) = self.text[self.position..].find('}') {
                    self.position += end + 1;
                }
            } else if self.starts("u") && self.kotlin {
                self.position = (self.position + 5).min(self.text.len());
            } else if self.starts("x") {
                self.position = (self.position + 3).min(self.text.len());
            } else if self.position < self.text.len() {
                self.advance();
            }
        } else {
            self.advance();
        }
        if self.text.is_char_boundary(self.position) && self.starts("'") {
            self.position += 1;
            true
        } else {
            self.position = start;
            false
        }
    }
}
