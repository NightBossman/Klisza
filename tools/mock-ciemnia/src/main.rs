use mock_ciemnia::{MockServer, cli};
use std::{
    io::{self, BufRead, Write},
    process::ExitCode,
};

fn output(value: serde_json::Value) -> io::Result<()> {
    println!("{value}");
    io::stdout().flush()
}

fn run(options: cli::Options) -> io::Result<()> {
    let mock = MockServer::start(options)?;
    output(mock.status()?)?;
    for line in io::stdin().lock().lines() {
        let result = match line?.trim() {
            "quit" => break,
            "pair" => mock.pair(),
            "on" => mock
                .server
                .set_receiving(true)
                .map_err(|code| io::Error::other(code.to_string())),
            "off" => mock
                .server
                .set_receiving(false)
                .map_err(|code| io::Error::other(code.to_string())),
            "forget" => mock
                .server
                .forget_device()
                .map_err(|code| io::Error::other(code.to_string())),
            "status" => Ok(()),
            _ => Err(io::Error::other("unknown command")),
        };
        match result {
            Ok(()) => output(mock.status()?)?,
            Err(_) => eprintln!("mock-ciemnia: command failed"),
        }
    }
    Ok(())
}

fn main() -> ExitCode {
    let options = match cli::parse(std::env::args().skip(1)) {
        Ok(Some(options)) => options,
        Ok(None) => {
            println!("{}", cli::HELP);
            return ExitCode::SUCCESS;
        }
        Err(error) => {
            eprintln!("mock-ciemnia: {error}");
            return ExitCode::from(2);
        }
    };
    match run(options) {
        Ok(()) => ExitCode::SUCCESS,
        Err(_) => {
            eprintln!("mock-ciemnia: server or local test state failed");
            ExitCode::FAILURE
        }
    }
}
