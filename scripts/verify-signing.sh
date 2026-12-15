#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 1 ]; then
  echo "Usage: $0 <path-to-apk-or-aab>" >&2
  exit 1
fi

ARTIFACT="$1"
if [ ! -f "$ARTIFACT" ]; then
  echo "ERROR: File not found: $ARTIFACT" >&2
  exit 1
fi

find_android_sdk() {
  if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME" ]; then
    printf '%s\n' "$ANDROID_HOME"
    return 0
  fi
  if [ -n "${ANDROID_SDK_ROOT:-}" ] && [ -d "$ANDROID_SDK_ROOT" ]; then
    printf '%s\n' "$ANDROID_SDK_ROOT"
    return 0
  fi
  if [ -f "local.properties" ]; then
    local sdk_line
    sdk_line="$(grep -E '^sdk\.dir=' local.properties | head -n 1 || true)"
    if [ -n "$sdk_line" ]; then
      sdk_line="${sdk_line#sdk.dir=}"
      sdk_line="${sdk_line//\\\\/\\}"
      sdk_line="${sdk_line//\\:/:}"
      printf '%s\n' "$sdk_line"
      return 0
    fi
  fi
  return 1
}

find_apksigner() {
  if command -v apksigner >/dev/null 2>&1; then
    command -v apksigner
    return 0
  fi
  local sdk_dir=""
  sdk_dir="$(find_android_sdk || true)"
  if [ -n "$sdk_dir" ] && [ -d "$sdk_dir/build-tools" ]; then
    local found
    found="$(find "$sdk_dir/build-tools" -maxdepth 2 -type f -name "apksigner" 2>/dev/null | sort -V | tail -n 1 || true)"
    if [ -n "$found" ]; then
      printf '%s\n' "$found"
      return 0
    fi
  fi
  return 1
}

ext="${ARTIFACT##*.}"
ext_lower="$(printf '%s' "$ext" | tr '[:upper:]' '[:lower:]')"

case "$ext_lower" in
  apk)
    APKSIGNER_BIN="$(find_apksigner || true)"
    if [ -z "$APKSIGNER_BIN" ]; then
      echo "ERROR: apksigner not found on PATH, ANDROID_HOME, or local.properties." >&2
      exit 1
    fi
    echo "Verifying APK signature with: $APKSIGNER_BIN"
    "$APKSIGNER_BIN" verify --verbose --print-certs "$ARTIFACT"
    ;;
  aab)
    if ! command -v jarsigner >/dev/null 2>&1 || ! command -v keytool >/dev/null 2>&1; then
      echo "ERROR: jarsigner and keytool (JDK) are required to verify AAB signatures." >&2
      exit 1
    fi
    echo "Verifying AAB JAR signature (apksigner supports APK only; using jarsigner + keytool):"
    JARSIGNER_OUT="$(jarsigner -verify "$ARTIFACT" 2>&1)" || {
      printf '%s\n' "$JARSIGNER_OUT" >&2
      exit 1
    }
    printf '%s\n' "$JARSIGNER_OUT"
    if printf '%s\n' "$JARSIGNER_OUT" | grep -qi "jar is unsigned" || ! printf '%s\n' "$JARSIGNER_OUT" | grep -qi "jar verified"; then
      echo "ERROR: AAB does not appear to be signed (jar verified not reported)." >&2
      exit 1
    fi
    echo ""
    echo "Signer certificate fingerprints inside $ARTIFACT:"
    keytool -printcert -jarfile "$ARTIFACT" | grep -E "Owner:|Issuer:|SHA1:|SHA256:" || true
    ;;
  *)
    echo "ERROR: Unsupported file extension '.$ext_lower'. Pass an .apk or .aab file." >&2
    exit 1
    ;;
esac
