$ErrorActionPreference = 'Stop'
$root = __ROOT__
$parentId = __PARENT__
$startup = [Threading.Mutex]::new($false, __STARTUP__)
$instance = [Threading.Mutex]::new($false, __INSTANCE__)
$hasStartup = $false
$hasInstance = $false
try {
    $parent = Get-Process -Id $parentId -ErrorAction SilentlyContinue
    if ($parent) { $parent.WaitForExit() }
    try { $hasStartup = $startup.WaitOne(10000) }
    catch [Threading.AbandonedMutexException] { $hasStartup = $true }
    try { $hasInstance = $instance.WaitOne(0) }
    catch [Threading.AbandonedMutexException] { $hasInstance = $true }
    if (-not $hasStartup -or -not $hasInstance) { throw 'Receiver is running' }
    if (-not [IO.Path]::IsPathRooted($root) -or -not [IO.Path]::GetDirectoryName($root)) { throw 'Invalid root' }
    $ancestor = $root
    while ($ancestor) {
        if (Test-Path -LiteralPath $ancestor) {
            if ((Get-Item -LiteralPath $ancestor -Force).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Reparse point' }
        }
        $ancestor = [IO.Path]::GetDirectoryName($ancestor)
    }
    foreach ($name in @('ciemnia.exe', 'ciemnia.exe.new', 'ciemnia.exe.previous', 'ciemnia.png')) {
        $target = [IO.Path]::GetFullPath([IO.Path]::Combine($root, $name))
        if ([IO.Path]::GetDirectoryName($target) -ne [IO.Path]::GetFullPath($root)) { throw 'Invalid target' }
        if (Test-Path -LiteralPath $target) {
            $item = Get-Item -LiteralPath $target -Force
            if ($item.PSIsContainer -or ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) { throw 'Invalid program file' }
            for ($attempt = 0; $attempt -lt 4; $attempt++) {
                try { Remove-Item -LiteralPath $target -Force; break }
                catch {
                    if ($attempt -eq 3 -or ($_.Exception -isnot [IO.IOException] -and $_.Exception -isnot [UnauthorizedAccessException])) { throw }
                    Start-Sleep -Milliseconds (100 * [Math]::Pow(2, $attempt))
                }
            }
        }
    }
    if ((Test-Path -LiteralPath $root) -and @(Get-ChildItem -LiteralPath $root -Force).Count -eq 0) {
        [IO.Directory]::Delete($root, $false)
    }
} catch {
    Add-Type -AssemblyName System.Windows.Forms
    [void][Windows.Forms.MessageBox]::Show(__ERROR__, __TITLE__)
    exit 1
} finally {
    if ($hasInstance) { $instance.ReleaseMutex() }
    if ($hasStartup) { $startup.ReleaseMutex() }
    $instance.Dispose()
    $startup.Dispose()
}
