param(
    [Parameter(Position = 0)]
    [ValidateSet("emulator", "phone-lockito", "reset-mock")]
    [string]$Mode = "emulator"
)

$ErrorActionPreference = "Stop"

# Debug/staging helper ONLY. Production release builds contain zero demo or mock code.
# Always label captures produced with this helper as "Simulated route".

switch ($Mode) {
    "emulator" {
        Write-Host "Feeding SIMULATED ROUTE via emulator console (adb emu geo fix): Farmgate -> Shahbagh, Dhaka..."
        Write-Host "First arm Shahbagh (23.7389, 90.3958) with 500 m radius inside the app."
        Read-Host "Press Enter once armed and screen is locked/ready"
        $waypoints = @(
            @{ Lat = "23.7561"; Lng = "90.3872" },
            @{ Lat = "23.7524"; Lng = "90.3886" },
            @{ Lat = "23.7481"; Lng = "90.3902" },
            @{ Lat = "23.7450"; Lng = "90.3910" },
            @{ Lat = "23.7418"; Lng = "90.3936" },
            @{ Lat = "23.7395"; Lng = "90.3955" },
            @{ Lat = "23.7390"; Lng = "90.3958" },
            @{ Lat = "23.7389"; Lng = "90.3958" }
        )
        foreach ($pt in $waypoints) {
            Write-Host "Simulated GPS -> lat=$($pt.Lat) lng=$($pt.Lng)"
            & adb emu geo fix $pt.Lng $pt.Lat
            Start-Sleep -Seconds 2
        }
        Write-Host "Simulated route completed."
    }
    "phone-lockito" {
        Write-Host "Physical phone staging via Lockito / Fake GPS Route (zero production code change):"
        Write-Host "1. Select Lockito (or Fake GPS Route) under Developer Options -> Select mock location app."
        Write-Host "2. Record or draw a simulated Dhaka route (e.g., Mohakhali -> detour -> Farmgate)."
        Write-Host "3. Remember to reset 'Select mock location app' to Nothing and run 'reset-mock' before real trips."
        & adb shell appops set com.destinationalarm.app android:mock_location allow
    }
    "reset-mock" {
        & adb shell appops set com.destinationalarm.app android:mock_location default
        Write-Host "Reset android:mock_location back to default."
    }
}
