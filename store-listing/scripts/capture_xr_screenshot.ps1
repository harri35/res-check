<#
.SYNOPSIS
Captures a screenshot from a running Android XR Headset Emulator (or physical XR headset) via adb
and formats it as a Google Play Console-compliant 16:9 (1920x1080 or 3840x2160) 24-bit RGB PNG with zero borders.

.EXAMPLE
.\store-listing\scripts\capture_xr_screenshot.ps1 -Name 01_xr_home_space_overview
.\store-listing\scripts\capture_xr_screenshot.ps1 -Name 02_xr_full_space_overview -VerticalAlignment 0.34
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$Name,

    [ValidateRange(720, 7680)]
    [int]$Width = 1920,

    [ValidateRange(720, 7680)]
    [int]$Height = 1080,

    [string]$Serial = '',

    [double]$VerticalAlignment = 0.5
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$adbCmd = Get-Command adb -ErrorAction SilentlyContinue
$adbPath = if ($adbCmd) {
    $adbCmd.Source
} else {
    $sdkAdb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
    if (Test-Path -LiteralPath $sdkAdb) { $sdkAdb } else { throw 'adb not found in PATH or %LOCALAPPDATA%\Android\Sdk\platform-tools' }
}

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$storeDir = Split-Path -Parent $scriptDir
$cleanName = if ($Name.EndsWith('.png', [System.StringComparison]::OrdinalIgnoreCase)) { $Name } else { "$Name.png" }
$outputPath = Join-Path $storeDir "screenshots\xr\$cleanName"
$tempRaw = Join-Path ([System.IO.Path]::GetTempPath()) "rescheck_xr_raw_$([Guid]::NewGuid().ToString('N')).png"

# Auto-detect active emulator/device if Serial not explicitly provided
if ([string]::IsNullOrWhiteSpace($Serial)) {
    $adbDevicesOut = & $adbPath devices
    if ($LASTEXITCODE -ne 0) {
        throw "adb devices failed with exit code $LASTEXITCODE"
    }
    $deviceLines = $adbDevicesOut | Select-Object -Skip 1 | Where-Object { $_ -match '\sdevice$' }
    $devices = @($deviceLines | ForEach-Object { ($_ -split '\s+')[0] })
    if ($devices.Count -eq 0) {
        throw 'No connected Android device or emulator found. Start the Android XR Headset Emulator first.'
    }
    $emuDevice = $devices | Where-Object { $_ -like 'emulator-*' } | Select-Object -First 1
    $Serial = if ($emuDevice) { $emuDevice } else { $devices[0] }
}

try {
    if ($Serial -like 'emulator-*') {
        # On Android XR Emulators, SurfaceFlinger screencap can hang; `adb emu screenrecord screenshot`
        # captures the live 3D XR compositor viewport (spatial panels, orbiters, passthrough/skybox) instantly.
        & $adbPath -s $Serial emu screenrecord screenshot $tempRaw | Out-Null
        if ($LASTEXITCODE -ne 0) {
            throw "adb emu screenrecord screenshot failed on $Serial with exit code $LASTEXITCODE"
        }
    } else {
        $remoteTmp = "/data/local/tmp/rescheck_xr_raw_$([Guid]::NewGuid().ToString('N')).png"
        try {
            & $adbPath -s $Serial shell screencap -p $remoteTmp
            if ($LASTEXITCODE -ne 0) {
                throw "adb shell screencap failed on $Serial with exit code $LASTEXITCODE"
            }
            & $adbPath -s $Serial pull $remoteTmp $tempRaw | Out-Null
            if ($LASTEXITCODE -ne 0) {
                throw "adb pull failed on $Serial with exit code $LASTEXITCODE"
            }
        } finally {
            & $adbPath -s $Serial shell rm -f $remoteTmp 2>$null | Out-Null
        }
    }

    if (-not (Test-Path -LiteralPath $tempRaw) -or (Get-Item -LiteralPath $tempRaw).Length -lt 1024) {
        throw "Captured PNG appears empty. Make sure the Android XR device/emulator ($Serial) is running and unlocked."
    }

    & (Join-Path $scriptDir 'format_play_screenshot.ps1') `
        -InputPath $tempRaw `
        -OutputPath $outputPath `
        -Width $Width `
        -Height $Height `
        -VerticalAlignment $VerticalAlignment `
        -MaxSizeMB 15
} finally {
    if (Test-Path -LiteralPath $tempRaw) {
        Remove-Item -LiteralPath $tempRaw -Force -ErrorAction SilentlyContinue
    }
}
