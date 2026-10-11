#![cfg(windows)]
use std::process::Command;

#[test]
fn version_outputs_both_versions_without_starting_receiver() {
    let output = Command::new(env!("CARGO_BIN_EXE_ciemnia"))
        .arg("--version")
        .output()
        .unwrap();
    assert!(output.status.success());
    assert!(output.stderr.is_empty());
    assert_eq!(
        String::from_utf8(output.stdout).unwrap(),
        format!(
            "Ciemnia {}\nProtokół {}\n",
            env!("CARGO_PKG_VERSION"),
            ciemnia_core::protocol::PROTOCOL_VERSION
        )
    );
}
