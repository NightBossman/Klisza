param(
    [int]$Runs = 5,
    [string]$Branch = 'main',
    [double]$WarnMinutes = 8,
    [double]$LimitMinutes = 10
)

$ErrorActionPreference = 'Stop'

function Format-Duration([double]$Seconds) {
    '{0}:{1:00}' -f [math]::Floor($Seconds / 60), [math]::Floor($Seconds % 60)
}

$listJson = & gh run list --workflow ci.yml --branch $Branch --status completed --limit $Runs --json 'databaseId,headSha,createdAt,conclusion'
if ($LASTEXITCODE -ne 0) { throw 'gh run list failed; check gh auth status.' }
# Windows PowerShell 5.1 emits a JSON array as one object, so enumerate it explicitly.
$runList = @(($listJson -join "`n") | ConvertFrom-Json | ForEach-Object { $_ })
if ($runList.Count -eq 0) {
    Write-Output "No completed CI runs on $Branch."
    exit 0
}

$worst = $null
foreach ($run in $runList) {
    $jobsJson = & gh run view $run.databaseId --json jobs
    if ($LASTEXITCODE -ne 0) { throw "gh run view $($run.databaseId) failed." }
    $cells = @()
    foreach ($job in (($jobsJson -join "`n") | ConvertFrom-Json).jobs | Sort-Object name) {
        if (-not $job.startedAt -or -not $job.completedAt) { continue }
        $seconds = ([datetime]$job.completedAt - [datetime]$job.startedAt).TotalSeconds
        $mark = if ($seconds -gt $LimitMinutes * 60) { '!!' } elseif ($seconds -gt $WarnMinutes * 60) { '!' } else { '' }
        $cells += "$($job.name) $(Format-Duration $seconds)$mark"
        if (-not $worst -or $seconds -gt $worst.Seconds) {
            $worst = [pscustomobject]@{ Seconds = $seconds; Job = $job.name; Run = $run.databaseId }
        }
    }
    $date = ([datetime]$run.createdAt).ToString('yyyy-MM-dd HH:mm')
    Write-Output ("{0} {1} {2} {3}: {4}" -f $run.databaseId, $run.headSha.Substring(0, 7), $date, $run.conclusion, ($cells -join ', '))
}

$verdict = if ($worst.Seconds -gt $LimitMinutes * 60) { 'OVER LIMIT' }
    elseif ($worst.Seconds -gt $WarnMinutes * 60) { 'INTERVENE' }
    else { 'OK' }
Write-Output ("Longest job: {0} {1} (run {2}); intervene above {3} min, limit {4} min: {5}" -f `
    $worst.Job, (Format-Duration $worst.Seconds), $worst.Run, $WarnMinutes, $LimitMinutes, $verdict)
