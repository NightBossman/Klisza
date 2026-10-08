param(
    [Parameter(Mandatory)][string]$Tag,
    [string]$Repository = (Split-Path -Parent $PSScriptRoot),
    [Parameter(Mandatory)][string]$NotesFile
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$isTrial = $Tag -ceq 'v0.0.1-test'
if (-not $isTrial -and $Tag -cnotmatch '^v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$') {
    throw 'Expected vMAJOR.MINOR.PATCH or the A5 trial tag v0.0.1-test.'
}
$version = if ($isTrial) { '0.0.0' } else { $Tag.Substring(1) }
$cargo = Get-Content (Join-Path $Repository 'Cargo.toml') -Raw
$android = Get-Content (Join-Path $Repository 'android/app/build.gradle.kts') -Raw
$workspace = [regex]::Match($cargo, '(?ms)^\[workspace\.package\]\s*(.*?)(?=^\[|\z)').Groups[1].Value
$cargoVersion = [regex]::Match($workspace, '(?m)^version\s*=\s*"([^"]+)"').Groups[1].Value
$androidVersion = [regex]::Match($android, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
if ($cargoVersion -cne $version -or $androidVersion -cne $version) {
    throw "Tag and application versions do not match: expected $version."
}
$parts = $version.Split('.') | ForEach-Object { [long]$_ }
$expectedCode = if ($version -eq '0.0.0') { 1 } else { $parts[0] * 10000 + $parts[1] * 100 + $parts[2] }
$actualCode = [regex]::Match($android, 'versionCode\s*=\s*(\d+)').Groups[1].Value
if ($actualCode -ne "$expectedCode") { throw 'Android versionCode does not match D-008.' }
$section = if ($isTrial) { 'Nieopublikowane' } else { $version }
$changelog = Get-Content (Join-Path $Repository 'CHANGELOG.md') -Raw -Encoding UTF8
$pattern = '(?m)^## \[' + [regex]::Escape($section) + '\](?:[^\r\n]*)\r?$'
$headers = [regex]::Matches($changelog, $pattern)
if ($headers.Count -ne 1) { throw "Expected exactly one changelog section: $section." }
$start = $headers[0].Index
$remaining = $changelog.Substring($start + $headers[0].Length)
$nextHeader = [regex]::Match($remaining, '(?m)^## ')
$body = if ($nextHeader.Success) { $remaining.Substring(0, $nextHeader.Index) } else { $remaining }
if (-not $isTrial -and [string]::IsNullOrWhiteSpace($body)) { throw 'Release notes must not be empty.' }
$notes = $headers[0].Value.TrimEnd() + $body.TrimEnd() + "`n"
[IO.File]::WriteAllText($NotesFile, $notes, [Text.UTF8Encoding]::new($false))
[pscustomobject]@{ Version = $version; Prerelease = ($parts[0] -eq 0); Trial = $isTrial }
