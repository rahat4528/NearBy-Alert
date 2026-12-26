#!/usr/bin/env bash
set -euo pipefail

EXPECTED_TAG=""
ALLOW_DIRTY=false

while [ "$#" -gt 0 ]; do
  case "$1" in
    --tag)
      EXPECTED_TAG="${2:-}"
      shift 2
      ;;
    --allow-dirty)
      ALLOW_DIRTY=true
      shift
      ;;
    v*)
      EXPECTED_TAG="$1"
      shift
      ;;
    *)
      echo "Usage: $0 [--tag vX.Y.Z] [--allow-dirty]" >&2
      exit 1
      ;;
  esac
done

fail() {
  echo "" >&2
  echo "PRE-RELEASE GATE FAILED: $1" >&2
  echo "REFUSING TO TAG." >&2
  exit 1
}

echo "=== NearBy Alert Pre-Release Gate ==="

# 1. Clean working tree check
if [ "$ALLOW_DIRTY" = false ]; then
  if [ -n "$(git status --porcelain)" ]; then
    fail "Working tree has uncommitted changes. Commit or stash before releasing (or pass --allow-dirty for local dry runs)."
  fi
fi
echo "[1/7] Git working tree: CLEAN"

# 2. Extract and validate versionCode / versionName across :app and :wear
APP_VC=$(grep -E '^\s*versionCode\s*=' app/build.gradle.kts | head -n1 | sed -E 's/.*=\s*([0-9]+).*/\1/' || true)
APP_VN=$(grep -E '^\s*versionName\s*=' app/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/' || true)
WEAR_VC=$(grep -E '^\s*versionCode\s*=' wear/build.gradle.kts | head -n1 | sed -E 's/.*=\s*([0-9]+).*/\1/' || true)
WEAR_VN=$(grep -E '^\s*versionName\s*=' wear/build.gradle.kts | head -n1 | sed -E 's/.*"([^"]+)".*/\1/' || true)

[ -z "$APP_VC" ] || [ -z "$APP_VN" ] && fail "Could not parse versionCode/versionName from app/build.gradle.kts."
[ -z "$WEAR_VC" ] || [ -z "$WEAR_VN" ] && fail "Could not parse versionCode/versionName from wear/build.gradle.kts."
[ "$APP_VC" -lt 1 ] && fail "versionCode ($APP_VC) must be >= 1."
[ "$APP_VC" != "$WEAR_VC" ] && fail ":app versionCode ($APP_VC) != :wear versionCode ($WEAR_VC)."
[ "$APP_VN" != "$WEAR_VN" ] && fail ":app versionName ($APP_VN) != :wear versionName ($WEAR_VN)."
echo "$APP_VN" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$' || fail "versionName '$APP_VN' is not valid SemVer."

if [ -n "$EXPECTED_TAG" ]; then
  TAG_NO_V="${EXPECTED_TAG#v}"
  if [ "$TAG_NO_V" != "$APP_VN" ]; then
    fail "Requested tag '$EXPECTED_TAG' does not match Gradle versionName '$APP_VN'."
  fi
  if ! echo "$EXPECTED_TAG" | grep -Eq -- '-(rc|alpha|beta)' && echo "$APP_VN" | grep -Eq -- '-(rc|alpha|beta)'; then
    fail "Refusing stable tag '$EXPECTED_TAG' while versionName '$APP_VN' has pre-release suffix."
  fi
fi

grep -Eq "^## \[$APP_VN\]" CHANGELOG.md || fail "CHANGELOG.md is missing section '## [$APP_VN]'."
echo "[2/7] Versions valid (:app & :wear match): versionCode=$APP_VC, versionName=$APP_VN, CHANGELOG section present"

# 3. Secret hygiene & keystore availability
for secret_file in keystore.properties local.properties; do
  if git ls-files --error-unmatch "$secret_file" >/dev/null 2>&1; then
    fail "Sensitive file '$secret_file' is tracked in Git!"
  fi
done
if git ls-files | grep -Eq '\.(jks|keystore)$'; then
  fail "A keystore file is tracked in Git!"
fi
if [ -n "$(find app/src/main app/src/release -type f -name 'voice_*.wav' 2>/dev/null || true)" ]; then
  fail "Placeholder voice_*.wav files found in main/release source sets."
fi
[ -f keystore.properties ] || fail "keystore.properties not found in repo root. Create it from keystore.properties.example."
echo "[3/7] Secret hygiene & audio purity: OK"

# 4. Style, Android Lint, JVM Unit Tests & Python report tests
chmod +x gradlew scripts/verify-signing.sh
echo "[4/7] Running ktlintCheck, lintDebug, unit tests, and Python report checks..."
./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest --no-daemon || fail "Gradle lint or unit tests failed."

if [ -x ".venv/bin/python" ]; then
  .venv/bin/python -m unittest discover -s tools -p "test_*.py" -v || fail "Python report tool tests failed."
elif command -v python3 >/dev/null 2>&1 && python3 -c "import matplotlib, pandas" >/dev/null 2>&1; then
  python3 -m unittest discover -s tools -p "test_*.py" -v || fail "Python report tool tests failed."
else
  echo "Note: matplotlib/pandas not installed in default python; skipping local Python report check (CI verifies tools/test_report.py)."
fi

# 5. Build signed release APK & AAB (R8 minified, fail if unsigned)
echo "[5/7] Building signed release APK & AAB (REQUIRE_RELEASE_SIGNING=true)..."
./gradlew assembleRelease bundleRelease :wear:assembleRelease :wear:bundleRelease \
  -PREQUIRE_RELEASE_SIGNING=true --no-daemon || fail "Signed release build failed."

# 6. Verify signatures & inspect APK contents
echo "[6/7] Verifying signatures on release APKs & AABs..."
./scripts/verify-signing.sh app/build/outputs/apk/release/app-release.apk || fail "app-release.apk signature verification failed."
./scripts/verify-signing.sh app/build/outputs/bundle/release/app-release.aab || fail "app-release.aab signature verification failed."
./scripts/verify-signing.sh wear/build/outputs/apk/release/wear-release.apk || fail "wear-release.apk signature verification failed."
./scripts/verify-signing.sh wear/build/outputs/bundle/release/wear-release.aab || fail "wear-release.aab signature verification failed."

[ -f app/build/outputs/mapping/release/mapping.txt ] || fail "R8 mapping.txt missing after release build."
if unzip -l app/build/outputs/apk/release/app-release.apk | grep -Eq 'res/raw/.*\.wav'; then
  fail "Placeholder .wav detected in app-release.apk."
fi

# 7. Check existing tag collision if tag provided
if [ -n "$EXPECTED_TAG" ]; then
  if git rev-parse -q --verify "refs/tags/${EXPECTED_TAG}" >/dev/null 2>&1; then
    fail "Git tag '${EXPECTED_TAG}' already exists locally. Increment version or explicitly replace old tag first."
  fi
fi
echo "[7/7] Tag readiness & package audit: PASSED"

APK_SHA=$(sha256sum app/build/outputs/apk/release/app-release.apk | awk '{print $1}')
AAB_SHA=$(sha256sum app/build/outputs/bundle/release/app-release.aab | awk '{print $1}')
TARGET_TAG="${EXPECTED_TAG:-v$APP_VN}"
echo ""
echo "========================================================================"
echo "READY TO TAG: ${TARGET_TAG} (versionCode=${APP_VC}, versionName=${APP_VN})"
echo "  app-release.apk SHA-256: ${APK_SHA}"
echo "  app-release.aab SHA-256: ${AAB_SHA}"
echo ""
echo "Next exact tagging commands (after reviewing everything):"
echo "  git tag -a ${TARGET_TAG} -m \"NearBy Alert ${TARGET_TAG}\""
echo "  git push origin ${TARGET_TAG}"
echo "========================================================================"
