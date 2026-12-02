param(
    [string]$Source = "D:\A-androidkaifa\application\projects\snaptask_defense_redesign_20261124\images\AI生成代办.png",
    [string]$OutputDir = "D:\A-androidkaifa\application\projects\snaptask_defense_redesign_20261124\images"
)

Add-Type -AssemblyName System.Drawing

$sourcePath = [System.IO.Path]::GetFullPath($Source)
$outputPath = [System.IO.Path]::GetFullPath($OutputDir)
if (-not (Test-Path -LiteralPath $sourcePath)) {
    throw "Source image not found: $sourcePath"
}
if (-not (Test-Path -LiteralPath $outputPath)) {
    New-Item -ItemType Directory -Path $outputPath | Out-Null
}

$regions = [ordered]@{
    "p06_01_header.png"   = [System.Drawing.Rectangle]::new(98, 248, 660, 148)
    "p06_02_summary.png"  = [System.Drawing.Rectangle]::new(132, 395, 592, 238)
    "p06_03_overview.png" = [System.Drawing.Rectangle]::new(134, 662, 590, 288)
    "p06_04_time.png"     = [System.Drawing.Rectangle]::new(134, 964, 590, 148)
    "p06_05_place.png"    = [System.Drawing.Rectangle]::new(134, 1127, 590, 148)
    "p06_06_plan.png"     = [System.Drawing.Rectangle]::new(134, 1290, 590, 184)
    "p06_07_actions.png"  = [System.Drawing.Rectangle]::new(134, 1474, 590, 180)
}

$bitmap = [System.Drawing.Bitmap]::FromFile($sourcePath)
try {
    foreach ($entry in $regions.GetEnumerator()) {
        $rect = $entry.Value
        if ($rect.Right -gt $bitmap.Width -or $rect.Bottom -gt $bitmap.Height) {
            throw "Crop $($entry.Key) exceeds source bounds."
        }
        $crop = $bitmap.Clone($rect, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
        try {
            $target = Join-Path $outputPath $entry.Key
            $crop.Save($target, [System.Drawing.Imaging.ImageFormat]::Png)
            Write-Output "[OK] $target ($($rect.Width)x$($rect.Height))"
        }
        finally {
            $crop.Dispose()
        }
    }
}
finally {
    $bitmap.Dispose()
}
