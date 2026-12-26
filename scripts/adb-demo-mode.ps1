param(
    [Parameter(Mandatory = $true, Position = 0)]
    [ValidateSet("on", "off")]
    [string]$Mode
)

$ErrorActionPreference = "Stop"

if ($Mode -eq "on") {
    Write-Host "Enabling Android SystemUI Demo Mode (fixed clock 09:00, full battery, clean status bar)..."
    & adb shell settings put global sysui_demo_allowed 1 | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command enter | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900 | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype lte -e level 4 -e nosim false | Out-Null
    & adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false | Out-Null
    Write-Host "Demo Mode enabled. Note: Some MIUI/HyperOS/ColorOS builds require Developer Options -> System UI demo mode."
} else {
    Write-Host "Disabling Android SystemUI Demo Mode..."
    & adb shell am broadcast -a com.android.systemui.demo -e command exit | Out-Null
    & adb shell settings put global sysui_demo_allowed 0 | Out-Null
    Write-Host "Normal status bar restored."
}
