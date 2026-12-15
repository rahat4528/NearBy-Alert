param(
    [Parameter(Position = 0)]
    [string]$Tag = "",
    [switch]$AllowDirty
)

$ErrorActionPreference = "Stop"

function Fail-Gate {
    param([string]$Reason)
    Write-Host ""
    Write-Host "PRE-RELEASE GATE FAILED: $Reason" -ForegroundColor Red
    Write-Host "REFUSING TO TAG." -ForegroundColor Red
    exit 1
}

Write-Host "=== NearBy Alert Pre-Release Gate (Windows) ==="

# 1. Clean working tree check
if (-not $AllowDirty) {
    $dirty = git status --porcelain
    if ($LASTEXITCODE -ne 0) { Fail-Gate "git status failed." }
    if (-not [string]::IsNullOrWhiteSpace(($dirty -join "`n"))) {
        Fail-Gate "Working tree has uncommitted changes. Commit or stash before releasing (or pass -AllowDirty for dry runs)."
    }
}
Write-Host "[1/7] Git working tree: CLEAN"

# 2. Extract and validate versionCode / versionName across :app and :wear
$appGradle = Get-Content -Raw "app/build.gradle.kts"
$wearGradle = Get-Content -Raw "wear/build.gradle.kts"

$appVcMatch = [regex]::Match($appGradle, 'versionCode\s*=\s*(\d+)')
$appVnMatch = [regex]::Match($appGradle, 'versionName\s*=\s*"([^"]+)"')
$wearVcMatch = [regex]::Match($wearGradle, 'versionCode\s*=\s*(\d+)')
$wearVnMatch = [regex]::Match($wearGradle, 'versionName\s*=\s*"([^"]+)"')

if (-not $appVcMatch.Success -or -not $appVnMatch.Success) { Fail-Gate "Could not parse versionCode/versionName from app/build.gradle.kts." }
if (-not $wearVcMatch.Success -or -not $wearVnMatch.Success) { Fail-Gate "Could not parse versionCode/versionName from wear/build.gradle.kts." }

$appVc = [int]$appVcMatch.Groups[1].Value
$appVn = $appVnMatch.Groups[1].Value
$wearVc = [int]$wearVcMatch.Groups[1].Value
$wearVn = $wearVnMatch.Groups[1].Value

if ($appVc -lt 1) { Fail-Gate "versionCode ($appVc) must be >= 1." }
if ($appVc -ne $wearVc) { Fail-Gate ":app versionCode ($appVc) != :wear versionCode ($wearVc)." }
if ($appVn -ne $wearVn) { Fail-Gate ":app versionName ($appVn) != :wear versionName ($wearVn)." }
if ($appVn -notmatch '^\d+\.\d+\.\d+(-[0-9A-Za-z.-]+)?$') { Fail-Gate "versionName '$appVn' is not valid SemVer." }

if (-not [string]::IsNullOrWhiteSpace($Tag)) {
    $expectedVn = $Tag -replace '^v', ''
    if ($expectedVn -ne $appVn) {
        Fail-Gate "Requested tag '$Tag' does not match Gradle versionName '$appVn'."
    }
    if (($Tag -notmatch '-(rc|alpha|beta)') -and ($appVn -match '-(rc|alpha|beta)')) {
        Fail-Gate "Refusing stable tag '$Tag' while versionName '$appVn' still has pre-release suffix."
    }
}

$changelog = Get-Content -Raw "CHANGELOG.md"
if ($changelog -notmatch "(?m)^## \[$([regex]::Escape($appVn))\]") {
    Fail-Gate "CHANGELOG.md is missing section '## [$appVn]'."
}
Write-Host "[2/7] Versions valid (:app & :wear match): versionCode=$appVc, versionName=$appVn, CHANGELOG section present"

# 3. Secret hygiene & keystore availability
foreach ($secretFile in @("keystore.properties", "local.properties")) {
    $trackedSecret = git ls-files -- $secretFile
    if ($trackedSecret) {
        Fail-Gate "Sensitive file '$secretFile' is tracked in Git!"
    }
}
$trackedKeys = git ls-files | Where-Object { $_ -match '\.(jks|keystore)$' }
if ($trackedKeys) {
    Fail-Gate "A keystore file is tracked in Git: $trackedKeys"
}
$badWavs = Get-ChildItem -Path "app/src/main", "app/src/release" -Recurse -Filter "voice_*.wav" -ErrorAction SilentlyContinue
if ($badWavs) {
    Fail-Gate "Placeholder voice_*.wav files found in main/release source sets."
}
if (-not (Test-Path -LiteralPath "keystore.properties" -PathType Leaf)) {
    Fail-Gate "keystore.properties not found in repo root. Create it from keystore.properties.example."
}
Write-Host "[3/7] Secret hygiene & audio purity: OK"

# 4. Style, Android Lint, JVM Unit Tests & Python report tests
Write-Host "[4/7] Running ktlintCheck, lintDebug, unit tests, and Python report checks..."
& .\gradlew.bat ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest --no-daemon
if ($LASTEXITCODE -ne 0) { Fail-Gate "Gradle lint or unit tests failed." }

$venvPy = ".venv\Scripts\python.exe"
if (Test-Path -LiteralPath $venvPy -PathType Leaf) {
    & $venvPy -m unittest discover -s tools -p "test_*.py" -v
    if ($LASTEXITCODE -ne 0) { Fail-Gate "Python report tool tests failed." }
} else {
    Write-Host "Note: .venv not found; skipping local Python report check (CI verifies tools/test_report.py)."
}

# 5. Build signed release APK & AAB (R8 minified, fail if unsigned)
Write-Host "[5/7] Building signed release APK & AAB (REQUIRE_RELEASE_SIGNING=true)..."
& .\gradlew.bat assembleRelease bundleRelease :wear:assembleRelease :wear:bundleRelease "-PREQUIRE_RELEASE_SIGNING=true" --no-daemon
if ($LASTEXITCODE -ne 0) { Fail-Gate "Signed release build failed." }

# 6. Verify signatures & inspect release APK
Write-Host "[6/7] Verifying signatures on release APKs & AABs..."
$artifacts = @(
    "app\build\outputs\apk\release\app-release.apk",
    "app\build\outputs\bundle\release\app-release.aab",
    "wear\build\outputs\apk\release\wear-release.apk",
    "wear\build\outputs\bundle\release\wear-release.aab"
)
foreach ($artifact in $artifacts) {
    powershell -ExecutionPolicy Bypass -File ".\scripts\verify-signing.ps1" $artifact
    if ($LASTEXITCODE -ne 0) { Fail-Gate "Signature verification failed for $artifact." }
}

if (-not (Test-Path -LiteralPath "app\build\outputs\mapping\release\mapping.txt" -PathType Leaf)) {
    Fail-Gate "R8 mapping.txt missing after release build."
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead((Resolve-Path "app\build\outputs\apk\release\app-release.apk"))
try {
    $wavEntries = $zip.Entries | Where-Object { $_.FullName -match 'res/raw/.*\.wav$' }
    if ($wavEntries) {
        Fail-Gate "Placeholder .wav detected in app-release.apk: $($wavEntries.FullName -join ', ')"
    }
} finally {
    $zip.Dispose()
}

# 7. Check existing tag collision if tag provided
if (-not [string]::IsNullOrWhiteSpace($Tag)) {
    $existingTag = git tag --list $Tag
    if ($existingTag) {
        Fail-Gate "Git tag '$Tag' already exists locally. Increment version or explicitly remove old tag first."
    }
}
Write-Host "[7/7] Tag readiness & package audit: PASSED"

$apkSha = (Get-FileHash "app\build\outputs\apk\release\app-release.apk" -Algorithm SHA256).Hash.ToLower()
$aabSha = (Get-FileHash "app\build\outputs\bundle\release\app-release.aab" -Algorithm SHA256).Hash.ToLower()
$targetTag = if ($Tag) { $Tag } else { "v$appVn" }
Write-Host ""
Write-Host "========================================================================"
Write-Host "READY TO TAG: $targetTag (versionCode=$appVc, versionName=$appVn)"
Write-Host "  app-release.apk SHA-256: $apkSha"
Write-Host "  app-release.aab SHA-256: $aabSha"
Write-Host ""
Write-Host "Next exact tagging commands (after reviewing everything):"
Write-Host "  git tag -a $targetTag -m `"NearBy Alert $targetTag`""
Write-Host "  git push origin $targetTag"
Write-Host "========================================================================"
