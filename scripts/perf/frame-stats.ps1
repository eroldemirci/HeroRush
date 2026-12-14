<#
.SYNOPSIS
  On-device frame-time report for HeroRush (see README.md, "Performance").
.EXAMPLE
  .\scripts\perf\frame-stats.ps1 -Seconds 30
  .\scripts\perf\frame-stats.ps1 -Seconds 20 -BuildType debug -NoInstall
#>
param(
    [int]$Seconds = 30,
    [ValidateSet("benchmark", "debug", "release")] [string]$BuildType = "benchmark",
    [switch]$NoInstall
)

$ErrorActionPreference = "Stop"
$root = Resolve-Path (Join-Path $PSScriptRoot "..\..")
$adb = Join-Path $env:LOCALAPPDATA "Android\Sdk\platform-tools\adb.exe"
$pkg = "com.herorush.game"

$devices = & $adb devices | Select-String "\tdevice$"
if (-not $devices) { throw "No device/emulator connected (adb devices)." }

if (-not $NoInstall) {
    $apk = Join-Path $root "app\build\outputs\apk\$BuildType\app-$BuildType.apk"
    if (-not (Test-Path $apk)) { throw "APK not found: $apk. Build it first: .\gradlew.bat :app:assemble$((Get-Culture).TextInfo.ToTitleCase($BuildType))" }
    & $adb install -r $apk | Out-Null
}

& $adb shell am start -n "$pkg/.MainActivity" | Out-Null
Start-Sleep -Seconds 2
& $adb shell dumpsys gfxinfo $pkg reset | Out-Null
& $adb logcat -c
Write-Host "Recording for $Seconds s - play now (start a stage, drag the hero, reach a busy wave)..."
Start-Sleep -Seconds $Seconds

$gfx = & $adb shell dumpsys gfxinfo $pkg
$perf = & $adb logcat -d -s HeroRushPerf:I

$summary = $gfx | Select-String -Pattern "Total frames rendered|Janky frames|50th percentile|90th percentile|95th percentile|99th percentile|Number Missed Vsync|Number Slow UI thread|Number Frame deadline missed"
$outDir = Join-Path $root "perf-reports"
New-Item -ItemType Directory -Force $outDir | Out-Null
$file = Join-Path $outDir ("{0:yyyyMMdd-HHmmss}-{1}.txt" -f (Get-Date), $BuildType)
@("== gfxinfo summary ==") + ($summary | ForEach-Object { $_.Line.Trim() }) + @("", "== HeroRushPerf ==") + $perf + @("", "== raw gfxinfo ==") + $gfx |
    Set-Content -Encoding utf8 $file

Write-Host ""
$summary | ForEach-Object { Write-Host $_.Line.Trim() }
Write-Host ""
$perf | Select-Object -Last 5 | ForEach-Object { Write-Host $_ }
Write-Host "`nSaved: $file"
