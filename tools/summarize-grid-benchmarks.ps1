param([Parameter(Mandatory)][string]$Path)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$report = Get-Content -LiteralPath $Path -Raw | ConvertFrom-Json
foreach ($benchmark in $report.benchmarks) {
    $result = [ordered]@{ name = $benchmark.name; iterations = $benchmark.repeatIterations }
    if ($null -ne $benchmark.sampledMetrics.PSObject.Properties['frameDurationCpuMs']) {
        $cpuMetric = $benchmark.sampledMetrics.frameDurationCpuMs
        $cpu = @($cpuMetric.runs | ForEach-Object { $_ | ForEach-Object { [double]$_ } })
        $overrun = @($benchmark.sampledMetrics.frameOverrunMs.runs | ForEach-Object { $_ | ForEach-Object { [double]$_ } })
        if ($cpu.Count -eq 0 -or $overrun.Count -ne $cpu.Count) { throw 'Incomplete frame samples.' }
        $result.frames = $cpu.Count
        $result.cpuP95Ms = $cpuMetric.P95
        $result.cpuOver8_3Percent = 100 * @($cpu | Where-Object { $_ -gt 8.3 }).Count / $cpu.Count
        $result.missedDeadlinePercent = 100 * @($overrun | Where-Object { $_ -gt 0 }).Count / $overrun.Count
    }
    if ($null -ne $benchmark.metrics.PSObject.Properties['timeToInitialDisplayMs']) {
        if ($null -eq $benchmark.metrics.PSObject.Properties['timeToFullDisplayMs']) {
            throw 'The startup measurement did not capture the grid readiness marker.'
        }
        $result.initialDisplayMs = $benchmark.metrics.timeToInitialDisplayMs.runs
        $result.gridDisplayMs = $benchmark.metrics.timeToFullDisplayMs.runs
    }
    if ($benchmark.name -in 'openViewer', 'closeViewer') {
        foreach ($metric in 'actionToFirstDrawMs', 'actionToMotionMs', 'actionToSettledMs', 'motionFrame') {
            $measurement = $benchmark.metrics.PSObject.Properties[$metric]
            if ($null -eq $measurement -or @($measurement.Value.runs).Count -ne $benchmark.repeatIterations) {
                throw "Missing viewer measurement: $metric."
            }
            $result[$metric] = $measurement.Value.runs
        }
    }
    [pscustomobject]$result | ConvertTo-Json -Compress
}
