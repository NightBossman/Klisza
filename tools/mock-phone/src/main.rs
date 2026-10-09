use mock_phone::{
    app::{self, Outcome},
    cli::{self, Command},
};
use std::process::ExitCode;

fn main() -> ExitCode {
    let options = match cli::parse(std::env::args().skip(1).collect()) {
        Ok(options) => options,
        Err(error) => {
            eprintln!("{error}\n{}", cli::HELP);
            return ExitCode::from(2);
        }
    };
    if options.command == Command::Help {
        println!("{}", cli::HELP);
        return ExitCode::SUCCESS;
    }
    match app::execute(options) {
        Ok(Outcome::Json(value)) => {
            println!("{value}");
            ExitCode::SUCCESS
        }
        Ok(Outcome::Interrupted) => {
            eprintln!("Upload intentionally interrupted; use send --resume.");
            ExitCode::from(3)
        }
        Err(error) => {
            eprintln!("{error}");
            ExitCode::FAILURE
        }
    }
}
