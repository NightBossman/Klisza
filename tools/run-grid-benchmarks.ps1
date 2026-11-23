param(
    [ValidateSet('Profile', 'Verify')][string]$Compilation = 'Profile',
    [string[]]$Methods = @(),
    [string]$AdbPath = (Join-Path $env:LOCALAPPDATA 'Android/Sdk/platform-tools/adb.exe'),
    [switch]$PreflightOnly
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = Split-Path -Parent $PSScriptRoot
$target = 'pl.nightbosman.klisza.benchmark'
$testPackage = "$target.tests"
$viewerMethods = @('openViewer', 'closeViewer')
$profileMethods = @('coldStartupWithProfile', 'ordinaryScroll', 'ordinaryScroll12', 'heldFastScroll', 'heldFastScroll12', 'pinchDensity')
$defaultMethods = if ($Compilation -eq 'Profile') { $profileMethods } else { @('coldStartup') }
$allowedMethods = if ($Compilation -eq 'Profile') { $profileMethods + $viewerMethods + 'albumScroll' } else { $defaultMethods }
if ($Methods.Count -eq 0) { $Methods = $defaultMethods }
if (@($Methods | Where-Object { $_ -notin $allowedMethods }).Count -ne 0) { throw 'Method does not match the compilation phase.' }
if (@($Methods | Select-Object -Unique).Count -ne $Methods.Count) { throw 'Duplicate benchmark methods.' }

function Invoke-Adb([string[]]$Arguments) {
    $output = & $AdbPath @Arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $($Arguments -join ' ')`n$($output -join "`n")" }
    return ($output -join "`n").Trim()
}

function Assert-InstalledApk([string]$Package, [string]$RelativeApk) {
    $localHash = (Get-FileHash -LiteralPath (Join-Path $repoRoot $RelativeApk) -Algorithm SHA256).Hash.ToLowerInvariant()
    $paths = & $AdbPath shell pm path $Package 2>&1
    if ($LASTEXITCODE -ne 0 -or ($paths -join "`n") -notmatch '^package:(/data/app/[A-Za-z0-9_~+./=\-]+/base\.apk)$') {
        throw "Expected one installed APK for $Package. Arrange installation separately; this script never installs APKs."
    }
    $remoteHash = Invoke-Adb @('shell', 'sha256sum', $Matches[1])
    if (($remoteHash -split '\s+')[0] -ne $localHash) { throw "Installed APK differs from the local build: $Package" }
    return $localHash
}

function Assert-Compilation([string]$Expected) {
    $state = Invoke-Adb @('shell', 'dumpsys', 'package', $target)
    $filters = @([regex]::Matches($state, '(?m)^\s*(?:arm64|arm):\s+\[status=([^\]]+)\]') |
        ForEach-Object { $_.Groups[1].Value })
    if ($filters.Count -eq 0 -or @($filters | Where-Object { $_ -ne $Expected }).Count -ne 0) {
        throw "Unexpected ART compilation state: $($filters -join ', '); expected $Expected."
    }
    return $filters
}

function Invoke-ProfileBroadcast([string]$Action, [int]$ExpectedResult, [string[]]$Extras = @()) {
    $arguments = @('shell', 'am', 'broadcast', '--include-stopped-packages', '-a', "androidx.profileinstaller.action.$Action",
        '-n', "$target/androidx.profileinstaller.ProfileInstallReceiver") + $Extras
    $result = Invoke-Adb $arguments
    if ($result -notmatch "Broadcast completed: result=$ExpectedResult(?:,|\s|$)") { throw "Profile operation failed: $result" }
}

$appHash = Assert-InstalledApk $target 'android/app/build/outputs/apk/benchmarkRelease/app-benchmarkRelease.apk'
$testHash = Assert-InstalledApk $testPackage 'android/benchmark/build/outputs/apk/benchmarkRelease/benchmark-benchmarkRelease.apk'
$sdk = Invoke-Adb @('shell', 'getprop', 'ro.build.version.sdk')
if ($sdk -ne '33') { throw 'This manual compilation procedure targets the Android 13 reference device.' }
if ($PreflightOnly) {
    Write-Output "Preflight passed; installed APKs match. No device state changed. Phase: $Compilation. Methods: $($Methods -join ', ')."
    return
}

$sessionId = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff')
$outputDirectory = Join-Path $repoRoot "local/grid-benchmarks/$sessionId"
New-Item -ItemType Directory -Path $outputDirectory -Force | Out-Null
$filter = if ($Compilation -eq 'Profile') { 'speed-profile' } else { 'verify' }
$record = [ordered]@{
    startedUtc = [DateTime]::UtcNow.ToString('o'); phase = $Compilation; compilationFilter = $filter
    compilationManagedBy = 'host'; benchmarkCompilationEnabled = $false
    appSha256 = $appHash; testSha256 = $testHash; sdk = $sdk
    batteryBefore = ''; status = 'preparing'; completed = @(); error = $null
}
$recordPath = Join-Path $outputDirectory 'session.json'
try {
    $record.batteryBefore = ((Invoke-Adb @('shell', 'dumpsys', 'battery')) -split "`n" |
        Where-Object { $_ -match '^\s*(status|level|temperature):' }) -join "`n"
    # Skipping SDK compilation also skips its profile checks; require explicit evidence here.
    Invoke-ProfileBroadcast 'SKIP_FILE' 10 @('--es', 'EXTRA_SKIP_FILE_OPERATION', 'WRITE_SKIP_FILE')
    if ($Compilation -eq 'Profile') { Invoke-ProfileBroadcast 'INSTALL_PROFILE' 1 }
    $null = Invoke-Adb @('shell', 'am', 'force-stop', $target)
    $compileResult = Invoke-Adb @('shell', 'cmd', 'package', 'compile', '-f', '-m', $filter, $target)
    if ($compileResult -notmatch '(?m)^Success\s*$') { throw "ART compilation failed: $compileResult" }
    $null = Assert-Compilation $filter
    $record.status = 'running'
    $record | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $recordPath -Encoding utf8
    foreach ($method in $Methods) {
        $null = Assert-Compilation $filter
        $class = if ($method.StartsWith('coldStartup')) { 'StartupBenchmark' }
            elseif ($method -in $viewerMethods) { 'ViewerTransitionBenchmark' }
            else { 'PhotosScrollBenchmark' }
        $remoteDirectory = "/sdcard/Android/media/$testPackage/grid-$sessionId/$method"
        $logPath = Join-Path $outputDirectory "$method.log"
        $arguments = @('shell', 'am', 'instrument', '-w', '-r', '-e', 'class', "pl.nightbosman.klisza.benchmark.$class#$method",
            '-e', 'targetAppId', $target, '-e', 'androidx.benchmark.compilation.enabled', 'false',
            '-e', 'additionalTestOutputDir', $remoteDirectory, "$testPackage/androidx.test.runner.AndroidJUnitRunner")
        Write-Output "Running $method with $filter; APK installation is disabled."
        & $AdbPath @arguments > $logPath 2>&1
        if ($LASTEXITCODE -ne 0 -or -not (Select-String -LiteralPath $logPath -Pattern '^OK \(1 test\)' -Quiet)) {
            throw "Benchmark failed: $method. Stopped without retry; see $logPath."
        }
        $null = Assert-Compilation $filter
        $jsonPath = Join-Path $outputDirectory "$method.json"
        $null = Invoke-Adb @('pull', "$remoteDirectory/$testPackage-benchmarkData.json", $jsonPath)
        $data = Get-Content -LiteralPath $jsonPath -Raw | ConvertFrom-Json
        if (@($data.benchmarks).Count -ne 1 -or $data.benchmarks[0].name -ne $method -or $data.benchmarks[0].repeatIterations -ne 3) {
            throw "Incomplete or mismatched benchmark report: $method."
        }
        $summary = & (Join-Path $PSScriptRoot 'summarize-grid-benchmarks.ps1') -Path $jsonPath | ConvertFrom-Json
        $record.completed += [ordered]@{ method = $method; compilationFilter = $filter; summary = $summary }
        $record | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $recordPath -Encoding utf8
        Write-Output "Completed $method. Report: $jsonPath"
    }
    $record.status = 'passed'
} catch {
    $record.status = 'failed'
    $record.error = $_.Exception.Message
    throw
} finally {
    $record | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath $recordPath -Encoding utf8
}
