use repo_guard::{forbidden_path, inspect, needs_content};
use std::{
    collections::BTreeMap,
    env, fs,
    path::Path,
    process::{Command, ExitCode},
};

fn git(root: &Path, args: &[&str]) -> Result<Vec<u8>, String> {
    let output = Command::new("git")
        .current_dir(root)
        .args(args)
        .output()
        .map_err(|_| "cannot start Git".to_owned())?;
    if !output.status.success() {
        return Err(format!(
            "Git {} failed; check repository and index",
            args[0]
        ));
    }
    Ok(output.stdout)
}

fn utf8(bytes: &[u8]) -> Result<&str, String> {
    std::str::from_utf8(bytes)
        .map_err(|_| "expected UTF-8 repository paths and source files".to_owned())
}

fn run(staged: bool) -> Result<bool, String> {
    let cwd = env::current_dir().map_err(|_| "cannot read current directory")?;
    let root_bytes = git(&cwd, &["rev-parse", "--show-toplevel"])?;
    let root = Path::new(utf8(&root_bytes)?.trim_end_matches(['\r', '\n']));
    let index = git(root, &["ls-files", "--stage", "-z"])?;
    let mut files = BTreeMap::new();
    for record in index.split(|b| *b == 0).filter(|record| !record.is_empty()) {
        let (metadata, path) = utf8(record)?
            .split_once('\t')
            .ok_or("invalid Git index record")?;
        let fields: Vec<_> = metadata.split_whitespace().collect();
        if fields.len() != 3 || fields[2] != "0" {
            return Err("resolve index conflicts before scanning".into());
        }
        files.insert(
            path.to_owned(),
            (fields[0].to_owned(), fields[1].to_owned()),
        );
    }
    if !staged {
        let untracked = git(root, &["ls-files", "--others", "--exclude-standard", "-z"])?;
        for path in untracked.split(|b| *b == 0).filter(|path| !path.is_empty()) {
            files
                .entry(utf8(path)?.to_owned())
                .or_insert_with(|| ("100644".into(), String::new()));
        }
    }
    let mut violations = 0;
    for (path, (mode, object)) in files {
        if forbidden_path(&path) {
            eprintln!("{path:?}: forbidden secret or local configuration filename");
            violations += 1;
            continue;
        }
        if mode == "120000" || mode == "160000" {
            eprintln!("{path:?}: symlinks and submodules cannot be audited");
            violations += 1;
            continue;
        }
        if !needs_content(&path) {
            continue;
        }
        let bytes = if staged {
            git(root, &["cat-file", "blob", &object])?
        } else {
            let full_path = root.join(&path);
            let metadata = match fs::symlink_metadata(&full_path) {
                Ok(metadata) => metadata,
                Err(error) if error.kind() == std::io::ErrorKind::NotFound => continue,
                Err(_) => return Err(format!("cannot inspect {path:?}")),
            };
            if !metadata.is_file() || metadata.file_type().is_symlink() {
                return Err(format!("expected a regular source file: {path:?}"));
            }
            fs::read(full_path).map_err(|_| format!("cannot read {path:?}"))?
        };
        for violation in inspect(&path, utf8(&bytes)?) {
            eprintln!("{path:?}:{}: {}", violation.line, violation.message);
            violations += 1;
        }
    }
    if violations == 0 {
        println!("repo-guard: no violations");
    } else {
        eprintln!("repo-guard: {violations} violation(s)");
    }
    Ok(violations == 0)
}

fn main() -> ExitCode {
    let args: Vec<_> = env::args().skip(1).collect();
    let staged = match args.as_slice() {
        [] => false,
        [argument] if argument == "--staged" => true,
        [argument] if argument == "--help" => {
            println!(
                "Usage: repo-guard [--staged]\nDefault: tracked and non-ignored untracked files.\n--staged: exact Git index contents, for pre-commit hooks."
            );
            return ExitCode::SUCCESS;
        }
        _ => {
            eprintln!("Usage: repo-guard [--staged]");
            return ExitCode::from(2);
        }
    };
    match run(staged) {
        Ok(true) => ExitCode::SUCCESS,
        Ok(false) => ExitCode::from(1),
        Err(error) => {
            eprintln!("repo-guard: {error}");
            ExitCode::from(2)
        }
    }
}
