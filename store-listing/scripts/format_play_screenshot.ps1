<#
.SYNOPSIS
Converts an input screenshot PNG to a Google Play Console-compliant 24-bit RGB PNG (no alpha)
with exact target pixel dimensions using high-quality center-crop scaling (zero borders).
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [string]$InputPath,

    [Parameter(Mandatory = $true)]
    [string]$OutputPath,

    [Parameter(Mandatory = $true)]
    [ValidateRange(1, 16384)]
    [int]$Width,

    [Parameter(Mandatory = $true)]
    [ValidateRange(1, 16384)]
    [int]$Height,

    [double]$VerticalAlignment = 0.5,

    [ValidateRange(1, 64)]
    [int]$MaxSizeMB = 8
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

if (-not (Test-Path -LiteralPath $InputPath)) {
    throw "Input file not found: $InputPath"
}

Add-Type -AssemblyName System.Drawing

$resolvedInput = (Resolve-Path -LiteralPath $InputPath).Path
$resolvedOutput = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputPath)

$outDir = Split-Path -Parent $resolvedOutput
if ($outDir -and -not (Test-Path -LiteralPath $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}

# Read bytes into memory so the source file is never locked (enables safe in-place overwrites)
$inputBytes = [System.IO.File]::ReadAllBytes($resolvedInput)
$ms = New-Object System.IO.MemoryStream(, $inputBytes)
$src = [System.Drawing.Image]::FromStream($ms)
try {
    $srcRatio = $src.Width / [double]$src.Height
    $dstRatio = $Width / [double]$Height

    if ([Math]::Abs($srcRatio - $dstRatio) -lt 0.002) {
        $cropX = 0
        $cropY = 0
        $cropW = $src.Width
        $cropH = $src.Height
    } elseif ($srcRatio -gt $dstRatio) {
        $cropH = $src.Height
        $cropW = [int][Math]::Round($src.Height * $dstRatio)
        $cropX = [int][Math]::Floor(($src.Width - $cropW) / 2.0)
        $cropY = 0
    } else {
        $cropW = $src.Width
        $cropH = [int][Math]::Round($src.Width / $dstRatio)
        $cropX = 0
        $clampedAlign = [Math]::Max(0.0, [Math]::Min(1.0, $VerticalAlignment))
        $cropY = [int][Math]::Floor(($src.Height - $cropH) * $clampedAlign)
    }

    $dst = New-Object System.Drawing.Bitmap($Width, $Height, [System.Drawing.Imaging.PixelFormat]::Format24bppRgb)
    try {
        $gfx = [System.Drawing.Graphics]::FromImage($dst)
        try {
            $gfx.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
            $gfx.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
            $gfx.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
            $gfx.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
            $gfx.Clear([System.Drawing.Color]::Black)

            $dstRect = New-Object System.Drawing.Rectangle(0, 0, $Width, $Height)
            $srcRect = New-Object System.Drawing.Rectangle($cropX, $cropY, $cropW, $cropH)
            $gfx.DrawImage($src, $dstRect, $srcRect, [System.Drawing.GraphicsUnit]::Pixel)
        } finally {
            $gfx.Dispose()
        }
        $dst.Save($resolvedOutput, [System.Drawing.Imaging.ImageFormat]::Png)
    } finally {
        $dst.Dispose()
    }
} finally {
    $src.Dispose()
    $ms.Dispose()
}

$outInfo = Get-Item -LiteralPath $resolvedOutput
$verify = [System.Drawing.Image]::FromFile($outInfo.FullName)
try {
    $sizeKb = [Math]::Round($outInfo.Length / 1024.0, 1)
    if ($verify.Width -ne $Width -or $verify.Height -ne $Height -or $verify.PixelFormat -ne [System.Drawing.Imaging.PixelFormat]::Format24bppRgb) {
        throw "Verification failed for $resolvedOutput ($($verify.Width)x$($verify.Height), $($verify.PixelFormat))"
    }
    if ($outInfo.Length -gt ($MaxSizeMB * 1MB)) {
        throw "File exceeds Play Store $MaxSizeMB MB limit: $resolvedOutput ($sizeKb KB)"
    }
    Write-Output "OK: $($outInfo.Name) -> $($verify.Width)x$($verify.Height) $($verify.PixelFormat) ($sizeKb KB)"
} finally {
    $verify.Dispose()
}
