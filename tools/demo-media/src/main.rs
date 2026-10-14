use std::{path::PathBuf, process::ExitCode};

fn main() -> ExitCode {
    let args = std::env::args().skip(1).collect::<Vec<_>>();
    if args == ["--help"] {
        println!("Usage: demo-media [--output DIRECTORY]\nThe output directory must not exist.");
        return ExitCode::SUCCESS;
    }
    let output = match args.as_slice() {
        [] => PathBuf::from("local/demo-media"),
        [option, path] if option == "--output" => PathBuf::from(path),
        _ => {
            eprintln!("Usage: demo-media [--output DIRECTORY]");
            return ExitCode::from(2);
        }
    };
    match demo_media::generate(&output) {
        Ok(manifest) => {
            println!("Generated {} synthetic media files.", manifest.items.len());
            ExitCode::SUCCESS
        }
        Err(error) => {
            eprintln!("demo-media: {error}");
            ExitCode::FAILURE
        }
    }
}
