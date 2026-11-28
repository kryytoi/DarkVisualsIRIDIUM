param([switch]$SettingsOnly)

Add-Type -AssemblyName System.Drawing
$assetRoot = Join-Path $PSScriptRoot '..\src\main\resources\assets\darkiridium\textures\gui'
New-Item -ItemType Directory -Force -Path "$assetRoot\icons", "$assetRoot\sprites" | Out-Null

function New-Canvas {
    $script:bitmap = [System.Drawing.Bitmap]::new(128, 128)
    $script:graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.ScaleTransform(4, 4)
    $script:pen = [System.Drawing.Pen]::new([System.Drawing.Color]::White, 1.5)
    $pen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
}

function Save-Canvas([string]$path) {
    $bitmap.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $graphics.Dispose()
    $pen.Dispose()
    $bitmap.Dispose()
}

function Line($x1, $y1, $x2, $y2) {
    $graphics.DrawLine($pen, [single]$x1, [single]$y1, [single]$x2, [single]$y2)
}

$icons = if ($SettingsOnly) { @('settings') } else { @('world', 'servers', 'account', 'settings', 'quit', 'add', 'back', 'delete', 'check', 'left', 'right') }
foreach ($icon in $icons) {
    New-Canvas
    switch ($icon) {
        'world' {
            $graphics.DrawEllipse($pen, 6, 6, 20, 20)
            $graphics.DrawEllipse($pen, 11, 6, 10, 20)
            Line 6 16 26 16
            $graphics.DrawArc($pen, 6, 10, 20, 7, 0, 180)
        }
        'servers' {
            $graphics.DrawRectangle($pen, 6, 6, 20, 8)
            $graphics.DrawRectangle($pen, 6, 18, 20, 8)
            Line 10 10 10.2 10
            Line 10 22 10.2 22
            Line 17 10 22 10
            Line 17 22 22 22
        }
        'account' {
            $graphics.DrawEllipse($pen, 11, 5, 10, 10)
            $graphics.DrawArc($pen, 6, 18, 20, 16, 180, 180)
            Line 6 26 26 26
        }
        'settings' {
            $points = [System.Drawing.PointF[]]::new(72)
            for ($i = 0; $i -lt $points.Length; $i++) {
                $angle = $i * 2 * [Math]::PI / $points.Length
                $radius = 9 + 1.25 * [Math]::Cos(6 * $angle)
                $points[$i] = [System.Drawing.PointF]::new(
                    16 + $radius * [Math]::Cos($angle),
                    16 + $radius * [Math]::Sin($angle))
            }
            $graphics.DrawClosedCurve($pen, $points, 0.5, [System.Drawing.Drawing2D.FillMode]::Alternate)
            $graphics.DrawEllipse($pen, 12.5, 12.5, 7, 7)
        }
        'quit' {
            Line 15 6 6 6
            Line 6 6 6 26
            Line 6 26 15 26
            Line 13 16 27 16
            Line 22 11 27 16
            Line 22 21 27 16
        }
        'add' { Line 16 7 16 25; Line 7 16 25 16 }
        'back' { Line 7 16 25 16; Line 7 16 15 8; Line 7 16 15 24 }
        'delete' {
            Line 6 9 26 9
            Line 12 5 20 5
            Line 9 9 11 26
            Line 11 26 21 26
            Line 21 26 23 9
            Line 14 13 14 22
            Line 18 13 18 22
        }
        'check' { Line 7 17 13 23; Line 13 23 25 9 }
        'left' { Line 20 8 12 16; Line 12 16 20 24 }
        'right' { Line 12 8 20 16; Line 20 16 12 24 }
    }
    Save-Canvas "$assetRoot\icons\$icon.png"
}

if ($SettingsOnly) { return }

foreach ($name in @('surface', 'outline')) {
    New-Canvas
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    $inset = 0.5
    $diameter = 16
    $path.AddArc($inset, $inset, $diameter, $diameter, 180, 90)
    $path.AddArc(31.5 - $diameter, $inset, $diameter, $diameter, 270, 90)
    $path.AddArc(31.5 - $diameter, 31.5 - $diameter, $diameter, $diameter, 0, 90)
    $path.AddArc($inset, 31.5 - $diameter, $diameter, $diameter, 90, 90)
    $path.CloseFigure()
    if ($name -eq 'surface') { $graphics.FillPath([System.Drawing.Brushes]::White, $path) }
    else { $pen.Width = 0.8; $graphics.DrawPath($pen, $path) }
    Save-Canvas "$assetRoot\sprites\$name.png"
    $path.Dispose()
    '{"gui":{"scaling":{"type":"nine_slice","width":32,"height":32,"border":8}}}' | Set-Content -Encoding utf8 "$assetRoot\sprites\$name.png.mcmeta"
}
