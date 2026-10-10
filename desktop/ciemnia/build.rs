#[cfg(windows)]
fn main() {
    compile_strings();
    let version = env!("CARGO_PKG_VERSION");
    let numeric_version = format!("{},0", version.replace('.', ","));
    let macros = [
        format!("APP_VERSION={numeric_version}"),
        format!("APP_VERSION_STRING=\"{version}\""),
    ];
    println!("cargo:rerun-if-changed=resources/ciemnia.ico");
    println!("cargo:rerun-if-changed=resources/ciemnia.rc");
    println!("cargo:rerun-if-changed=resources/ciemnia.manifest");
    for state in ["idle", "receiving", "paused", "unpaired", "error"] {
        for theme in ["light", "dark"] {
            println!("cargo:rerun-if-changed=resources/tray-{state}-{theme}.ico");
        }
    }
    embed_resource::compile_for_everything("resources/ciemnia.rc", macros)
        .manifest_required()
        .expect("Windows resources must be embedded in Ciemnia");
}

#[cfg(not(windows))]
fn main() {
    compile_strings();
}

fn compile_strings() {
    use std::{collections::HashSet, fs, path::PathBuf};
    println!("cargo:rerun-if-changed=resources/strings.xml");
    let source = fs::read_to_string("resources/strings.xml").expect("Ciemnia strings must exist");
    let mut names = HashSet::new();
    let mut output = String::new();
    for line in source.lines().map(str::trim) {
        if line.is_empty()
            || line.starts_with("<?xml ")
            || matches!(line, "<resources>" | "</resources>")
        {
            continue;
        }
        let (name, value) = line
            .strip_prefix("<string name=\"")
            .and_then(|line| line.strip_suffix("</string>"))
            .and_then(|line| line.split_once("\">"))
            .expect("Strings must use one string element per line");
        assert!(
            name.starts_with(|c: char| c.is_ascii_lowercase())
                && name.chars().all(|c| c.is_ascii_lowercase() || c == '_')
                && names.insert(name),
            "String names must be unique Rust identifiers"
        );
        assert!(
            !value.contains(['<', '>', '&']),
            "Escape syntax is not supported in these strings"
        );
        output.push_str(&format!(
            "pub const {}: &str = {value:?};\n",
            name.to_ascii_uppercase()
        ));
    }
    assert!(!names.is_empty(), "Ciemnia strings must not be empty");
    let target = PathBuf::from(std::env::var_os("OUT_DIR").expect("Cargo output directory"));
    fs::write(target.join("strings.rs"), output).expect("Ciemnia strings must compile");
}
