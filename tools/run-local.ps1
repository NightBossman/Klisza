$ErrorActionPreference = 'Stop'
$tool = $args[0]
if ($tool -notin 'gradle', 'cargo', 'git') {
    throw 'Select gradle, cargo, or git.'
}

$toolArguments = @($args | Select-Object -Skip 1)
[System.Diagnostics.Process]::GetCurrentProcess().PriorityClass = 'BelowNormal'
# Child processes inherit the mask, so JIT, GC, lint and R8 threads cannot spill over to the owner's cores.
$cores = [Environment]::ProcessorCount
if ($cores -gt 2) {
    [System.Diagnostics.Process]::GetCurrentProcess().ProcessorAffinity = [IntPtr](3L -shl ($cores - 2))
}
$env:CARGO_BUILD_JOBS = '1'
$env:RUST_TEST_THREADS = '1'
Set-Location -LiteralPath (Split-Path -Parent $PSScriptRoot)

switch ($tool) {
    'gradle' {
        Set-Location -LiteralPath 'android'
        $env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -XX:ActiveProcessorCount=2".Trim()
        # This PC has spare RAM but little CPU; a larger local heap than in CI means less garbage collection.
        & .\gradlew.bat --no-daemon --no-parallel --max-workers=1 '-Pkotlin.compiler.execution.strategy=in-process' `
            '-Dorg.gradle.jvmargs=-Xmx6g -Dfile.encoding=UTF-8' @toolArguments
    }
    'cargo' { & cargo @toolArguments }
    'git' { & git @toolArguments }
}

exit $LASTEXITCODE
