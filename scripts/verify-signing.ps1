param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$ArtifactPath
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $ArtifactPath -PathType Leaf)) {
    Write-Error "File not found: $ArtifactPath"
    exit 1
}

function Find-AndroidSdk {
    if ($env:ANDROID_HOME -and (Test-Path $env:ANDROID_HOME)) {
        return $env:ANDROID_HOME
    }
    if ($env:ANDROID_SDK_ROOT -and (Test-Path $env:ANDROID_SDK_ROOT)) {
        return $env:ANDROID_SDK_ROOT
    }
    $localProps = Join-Path (Get-Location) "local.properties"
    if (Test-Path $localProps) {
        $sdkLine = Get-Content $localProps | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
        if ($sdkLine) {
            $raw = $sdkLine.Substring("sdk.dir=".Length).Trim()
            $raw = $raw -replace '\\\\', '\' -replace '\\:', ':'
            if (Test-Path $raw) {
                return $raw
            }
        }
    }
    return $null
}

function Find-ApkSigner {
    $cmd = Get-Command apksigner.bat -ErrorAction SilentlyContinue
    if (-not $cmd) {
        $cmd = Get-Command apksigner -ErrorAction SilentlyContinue
    }
    if ($cmd) {
        return $cmd.Source
    }
    $sdkDir = Find-AndroidSdk
    if ($sdkDir) {
        $buildTools = Join-Path $sdkDir "build-tools"
        if (Test-Path $buildTools) {
            $found = Get-ChildItem -Path $buildTools -Recurse -Filter "apksigner.bat" -ErrorAction SilentlyContinue |
                Sort-Object FullName -Descending |
                Select-Object -First 1
            if ($found) {
                return $found.FullName
            }
        }
    }
    return $null
}

$resolved = (Resolve-Path -LiteralPath $ArtifactPath).Path
$ext = [System.IO.Path]::GetExtension($resolved).ToLowerInvariant()

switch ($ext) {
    ".apk" {
        $apksigner = Find-ApkSigner
        if (-not $apksigner) {
            Write-Error "apksigner.bat not found on PATH, ANDROID_HOME, ANDROID_SDK_ROOT, or local.properties."
            exit 1
        }
        Write-Host "Verifying APK signature with: $apksigner"
        & $apksigner verify --verbose --print-certs $resolved
        exit $LASTEXITCODE
    }
    ".aab" {
        $jarsigner = Get-Command jarsigner -ErrorAction SilentlyContinue
        $keytool = Get-Command keytool -ErrorAction SilentlyContinue
        if (-not $jarsigner -or -not $keytool) {
            Write-Error "jarsigner and keytool (JDK) are required on PATH to verify AAB signatures."
            exit 1
        }
        Write-Host "Verifying AAB JAR signature (apksigner validates APKs only; using jarsigner + keytool):"
        $verifyOutput = & $jarsigner.Source -verify $resolved 2>&1
        $verifyExit = $LASTEXITCODE
        $joined = ($verifyOutput | Out-String)
        $verifyOutput | ForEach-Object { Write-Host $_ }
        if ($verifyExit -ne 0 -or ($joined -match 'jar is unsigned') -or -not ($joined -match 'jar verified')) {
            Write-Error "AAB signature verification failed or artifact is unsigned."
            exit 1
        }
        Write-Host ""
        Write-Host "Signer certificate fingerprints inside ${resolved}:"
        & $keytool.Source -printcert -jarfile $resolved |
            Select-String -Pattern 'Owner:|Issuer:|SHA1:|SHA256:' |
            ForEach-Object { Write-Host $_.Line.Trim() }
        exit 0
    }
    default {
        Write-Error "Unsupported file extension '$ext'. Pass an .apk or .aab file."
        exit 1
    }
}
