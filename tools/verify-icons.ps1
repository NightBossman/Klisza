param([string]$Executable = 'target/release/ciemnia.exe')

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$repoRoot = Split-Path -Parent $PSScriptRoot
Add-Type @'
using System;
using System.Runtime.InteropServices;
public static class IconResources {
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
    public static extern IntPtr LoadLibraryEx(string file, IntPtr reserved, uint flags);
    [DllImport("kernel32.dll", SetLastError = true)]
    public static extern IntPtr FindResource(IntPtr module, IntPtr name, IntPtr type);
    [DllImport("kernel32.dll", SetLastError = true)]
    public static extern IntPtr LoadResource(IntPtr module, IntPtr resource);
    [DllImport("kernel32.dll")]
    public static extern IntPtr LockResource(IntPtr resource);
    [DllImport("kernel32.dll")]
    public static extern uint SizeofResource(IntPtr module, IntPtr resource);
    [DllImport("kernel32.dll")]
    public static extern bool FreeLibrary(IntPtr module);
    public static byte[] Read(IntPtr module, int type, int id) {
        var resource = FindResource(module, (IntPtr)id, (IntPtr)type);
        if (resource == IntPtr.Zero) throw new Exception("Missing icon resource");
        var bytes = new byte[SizeofResource(module, resource)];
        Marshal.Copy(LockResource(LoadResource(module, resource)), bytes, 0, bytes.Length);
        return bytes;
    }
}
'@
$exe = (Resolve-Path (Join-Path $repoRoot $Executable)).Path
$module = [IconResources]::LoadLibraryEx($exe, [IntPtr]::Zero, 2)
if ($module -eq [IntPtr]::Zero) { throw 'Cannot open PE resources.' }
try {
    $group = [IconResources]::Read($module, 14, 1)
    $ico = [IO.File]::ReadAllBytes((Join-Path $repoRoot 'desktop/ciemnia/resources/ciemnia.ico'))
    $sizes = @(16, 20, 24, 32, 48, 64, 256)
    if ([BitConverter]::ToUInt16($group, 4) -ne $sizes.Count) { throw 'Wrong embedded icon count.' }
    for ($index = 0; $index -lt $sizes.Count; $index++) {
        $position = 6 + $index * 14
        $size = if ($group[$position] -eq 0) { 256 } else { [int]$group[$position] }
        if ($size -ne $sizes[$index]) { throw 'Wrong embedded icon dimensions.' }
        $id = [BitConverter]::ToUInt16($group, $position + 12)
        $image = [IconResources]::Read($module, 3, $id)
        $length = [BitConverter]::ToUInt32($ico, 6 + $index * 16 + 8)
        $offset = [BitConverter]::ToUInt32($ico, 6 + $index * 16 + 12)
        $expected = [byte[]]::new($length)
        [Array]::Copy($ico, $offset, $expected, 0, $length)
        if ([Convert]::ToBase64String($image) -ne [Convert]::ToBase64String($expected)) {
            throw 'Embedded icon differs from the generator output.'
        }
    }
    Write-Output 'PASS: all seven generated icon frames are embedded in Ciemnia.'
} finally {
    [void][IconResources]::FreeLibrary($module)
}
