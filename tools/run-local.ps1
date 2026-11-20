$ErrorActionPreference = 'Stop'
$tool = $args[0]
if ($tool -notin 'gradle', 'cargo', 'git') {
    throw 'Select gradle, cargo, or git.'
}

$toolArguments = @($args | Select-Object -Skip 1)
[System.Diagnostics.Process]::GetCurrentProcess().PriorityClass = 'BelowNormal'
$env:CARGO_BUILD_JOBS = '1'
$env:RUST_TEST_THREADS = '1'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)

switch ($tool) {
    'gradle' {
        Set-Location -LiteralPath 'android'
        $env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -XX:ActiveProcessorCount=2".Trim()
        & .\gradlew.bat --no-daemon --no-parallel --max-workers=1 '-Pkotlin.compiler.execution.strategy=in-process' @toolArguments
    }
    'cargo' { & cargo @toolArguments }
    'git' { & git @toolArguments }
}

exit $LASTEXITCODE
