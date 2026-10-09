use mock_phone::cli::{self, Command};
use std::process::ExitCode;

fn main() -> ExitCode {
    match cli::parse(std::env::args().skip(1).collect()) {
        Ok(options) if options.command == Command::Help => {
            println!("{}", cli::HELP);
            ExitCode::SUCCESS
        }
        Ok(_) => {
            eprintln!("Command execution is not available yet.");
            ExitCode::FAILURE
        }
        Err(error) => {
            eprintln!("{error}\n{}", cli::HELP);
            ExitCode::from(2)
        }
    }
}
