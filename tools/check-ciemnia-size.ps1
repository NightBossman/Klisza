param([Parameter(Mandatory)][string]$Executable)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$size = (Get-Item -LiteralPath $Executable).Length
if ($size -le 0 -or $size -gt 10000000) {
    throw "CI-ZASOBY-3: ciemnia.exe must contain 1..10000000 bytes; got $size."
}
Write-Output "CI-ZASOBY-3: $size / 10000000 bytes."
