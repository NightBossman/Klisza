use std::{
    fs,
    path::PathBuf,
    process::{Command, Output},
    sync::atomic::{AtomicU64, Ordering},
};

static NEXT_ID: AtomicU64 = AtomicU64::new(0);

struct Repository(PathBuf);

impl Repository {
    fn new() -> Self {
        let path = std::env::temp_dir().join(format!(
            "klisza-guard-{}-{}",
            std::process::id(),
            NEXT_ID.fetch_add(1, Ordering::Relaxed)
        ));
        fs::create_dir(&path).unwrap();
        let repo = Self(path);
        repo.git(&["init", "-q"]);
        repo.git(&["config", "core.autocrlf", "false"]);
        repo.write("STATUS.md", "Ready\n");
        repo
    }

    fn write(&self, name: &str, text: &str) {
        let path = self.0.join(name);
        fs::create_dir_all(path.parent().unwrap()).unwrap();
        fs::write(path, text).unwrap();
    }

    fn git(&self, args: &[&str]) {
        let output = Command::new("git")
            .current_dir(&self.0)
            .args(args)
            .output()
            .unwrap();
        assert!(output.status.success(), "Git operation failed: {:?}", args);
    }

    fn scan(&self, staged: bool) -> Output {
        let mut command = Command::new(env!("CARGO_BIN_EXE_repo-guard"));
        command.current_dir(&self.0);
        if staged {
            command.arg("--staged");
        }
        command.output().unwrap()
    }
}

impl Drop for Repository {
    fn drop(&mut self) {
        let _ = fs::remove_dir_all(&self.0);
    }
}

fn assert_code(output: Output, expected: i32) {
    assert_eq!(
        output.status.code(),
        Some(expected),
        "{}",
        String::from_utf8_lossy(&output.stderr)
    );
}

#[test]
fn cli_rejects_required_violations_and_accepts_repairs() {
    for (name, bad, good) in [
        (
            "sample.kt",
            "// a\n// b\n// c\n// d".to_owned(),
            "// a\n// b\n// c",
        ),
        ("sample.rs", "/* a\nb\nc\nd */".to_owned(), "/* a\nb\nc */"),
        ("sample.kts", "// a\n// b\n// c\n// d".to_owned(), "// a"),
        ("STATUS.md", "line\n".repeat(61), "Ready\n"),
    ] {
        let repo = Repository::new();
        repo.write(name, &bad);
        assert_code(repo.scan(false), 1);
        repo.git(&["add", "."]);
        assert_code(repo.scan(true), 1);
        repo.write(name, good);
        assert_code(repo.scan(false), 0);
        assert_code(repo.scan(true), 1);
        repo.git(&["add", "."]);
        assert_code(repo.scan(true), 0);
    }
}

#[test]
fn staged_scan_does_not_read_unstaged_changes() {
    let repo = Repository::new();
    repo.write("sample.rs", "fn main() {}\n");
    repo.git(&["add", "."]);
    repo.write("sample.rs", "// a\n// b\n// c\n// d");
    assert_code(repo.scan(true), 0);
    assert_code(repo.scan(false), 1);
}

#[test]
fn ignored_secrets_are_excluded_unless_forced_into_index() {
    let repo = Repository::new();
    repo.write(".gitignore", "*.jks\n");
    repo.write("test.jks", "synthetic fixture, not a key");
    assert_code(repo.scan(false), 0);
    repo.git(&["add", "-f", "test.jks"]);
    assert_code(repo.scan(true), 1);
    assert_code(repo.scan(false), 1);
    repo.git(&["rm", "--cached", "-f", "test.jks"]);
    assert_code(repo.scan(true), 0);
}

#[test]
fn new_secret_and_paths_with_spaces_and_unicode_are_checked() {
    let repo = Repository::new();
    repo.write("folder with space/zażółć.kt", "// a\n// b\n// c\n// d");
    assert_code(repo.scan(false), 1);
    repo.git(&["add", "."]);
    assert_code(repo.scan(true), 1);
    repo.write("folder with space/zażółć.kt", "");
    repo.write("test.jks", "synthetic fixture");
    assert_code(repo.scan(false), 1);
}

#[test]
fn staged_deletion_removes_violation() {
    let repo = Repository::new();
    repo.write("sample.rs", "// a\n// b\n// c\n// d");
    repo.git(&["add", "."]);
    repo.git(&["rm", "-f", "sample.rs"]);
    assert_code(repo.scan(true), 0);
    assert_code(repo.scan(false), 0);
}

#[test]
fn invalid_utf8_fails_instead_of_skipping_a_source_file() {
    let repo = Repository::new();
    fs::write(repo.0.join("sample.kt"), [0xff, 0xfe]).unwrap();
    assert_code(repo.scan(false), 2);
    repo.git(&["add", "."]);
    assert_code(repo.scan(true), 2);
}

#[test]
fn usage_and_non_repository_errors_are_distinct_from_violations() {
    let repo = Repository::new();
    let binary = env!("CARGO_BIN_EXE_repo-guard");
    assert_code(
        Command::new(binary)
            .current_dir(&repo.0)
            .arg("--help")
            .output()
            .unwrap(),
        0,
    );
    assert_code(
        Command::new(binary)
            .current_dir(&repo.0)
            .arg("--unknown")
            .output()
            .unwrap(),
        2,
    );
    assert_code(
        Command::new(binary)
            .current_dir(std::env::temp_dir())
            .output()
            .unwrap(),
        2,
    );
}
