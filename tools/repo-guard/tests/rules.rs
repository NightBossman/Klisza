use repo_guard::{forbidden_path, inspect};

#[test]
fn rejects_four_line_comments_in_all_source_types() {
    for path in ["Sample.kt", "build.gradle.kts", "sample.rs"] {
        for text in [
            "// a\n// b\n// c\n// d",
            "/* a\nb\nc\nd */",
            "/**\n * a\n * b\n */",
            "/// a\n/// b\n/// c\n/// d",
            "//! a\n//! b\n//! c\n//! d",
        ] {
            let errors = inspect(path, text);
            assert_eq!(errors.len(), 1, "{path}: {text:?}");
            assert_eq!(errors[0].line, 1);
        }
    }
}

#[test]
fn accepts_three_lines_and_separate_blocks() {
    for text in [
        "// a\n// b\n// c",
        "/* a\nb\nc */",
        "// a\n// b\n\n// c\n// d",
        "// a\n// b\nfn f() {}\n// c\n// d",
        "/* a */ /* b */ /* c */ /* d */",
    ] {
        assert!(inspect("sample.rs", text).is_empty(), "{text:?}");
    }
}

#[test]
fn supports_crlf_indentation_and_inline_comments() {
    let errors = inspect(
        "sample.kt",
        "val x = 1 // a\r\n  // b\r\n\t// c\r\n// d\r\n",
    );
    assert_eq!(errors.len(), 1);
    assert_eq!(errors[0].line, 1);
}

#[test]
fn nested_comments_count_the_entire_outer_block() {
    for path in ["sample.kt", "sample.rs"] {
        let errors = inspect(path, "\n/* outer\n/* inner */\nstill outer\n*/");
        assert_eq!(errors.len(), 1);
        assert_eq!(errors[0].line, 2);
    }
}

#[test]
fn ignores_comment_markers_in_regular_strings() {
    let text =
        "let s = \"escaped \\\" /* a\nb\nc\nd */\";\nlet url = \"https://example.invalid/\";";
    assert!(inspect("sample.rs", text).is_empty());
    assert!(inspect("sample.kt", text).is_empty());
}

#[test]
fn ignores_rust_raw_byte_and_c_strings() {
    for prefix in ["r", "br", "cr"] {
        for hashes in ["", "#", "####"] {
            let text = format!("let s = {prefix}{hashes}\"/* a\nb\nc\nd */\"{hashes};");
            assert!(inspect("sample.rs", &text).is_empty());
        }
    }
    let text = "let s = r##\" quote \"# /* a\nb\nc\nd */\"##;";
    assert!(inspect("sample.rs", text).is_empty());
}

#[test]
fn ignores_kotlin_raw_strings_but_checks_interpolated_code() {
    assert!(inspect("sample.kt", "val s = \"\"\"/* a\nb\nc\nd */\"\"\"").is_empty());
    for quote in ["\"", "\"\"\""] {
        let text = format!("val s = {quote}${{ run {{ /* a\nb\nc\nd */ 1 }} }}{quote}");
        assert_eq!(inspect("sample.kts", &text).len(), 1);
    }
    let nested = "val s = \"${run { val inner = \"${ /* a\nb\nc\nd */ 1 }\"; inner }}\"";
    assert_eq!(inspect("sample.kt", nested).len(), 1);
}

#[test]
fn escaped_dollar_does_not_start_interpolation() {
    let text = "val s = \"\\${ /* a\nb\nc\nd */ }\"";
    assert!(inspect("sample.kt", text).is_empty());
}

#[test]
fn characters_and_rust_lifetimes_do_not_hide_comments() {
    for prefix in [
        "let c = '/';",
        "let c = '\\'';",
        "let c = '\\u{1f600}';",
        "let c = 'ż';",
        "fn f<'a>(s: &'a str) {}",
        "'label: loop {}",
        "let c = b'\\x2f';",
    ] {
        let text = format!("{prefix}\n// a\n// b\n// c\n// d");
        assert_eq!(inspect("sample.rs", &text).len(), 1, "{prefix}");
    }
    assert!(inspect("sample.rs", "'").is_empty());
    assert!(inspect("sample.kt", "'\\użżżż'").is_empty());
}

#[test]
fn reports_all_violations_with_source_lines() {
    let errors = inspect("sample.rs", "// a\n// b\n// c\n// d\n\n/* a\nb\nc\nd */");
    assert_eq!(
        errors.iter().map(|error| error.line).collect::<Vec<_>>(),
        [1, 6]
    );
}

#[test]
fn status_limit_handles_final_newline_and_crlf() {
    for newline in ["\n", "\r\n"] {
        for final_newline in [false, true] {
            for count in [0, 1, 60, 61] {
                let mut text = vec!["line"; count].join(newline);
                if final_newline && count != 0 {
                    text.push_str(newline);
                }
                assert_eq!(inspect("STATUS.md", &text).len(), usize::from(count > 60));
            }
        }
    }
}

#[test]
fn recognizes_secret_and_local_configuration_names_case_insensitively() {
    for name in [
        "release.jks",
        "RELEASE.JKS",
        "release.keystore",
        "keystore.properties",
        "local.properties",
        ".env",
        ".env.local",
        "cert.p12",
        "cert.pfx",
        "cert.pem",
        "private.key",
    ] {
        assert!(forbidden_path(name), "{name}");
        assert!(forbidden_path(&format!("nested/{name}")), "{name}");
    }
    for name in [
        "Cargo.lock",
        "sample.kt",
        "keystore.properties.md",
        "jks",
        "env.example",
        "key.rs",
    ] {
        assert!(!forbidden_path(name), "{name}");
    }
}

#[test]
fn ignores_documentation_and_non_source_files() {
    for path in ["README.md", "docs/STATUS.md", "file.txt"] {
        assert!(inspect(path, &"// line\n".repeat(61)).is_empty());
    }
}
