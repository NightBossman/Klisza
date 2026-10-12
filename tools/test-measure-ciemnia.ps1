$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$measure = Join-Path $PSScriptRoot 'measure-ciemnia.ps1'
$result = & $measure -ProcessId $PID -DurationSeconds 1 -SampleIntervalMilliseconds 100 -AsObject
if ($result.DurationSeconds -lt 1 -or $result.Samples -lt 2) { throw 'Measurement did not cover the requested interval.' }
if ($result.MaximumWorkingSetBytes -le 0 -or $result.LifetimePeakWorkingSetBytes -lt $result.MaximumWorkingSetBytes) {
    throw 'Real process memory was not captured.'
}
if ($result.CpuSeconds -lt 0 -or $result.CpuPercentOneCore -lt 0) { throw 'CPU delta must not be negative.' }
if ($result.Passed) { throw 'A short idle measurement must never satisfy the ten-minute requirement.' }
$checks = 4
foreach ($arguments in @(
    @{ ProcessId = -1 },
    @{ ProcessId = $PID; DurationSeconds = 0 },
    @{ ProcessId = $PID; SampleIntervalMilliseconds = 0 },
    @{ ProcessId = $PID; Mode = 'Unknown' }
)) {
    $rejected = $false
    try { & $measure @arguments -AsObject | Out-Null } catch { $rejected = $true }
    if (-not $rejected) { throw 'Invalid measurement arguments were accepted.' }
    $checks++
}
$info = [Diagnostics.ProcessStartInfo]::new()
$info.FileName = (Get-Process -Id $PID).Path
$info.Arguments = '-NoProfile -NonInteractive -Command "Start-Sleep -Milliseconds 400"'
$info.UseShellExecute = $false
$info.CreateNoWindow = $true
$child = [Diagnostics.Process]::Start($info)
try {
    $rejected = $false
    try { & $measure -ProcessId $child.Id -DurationSeconds 4 -SampleIntervalMilliseconds 100 -AsObject | Out-Null } catch { $rejected = $true }
    if (-not $rejected) { throw 'An early process exit must invalidate the measurement.' }
    $checks++
} finally {
    if (-not $child.HasExited) { $child.Kill() }
    $child.Dispose()
}
$info.Arguments = '-NoProfile -NonInteractive -Command "$timer = [Diagnostics.Stopwatch]::StartNew(); while ($timer.Elapsed.TotalSeconds -lt 4) { for ($n = 1; $n -lt 1000; $n++) { [Math]::Sqrt($n) | Out-Null } }"'
$busy = [Diagnostics.Process]::Start($info)
try {
    $result = & $measure -ProcessId $busy.Id -DurationSeconds 1 -SampleIntervalMilliseconds 100 -Mode Transfer -AsObject
    $expected = $result.CpuSeconds / $result.DurationSeconds * 100
    if ($result.CpuSeconds -le 0 -or [Math]::Abs($result.CpuPercentOneCore - $expected) -gt 0.00000001) {
        throw 'CPU utilization lost fractional precision or did not measure real CPU work.'
    }
    $checks++
} finally {
    if (-not $busy.HasExited) { $busy.Kill() }
    $busy.Dispose()
}
Write-Output "Resource measurement: $checks checks passed."
