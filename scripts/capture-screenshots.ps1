param(
    [Parameter(Position = 0)]
    [string]$OutDir = "docs/images",
    [Parameter(Position = 1)]
    [string]$SingleName = ""
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$Screens = @(
    @{ Slug = "01-home"; Desc = "Home Screen (Set Destination + Favorites + 3-Step Card)" },
    @{ Slug = "02-pick-destination"; Desc = "Destination Picker (Map + Search / Drop Pin)" },
    @{ Slug = "03-radius"; Desc = "Radius Picker Sheet (Distance Circle + Presets)" },
    @{ Slug = "04-tracking"; Desc = "Active Tracking Screen (Live Map + Distance + Status)" },
    @{ Slug = "05-lock-screen-alarm"; Desc = "Lock-Screen Wake-Up Alarm (AlarmActivity)" },
    @{ Slug = "06-ready-check"; Desc = "Phone Setup / Permissions / OEM Keep-It-Working Checklist" },
    @{ Slug = "07-settings-bangla"; Desc = "Settings Screen in Bangla + Voice Announcements" },
    @{ Slug = "08-dark-mode"; Desc = "Dark Mode View (Night Bus Readability)" }
)

function Invoke-CapturePng {
    param([string]$Slug)
    $outPath = Join-Path $OutDir "${Slug}.png"
    $psi = New-Object System.Diagnostics.ProcessStartInfo
    $psi.FileName = "adb"
    $psi.Arguments = "exec-out screencap -p"
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true

    $proc = [System.Diagnostics.Process]::Start($psi)
    $ms = New-Object System.IO.MemoryStream
    $proc.StandardOutput.BaseStream.CopyTo($ms)
    $err = $proc.StandardError.ReadToEnd()
    $proc.WaitForExit()
    $bytes = $ms.ToArray()
    $ms.Dispose()

    if ($proc.ExitCode -ne 0 -or $bytes.Length -lt 8) {
        Write-Error "adb screencap failed ($err)"
        exit 1
    }
    if ($bytes[0] -ne 0x89 -or $bytes[1] -ne 0x50 -or $bytes[2] -ne 0x4E -or $bytes[3] -ne 0x47) {
        Write-Error "Captured bytes are not a valid PNG header."
        exit 1
    }
    [System.IO.File]::WriteAllBytes($outPath, $bytes)
    Write-Host "Saved: $outPath ($($bytes.Length) bytes)"
}

if ($SingleName) {
    Invoke-CapturePng -Slug $SingleName
    exit 0
}

Write-Host "Interactive real-device screenshot capture -> $OutDir/"
Write-Host "Tip: Run '.\scripts\adb-demo-mode.ps1 on' first if you want a clean status bar."
Write-Host ""

foreach ($item in $Screens) {
    $reply = Read-Host "Navigate phone to [$($item.Desc)], then press Enter for '$($item.Slug).png' (or 's' to skip)"
    if ($reply -eq "s" -or $reply -eq "S") {
        Write-Host "Skipped $($item.Slug)."
        continue
    }
    Invoke-CapturePng -Slug $item.Slug
}

Write-Host ""
Write-Host "Done. Remember to run '.\scripts\adb-demo-mode.ps1 off' when finished."
