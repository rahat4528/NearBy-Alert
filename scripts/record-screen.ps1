param(
    [Parameter(Position = 0)]
    [int]$SecondsLimit = 90,
    [Parameter(Position = 1)]
    [string]$OutMp4 = "raw-capture.mp4"
)

$ErrorActionPreference = "Stop"
if ($SecondsLimit -gt 180 -or $SecondsLimit -lt 1) {
    Write-Error "adb screenrecord accepts 1..180 seconds (3-minute Android hard limit)."
    exit 1
}

$deviceTmp = "/sdcard/nearby_capture.mp4"

Write-Host "========================================================================"
Write-Host "Recording up to ${SecondsLimit}s via adb shell screenrecord -> $OutMp4"
Write-Host "IMPORTANT:"
Write-Host "  1. adb shell screenrecord enforces a strict 3-minute (180s) hard limit."
Write-Host "  2. adb shell screenrecord captures VIDEO ONLY (NO alarm sound)."
Write-Host "     To record real alarm audio + Bangla voice, use the phone's built-in"
Write-Host "     Screen Recorder (Media sounds / Mic) or film with a second phone."
Write-Host "Press Ctrl+C when finished to stop early and pull the recording."
Write-Host "========================================================================"

try {
    & adb shell screenrecord --bit-rate 8000000 --time-limit $SecondsLimit $deviceTmp
} finally {
    Start-Sleep -Seconds 2
    & adb pull $deviceTmp $OutMp4
    & adb shell rm -f $deviceTmp | Out-Null
}

Write-Host "Saved raw video (video-only): $OutMp4"
