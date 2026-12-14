$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = Split-Path -Parent $PSScriptRoot
$checks = 0

function Invoke-Generator([string]$Package, [bool]$ExpectedSuccess) {
    $output = & cargo run -q --locked -p $Package -- --check 2>&1
    $code = $LASTEXITCODE
    if (($ExpectedSuccess -and $code -ne 0) -or (-not $ExpectedSuccess -and $code -ne 1)) {
        throw "$Package returned $code : $output"
    }
    $script:checks++
}

function Test-ChangedFile([string]$Package, [string]$RelativePath, [bool]$Missing) {
    $path = Join-Path $repoRoot $RelativePath
    $original = [IO.File]::ReadAllBytes($path)
    try {
        if ($Missing) {
            [IO.File]::Delete($path)
        } else {
            $changed = [byte[]]$original.Clone()
            $changed[$changed.Length - 1] = $changed[$changed.Length - 1] -bxor 1
            [IO.File]::WriteAllBytes($path, $changed)
        }
        Invoke-Generator $Package $false
        if ($Missing) {
            if ([IO.File]::Exists($path)) { throw '--check repaired a missing file.' }
        } elseif ([Convert]::ToBase64String([IO.File]::ReadAllBytes($path)) -ne [Convert]::ToBase64String($changed)) {
            throw '--check modified a changed file.'
        }
    } finally {
        [IO.File]::WriteAllBytes($path, $original)
    }
}

Push-Location $repoRoot
try {
    Invoke-Generator 'lucide-gen' $true
    Invoke-Generator 'icon-gen' $true
    $vector = 'android/core/designsystem/src/main/kotlin/pl/nightbosman/klisza/core/designsystem/icons/Heart.kt'
    Test-ChangedFile 'lucide-gen' $vector $false
    Test-ChangedFile 'lucide-gen' $vector $true
    Test-ChangedFile 'icon-gen' 'desktop/ciemnia/resources/ciemnia.ico' $false
    Test-ChangedFile 'icon-gen' 'desktop/ciemnia/resources/tray-error-dark.ico' $true
    Test-ChangedFile 'icon-gen' 'docs/img/klisza-icon.png' $false
    Test-ChangedFile 'icon-gen' 'docs/img/banner-dark.png' $true
    Test-ChangedFile 'icon-gen' 'android/app/src/main/res/drawable/ic_launcher_foreground.xml' $false
    Test-ChangedFile 'icon-gen' 'android/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml' $true
    Invoke-Generator 'lucide-gen' $true
    Invoke-Generator 'icon-gen' $true
    Write-Output "PASS: $checks generator checks, including seven rejected manual changes; files restored."
} finally {
    Pop-Location
}
