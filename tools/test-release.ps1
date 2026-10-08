$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$fixture = Join-Path ([IO.Path]::GetTempPath()) ("klisza-release-tests-" + [guid]::NewGuid())
$checks = 0

function Assert-Check([bool]$Condition, [string]$Message) {
    if (-not $Condition) { throw $Message }
    $script:checks++
}
function Assert-Rejected([scriptblock]$Action, [string]$Message) {
    $rejected = $false
    try { & $Action | Out-Null } catch { $rejected = $true }
    Assert-Check $rejected $Message
}
function Set-Versions([string]$Rust, [string]$Android, [int]$Code) {
    Set-Content (Join-Path $fixture 'Cargo.toml') "[workspace.package]`nversion = `"$Rust`"`n[profile.release]`nopt-level = 'z'"
    Set-Content (Join-Path $fixture 'android/app/build.gradle.kts') "versionName = `"$Android`"`nversionCode = $Code"
}
function Read-Metadata([string]$Tag) {
    & "$PSScriptRoot/release-metadata.ps1" -Tag $Tag -Repository $fixture -NotesFile (Join-Path $fixture 'notes.md')
}

try {
    New-Item -ItemType Directory -Path (Join-Path $fixture 'android/app') -Force | Out-Null
    $changelog = "# Changelog`n`n## [Nieopublikowane]`n`n## [1.0.0] - 2026-10-08`n### Dodano`n- Wydano aplikację.`n`n## [0.1.0] - 2026-10-08`n### Dodano`n- Dodano ekran.`n"
    Set-Content (Join-Path $fixture 'CHANGELOG.md') $changelog -Encoding UTF8
    Set-Versions '0.1.0' '0.1.0' 100
    $metadata = Read-Metadata 'v0.1.0'
    Assert-Check ($metadata.Prerelease -and -not $metadata.Trial) '0.x must be a pre-release.'
    $notes = Get-Content (Join-Path $fixture 'notes.md') -Raw -Encoding UTF8
    Assert-Check ($notes -match 'Dodano ekran' -and $notes -notmatch '1.0.0|Nieopublikowane') 'Only matching changelog notes may be published.'
    Set-Versions '1.0.0' '1.0.0' 10000
    Assert-Check (-not (Read-Metadata 'v1.0.0').Prerelease) '1.0 must be a stable release.'
    $notes = Get-Content (Join-Path $fixture 'notes.md') -Raw -Encoding UTF8
    Assert-Check ($notes -match 'Wydano aplikację' -and $notes -notmatch 'Dodano ekran') 'Extraction must stop before older sections.'
    Assert-Rejected { Read-Metadata 'v0.1.0' } 'Reject tag/version mismatch.'
    Set-Versions '0.1.0' '0.2.0' 100
    Assert-Rejected { Read-Metadata 'v0.1.0' } 'Reject Android/Rust mismatch.'
    Set-Versions '0.1.0' '0.1.0' 1
    Assert-Rejected { Read-Metadata 'v0.1.0' } 'Reject wrong versionCode.'
    Set-Versions '0.2.0' '0.2.0' 200
    Assert-Rejected { Read-Metadata 'v0.2.0' } 'Reject missing changelog section.'
    Set-Versions '0.1.0' '0.1.0' 100
    Set-Content (Join-Path $fixture 'CHANGELOG.md') "## [0.1.0]`n`n"
    Assert-Rejected { Read-Metadata 'v0.1.0' } 'Reject empty release notes.'
    Set-Content (Join-Path $fixture 'CHANGELOG.md') "## [0.1.0]`n- First`n## [0.1.0]`n- Second`n"
    Assert-Rejected { Read-Metadata 'v0.1.0' } 'Reject duplicate changelog versions.'
    foreach ($tag in @('v01.0.0', 'v0.1.0-test', 'v0.1.0;echo bad', '0.1.0')) {
        Assert-Rejected { Read-Metadata $tag } "Reject invalid tag: $tag."
    }
    Set-Versions '0.0.0' '0.0.0' 1
    Set-Content (Join-Path $fixture 'CHANGELOG.md') $changelog -Encoding UTF8
    $metadata = Read-Metadata 'v0.0.1-test'
    Assert-Check ($metadata.Trial -and $metadata.Prerelease -and $metadata.Version -eq '0.0.0') 'A5 trial uses scaffold versions.'
    $notes = Get-Content (Join-Path $fixture 'notes.md') -Raw -Encoding UTF8
    Assert-Check ($notes.Trim() -eq '## [Nieopublikowane]') 'Trial uses the actual unpublished section.'
    Set-Versions '0.1.0' '0.1.0' 100
    Assert-Rejected { Read-Metadata 'v0.0.1-test' } 'Trial exception expires after 0.0.0.'
    $exe = Join-Path $fixture 'ciemnia.exe'
    foreach ($size in @(0, 1, 10000000, 10000001)) {
        $stream = [IO.File]::Create($exe)
        try { $stream.SetLength($size) } finally { $stream.Dispose() }
        if ($size -in @(1, 10000000)) {
            & "$PSScriptRoot/check-ciemnia-size.ps1" -Executable $exe | Out-Null
            Assert-Check $true "Accept executable size $size."
        } else {
            Assert-Rejected { & "$PSScriptRoot/check-ciemnia-size.ps1" -Executable $exe } "Reject executable size $size."
        }
    }
    Assert-Rejected { & "$PSScriptRoot/check-ciemnia-size.ps1" -Executable (Join-Path $fixture 'missing.exe') } 'Reject missing artifact.'
    Write-Output "$checks release checks passed."
} finally {
    $resolved = [IO.Path]::GetFullPath($fixture)
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd([IO.Path]::DirectorySeparatorChar)
    if ((Split-Path -Parent $resolved) -ne $tempRoot -or (Split-Path -Leaf $resolved) -notlike 'klisza-release-tests-*') {
        throw 'Unsafe fixture cleanup path.'
    }
    if (Test-Path -LiteralPath $resolved) { Remove-Item -LiteralPath $resolved -Recurse -Force }
}
