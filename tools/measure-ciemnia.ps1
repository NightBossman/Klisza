param(
    [Parameter(Mandatory)][ValidateRange(1, 2147483647)][int]$ProcessId,
    [ValidateRange(1, 86400)][int]$DurationSeconds = 600,
    [ValidateRange(10, 60000)][int]$SampleIntervalMilliseconds = 1000,
    [ValidateSet('Idle', 'Transfer')][string]$Mode = 'Idle',
    [switch]$AsObject
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$target = [Diagnostics.Process]::GetProcessById($ProcessId)
try {
    $target.Refresh()
    $cpuStart = $target.TotalProcessorTime.TotalSeconds
    $clock = [Diagnostics.Stopwatch]::StartNew()
    $maximumWorkingSet = [long]0
    $peakWorkingSet = [long]0
    $samples = 0
    do {
        $target.Refresh()
        if ($target.HasExited) { throw 'The measured process exited before the measurement finished.' }
        $maximumWorkingSet = [Math]::Max($maximumWorkingSet, $target.WorkingSet64)
        $peakWorkingSet = [Math]::Max($peakWorkingSet, $target.PeakWorkingSet64)
        $cpuEnd = $target.TotalProcessorTime.TotalSeconds
        $samples++
        $remaining = $DurationSeconds * 1000 - $clock.Elapsed.TotalMilliseconds
        if ($remaining -le 0) { break }
        Start-Sleep -Milliseconds ([int][Math]::Min($SampleIntervalMilliseconds, [Math]::Ceiling($remaining)))
    } while ($true)
    $elapsed = $clock.Elapsed.TotalSeconds
    $cpu = [Math]::Max([double]0, [double](($cpuEnd - $cpuStart) / $elapsed * 100))
    $memoryLimit = if ($Mode -eq 'Idle') { 15000000 } else { 50000000 }
    $memory = if ($Mode -eq 'Idle') { $maximumWorkingSet } else { $peakWorkingSet }
    $passed = $memory -le $memoryLimit -and ($Mode -ne 'Idle' -or ($elapsed -ge 600 -and $cpu -lt 0.1))
    $result = [pscustomobject]@{
        Mode = $Mode
        DurationSeconds = $elapsed
        Samples = $samples
        MaximumWorkingSetBytes = $maximumWorkingSet
        LifetimePeakWorkingSetBytes = $peakWorkingSet
        CpuSeconds = $cpuEnd - $cpuStart
        CpuPercentOneCore = $cpu
        Passed = $passed
    }
    if ($AsObject) { return $result }
    $culture = [Globalization.CultureInfo]::InvariantCulture
    $status = if ($passed) { 'OK' } else { 'NIE SPEŁNIA LIMITÓW' }
    '- R8: {0}, {1} s, WS maks. {2} MB, szczyt od startu {3} MB, CPU {4}% jednego rdzenia ({5} s CPU), próbek {6}; {7}.' -f `
        $Mode, $elapsed.ToString('F2', $culture), ($maximumWorkingSet / 1000000).ToString('F3', $culture), `
        ($peakWorkingSet / 1000000).ToString('F3', $culture), $cpu.ToString('F4', $culture), `
        ($cpuEnd - $cpuStart).ToString('F4', $culture), $samples, $status
    if (-not $passed) { throw 'CI-ZASOBY: measurement is incomplete or exceeds the limits.' }
} finally {
    $target.Dispose()
}
