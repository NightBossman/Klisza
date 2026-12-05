param(
    [string]$AdbPath = (Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'),
    [ValidateRange(1, 600)][int]$TimeoutSeconds = 120,
    [string]$TestClass = '',
    [switch]$InstallApks,
    [switch]$IncludeRemovableStorage
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = Split-Path -Parent $PSScriptRoot
$outputDirectory = Join-Path $repoRoot 'local/android-device-tests'
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
$output = Join-Path $outputDirectory 'instrumentation.log'
$errors = Join-Path $outputDirectory 'adb.stderr.log'
if ($InstallApks) {
    foreach ($apk in @('android/app/build/outputs/apk/debug/app-debug.apk', 'android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk')) {
        & $AdbPath install -r -t --no-streaming (Join-Path $repoRoot $apk)
        if ($LASTEXITCODE -ne 0) { throw "Installation failed: $apk. No automatic retry." }
    }
} else {
    $packages = @{
        'pl.nightbosman.klisza.debug' = 'android/app/build/outputs/apk/debug/app-debug.apk'
        'pl.nightbosman.klisza.debug.test' = 'android/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'
    }
    foreach ($package in $packages.Keys) {
        $installed = & $AdbPath shell pm path $package
        if ($LASTEXITCODE -ne 0 -or ($installed -join "`n") -notmatch '^package:(/data/app/[A-Za-z0-9_~+./=\-]+/base\.apk)$') {
            throw "Package missing: $package. Arrange both confirmations before using -InstallApks."
        }
        $remoteHash = & $AdbPath shell sha256sum $Matches[1]
        if ($LASTEXITCODE -ne 0) { throw "Could not check the installed APK: $package" }
        $localHash = (Get-FileHash -LiteralPath (Join-Path $repoRoot $packages[$package]) -Algorithm SHA256).Hash
        if ((($remoteHash -join "`n") -split '\s+')[0] -ne $localHash) {
            throw "Installed APK differs from the local build: $package. Arrange installation before using -InstallApks."
        }
    }
}
$runner = 'pl.nightbosman.klisza.debug.test/androidx.test.runner.AndroidJUnitRunner'
$runnerArguments = @('shell', 'am', 'instrument', '-w', '-r')
if (-not $IncludeRemovableStorage) {
    $runnerArguments += @('-e', 'notClass', 'pl.nightbosman.klisza.AlbumTransfersTest#movingToRemovableStoragePreservesKliszaMetadataAndTheOriginalBytes')
}
if ($TestClass) {
    if ($TestClass -notmatch '^pl\.nightbosman\.klisza\.[A-Za-z0-9_.,]+$') { throw 'Invalid test class filter.' }
    $runnerArguments += @('-e', 'class', $TestClass)
}
$runnerArguments += $runner
$process = Start-Process -FilePath $AdbPath -ArgumentList $runnerArguments -WindowStyle Hidden -PassThru -RedirectStandardOutput $output -RedirectStandardError $errors
# Windows PowerShell reports no ExitCode unless the handle was opened before the process exits.
$null = $process.Handle
$clock = [Diagnostics.Stopwatch]::StartNew()
$activatedTest = ''
try {
    while (-not $process.HasExited -and $clock.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
        $tail = (Get-Content -LiteralPath $output -Tail 12) -join "`n"
        if ($tail.TrimEnd().EndsWith('INSTRUMENTATION_STATUS_CODE: 1') -and
            ($tail.Contains('class=pl.nightbosman.klisza.PlatformSmokeTest') -or $tail.Contains('class=pl.nightbosman.klisza.OnboardingScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.CleanerScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.GalleryChromeTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.SettingsScreenTest') -or $tail.Contains('class=pl.nightbosman.klisza.NavigationScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.MediaGridTest') -or $tail.Contains('class=pl.nightbosman.klisza.GridPinchTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.PhotosTimelineScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.PhotosFastScrollTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.TileBadgesScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.SelectionScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.SortingScreenTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.FrameDiagnosticsTest') -or
                $tail.Contains('class=pl.nightbosman.klisza.PhotosEmptyStateTest'))) {
            $current = [regex]::Match($tail, 'INSTRUMENTATION_STATUS: current=(\d+)').Groups[1].Value
            if ($current -ne $activatedTest) {
                # MIUI can leave startActivitySync waiting; the shell launches the same
                # intent observed by ActivityScenario without replacing its assertions.
                Start-Sleep -Milliseconds 150
                & $AdbPath shell am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10008000 -n pl.nightbosman.klisza.debug/pl.nightbosman.klisza.MainActivity | Out-Null
                if ($LASTEXITCODE -ne 0) { throw 'Could not activate the instrumented activity.' }
                $activatedTest = $current
            }
        }
        Start-Sleep -Milliseconds 250
    }
    if (-not $process.HasExited) { throw 'Instrumented tests exceeded the timeout.' }
    $process.WaitForExit()
    Get-Content -LiteralPath $output -Tail 40
    if ($process.ExitCode -ne 0 -or -not (Select-String -LiteralPath $output -Pattern 'OK \(\d+ tests?\)' -Quiet)) {
        throw 'Instrumented tests failed; see local/android-device-tests/instrumentation.log.'
    }
} finally {
    if (-not $process.HasExited) {
        & $AdbPath shell am force-stop pl.nightbosman.klisza.debug | Out-Null
        if (-not $process.WaitForExit(5000)) { $process.Kill() }
    }
    $process.Dispose()
}
