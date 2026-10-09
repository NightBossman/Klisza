param([string]$Executable, [switch]$RunScaffolds)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = Split-Path -Parent $PSScriptRoot
$checks = 0

function Assert-Check([bool]$Condition, [string]$Message) {
    if (-not $Condition) { throw $Message }
    $script:checks++
    Write-Output "PASS: $Message"
}

Push-Location $repoRoot
try {
    $metadataText = & cargo metadata --locked --format-version 1 --no-deps
    if ($LASTEXITCODE -ne 0) { throw 'Cargo metadata failed.' }
    $metadata = $metadataText | ConvertFrom-Json
    $packages = @($metadata.packages)
    $expected = @('ciemnia', 'ciemnia-core', 'mock-ciemnia', 'mock-phone',
        'repo-guard', 'icon-gen', 'lucide-gen', 'demo-media')
    Assert-Check (-not (Compare-Object ($packages.name | Sort-Object) ($expected | Sort-Object))) 'Workspace contains the expected eight packages.'
    foreach ($package in $packages) {
        $localDependencies = @($package.dependencies | Where-Object { $_.source -eq $null })
        $allowed = @(if ($package.name -in @('ciemnia', 'mock-ciemnia', 'mock-phone')) { 'ciemnia-core' })
        if (Compare-Object @($localDependencies | ForEach-Object { $_.name }) $allowed) {
            throw "Invalid workspace dependencies: $($package.name)"
        }
    }
    Assert-Check $true 'Local package dependencies match the architecture.'
    $core = $packages | Where-Object name -EQ 'ciemnia-core'
    $coreManifest = Get-Content $core.manifest_path -Raw
    $platformDependencies = @($core.dependencies | Where-Object {
        $_.name -match '^(windows(?:-.*)?|winapi(?:-.*)?|winreg|ntapi)$'
    })
    Assert-Check ($coreManifest -notmatch 'Win32|windows-sys|windows\s*=' -and $platformDependencies.Count -eq 0) 'The core has no direct Windows API dependencies.'
    $version = ($packages | Where-Object name -EQ 'ciemnia').version
    $android = Get-Content android/app/build.gradle.kts -Raw
    $androidVersion = [regex]::Match($android, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
    Assert-Check (@($packages | Where-Object version -NE $version).Count -eq 0 -and $androidVersion -eq $version) 'All packages and Android share the same version.'

    $vswhere = Join-Path ${env:ProgramFiles(x86)} 'Microsoft Visual Studio/Installer/vswhere.exe'
    $visualStudio = & $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath
    if ($LASTEXITCODE -ne 0 -or -not $visualStudio) { throw 'MSVC Build Tools are required.' }
    $msvc = Get-ChildItem (Join-Path $visualStudio 'VC/Tools/MSVC') -Directory |
        Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
    $dumpbin = Join-Path $msvc.FullName 'bin/Hostx64/x64/dumpbin.exe'
    $kitsRoot = (Get-ItemProperty 'HKLM:/SOFTWARE/Microsoft/Windows Kits/Installed Roots').KitsRoot10
    $sdk = Get-ChildItem (Join-Path $kitsRoot 'bin') -Directory |
        Where-Object { $_.Name -match '^\d+\.\d+\.\d+\.\d+$' -and (Test-Path (Join-Path $_.FullName 'x64/mt.exe')) } |
        Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
    $mt = Join-Path $sdk.FullName 'x64/mt.exe'
    $exe = if ($Executable) { (Resolve-Path -LiteralPath $Executable).Path } else { Join-Path $metadata.target_directory 'release/ciemnia.exe' }
    $bytes = [IO.File]::ReadAllBytes($exe)
    $peOffset = [BitConverter]::ToInt32($bytes, 0x3c)
    $machine = [BitConverter]::ToUInt16($bytes, $peOffset + 4)
    $magic = [BitConverter]::ToUInt16($bytes, $peOffset + 24)
    $subsystem = [BitConverter]::ToUInt16($bytes, $peOffset + 24 + 68)
    Assert-Check ($machine -eq 0x8664 -and $magic -eq 0x20b -and $subsystem -eq 2) 'The executable is x64 PE32+ with the Windows GUI subsystem.'
    $imports = & $dumpbin /nologo /dependents $exe
    if ($LASTEXITCODE -ne 0) { throw 'PE import inspection failed.' }
    $dlls = @($imports | ForEach-Object { if ($_ -match '^\s+(\S+\.dll)\s*$') { $Matches[1] } })
    $dynamicCrt = @($dlls | Where-Object { $_ -match '^(api-ms-win-crt-|vcruntime|msvcp|msvcr|concrt|ucrtbase)' })
    Assert-Check ($dlls.Count -gt 0 -and $dynamicCrt.Count -eq 0) 'No dynamic Visual C++ or Universal CRT imports.'

    $manifestPath = Join-Path $metadata.target_directory 'ciemnia-embedded.manifest'
    & $mt -nologo "-inputresource:$exe;#1" "-out:$manifestPath"
    if ($LASTEXITCODE -ne 0) { throw 'Embedded manifest extraction failed.' }
    [xml]$manifest = Get-Content $manifestPath -Raw
    $dpi = $manifest.SelectSingleNode("//*[local-name()='dpiAwareness' and namespace-uri()='http://schemas.microsoft.com/SMI/2016/WindowsSettings']")
    $longPath = $manifest.SelectSingleNode("//*[local-name()='longPathAware' and namespace-uri()='http://schemas.microsoft.com/SMI/2016/WindowsSettings']")
    $compatibility = $manifest.SelectSingleNode("//*[local-name()='supportedOS' and namespace-uri()='urn:schemas-microsoft-com:compatibility.v1']")
    $privileges = $manifest.SelectSingleNode("//*[local-name()='requestedExecutionLevel']")
    Assert-Check ($null -ne $dpi -and $dpi.InnerText -eq 'PerMonitorV2' -and
        $null -ne $longPath -and $longPath.InnerText -eq 'true' -and
        $null -ne $compatibility -and $compatibility.Id -eq '{8e0f7a12-bfb3-4fe8-b9a5-48fd50a15a9a}' -and
        $null -ne $privileges -and $privileges.level -eq 'asInvoker') 'Embedded manifest declares DPI, long paths, Windows compatibility and no elevation.'
    $versionInfo = (Get-Item $exe).VersionInfo
    Assert-Check ($versionInfo.FileVersion -eq $version -and $versionInfo.ProductVersion -eq $version -and
        $versionInfo.OriginalFilename -eq 'ciemnia.exe') 'Embedded version matches Cargo.'
    $certificateSize = [BitConverter]::ToUInt32($bytes, $peOffset + 24 + 112 + 4 * 8 + 4)
    Assert-Check ($certificateSize -eq 0) 'The executable has no code signing certificate.'

    if ($RunScaffolds) {
        $process = Start-Process -FilePath $exe -WindowStyle Hidden -PassThru
        if (-not $process.WaitForExit(5000)) {
            $process.Kill()
            throw 'Ciemnia scaffold did not exit within five seconds.'
        }
        Assert-Check ($process.ExitCode -eq 0) 'Ciemnia scaffold starts and exits successfully.'
        foreach ($package in $packages | Where-Object { $_.name -notin @('ciemnia', 'ciemnia-core') }) {
            $tool = Join-Path $metadata.target_directory "release/$($package.name).exe"
            $stderr = Join-Path $metadata.target_directory "$($package.name)-scaffold.stderr"
            $process = Start-Process -FilePath $tool -ArgumentList '--check' -WindowStyle Hidden -PassThru -RedirectStandardError $stderr
            if (-not $process.WaitForExit(5000)) {
                $process.Kill()
                throw "Tool scaffold did not exit: $($package.name)"
            }
            $diagnostic = Get-Content $stderr -Raw
            Assert-Check ($process.ExitCode -eq 2 -and $diagnostic -match 'scaffold') "$($package.name) does not report a false success."
        }
    }
    Write-Output "$checks checks passed; ciemnia.exe: $($bytes.Length) bytes."
} finally {
    Pop-Location
}
