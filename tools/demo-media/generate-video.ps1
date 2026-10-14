$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$version = 'N-111584-ga4e616824b-20230722'
$banner = (& ffmpeg -version | Select-Object -First 1)
if (-not $banner.StartsWith("ffmpeg version $version ")) { throw 'Use the pinned FFmpeg build from Cargo.toml.' }
$landscape = Join-Path $PSScriptRoot 'fixtures/landscape.mp4'
$portrait = Join-Path $PSScriptRoot 'fixtures/portrait.webm'
& ffmpeg -v error -y -f lavfi -i 'testsrc2=size=320x180:rate=10:duration=2' -f lavfi -i 'sine=frequency=440:sample_rate=44100:duration=1.8' -c:v libx264 -threads 1 -preset veryslow -crf 30 -pix_fmt yuv420p -c:a aac -b:a 32k -map_metadata -1 -metadata creation_time=2026-10-03T10:11:12Z -fflags +bitexact -flags:v +bitexact -flags:a +bitexact -movflags +faststart $landscape
if ($LASTEXITCODE -ne 0) { throw 'MP4 generation failed.' }
& ffmpeg -v error -y -f lavfi -i 'testsrc2=size=180x320:rate=10:duration=1' -c:v libvpx-vp9 -threads 1 -crf 40 -b:v 0 -an -map_metadata -1 -fflags +bitexact -flags:v +bitexact $portrait
if ($LASTEXITCODE -ne 0) { throw 'WebM generation failed.' }
