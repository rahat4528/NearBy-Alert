param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$InputVideo,
    [Parameter(Position = 1)]
    [string]$OutDir = "docs/images"
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
    Write-Error "ffmpeg is required on PATH."
    exit 1
}
if (-not (Test-Path -LiteralPath $InputVideo -PathType Leaf)) {
    Write-Error "Input video not found: $InputVideo"
    exit 1
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$outGif = Join-Path $OutDir "demo.gif"
$outMp4 = Join-Path $OutDir "demo-promo.mp4"
$palette = [System.IO.Path]::ChangeExtension([System.IO.Path]::GetTempFileName(), ".png")

try {
    & ffmpeg -y -i $InputVideo -vf "fps=12,scale=480:-1:flags=lanczos,palettegen=stats_mode=diff" $palette
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    & ffmpeg -y -i $InputVideo -i $palette -lavfi "fps=12,scale=480:-1:flags=lanczos[x];[x][1:v]paletteuse=dither=bayer:bayer_scale=3" $outGif
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    & ffmpeg -y -i $InputVideo -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p -vf "scale='min(1080,iw)':-2" -c:a aac -b:a 128k -movflags +faststart $outMp4
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Remove-Item -Force -ErrorAction SilentlyContinue $palette
}

$gifSize = (Get-Item $outGif).Length
$mp4Size = (Get-Item $outMp4).Length
Write-Host ""
Write-Host "Outputs:"
Write-Host "  GIF: $outGif ($([math]::Round($gifSize / 1MB, 2)) MB)"
Write-Host "  MP4: $outMp4 ($([math]::Round($mp4Size / 1MB, 2)) MB)"
if ($gifSize -gt 10485760) {
    Write-Warning "GIF exceeds 10 MB! Trim clip duration or reduce width/fps so README loads cleanly on GitHub."
}
