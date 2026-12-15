#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <input-video.mp4> [out-dir]" >&2
  exit 1
fi

INPUT="$1"
OUT_DIR="${2:-docs/images}"
mkdir -p "$OUT_DIR"

if ! command -v ffmpeg >/dev/null 2>&1; then
  echo "ERROR: ffmpeg is required on PATH." >&2
  exit 1
fi
if [ ! -f "$INPUT" ]; then
  echo "ERROR: Input video not found: $INPUT" >&2
  exit 1
fi

OUT_GIF="${OUT_DIR}/demo.gif"
OUT_MP4="${OUT_DIR}/demo-promo.mp4"
PALETTE_PNG="$(mktemp /tmp/nearby_palette.XXXXXX.png)"
trap 'rm -f "$PALETTE_PNG"' EXIT

# 2-pass high-quality GIF capped at 480px width and 12 fps for compact README embedding (< 10 MB GitHub comfort cap)
ffmpeg -y -i "$INPUT" -vf "fps=12,scale=480:-1:flags=lanczos,palettegen=stats_mode=diff" "$PALETTE_PNG"
ffmpeg -y -i "$INPUT" -i "$PALETTE_PNG" -lavfi "fps=12,scale=480:-1:flags=lanczos[x];[x][1:v]paletteuse=dither=bayer:bayer_scale=3" "$OUT_GIF"

# Compressed shareable H.264/AAC MP4 (preserves audio if captured by built-in screen recorder or second phone; silent if adb screenrecord)
ffmpeg -y -i "$INPUT" -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p -vf "scale='min(1080,iw)':-2" -c:a aac -b:a 128k -movflags +faststart "$OUT_MP4"

GIF_BYTES="$(wc -c < "$OUT_GIF")"
MP4_BYTES="$(wc -c < "$OUT_MP4")"
echo ""
echo "Outputs:"
echo "  GIF: $OUT_GIF ($((GIF_BYTES / 1024)) KB)"
echo "  MP4: $OUT_MP4 ($((MP4_BYTES / 1024)) KB)"
if [ "$GIF_BYTES" -gt 10485760 ]; then
  echo "WARNING: GIF exceeds 10 MB ($((GIF_BYTES / 1048576)) MB). Trim input clip duration (`-ss` / `-t`) or reduce fps/width before committing to GitHub." >&2
fi
