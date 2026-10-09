#[cfg(windows)]
fn main() {
    let version = env!("CARGO_PKG_VERSION");
    let numeric_version = format!("{},0", version.replace('.', ","));
    let macros = [
        format!("APP_VERSION={numeric_version}"),
        format!("APP_VERSION_STRING=\"{version}\""),
    ];
    println!("cargo:rerun-if-changed=resources/ciemnia.ico");
    println!("cargo:rerun-if-changed=resources/ciemnia.rc");
    println!("cargo:rerun-if-changed=resources/ciemnia.manifest");
    embed_resource::compile("resources/ciemnia.rc", macros)
        .manifest_required()
        .expect("Windows resources must be embedded in Ciemnia");
}

#[cfg(not(windows))]
fn main() {}
