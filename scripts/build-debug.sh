#!/usr/bin/env bash
# Builds app-debug.apk only if a real toolchain exists. Never fakes success.
set -u
cd "$(dirname "$0")/.."
./scripts/verify-project.sh || { echo "Fix verification errors first."; exit 1; }
if ! ./scripts/check-environment.sh >/tmp/monova-env.txt 2>&1; then
  cat /tmp/monova-env.txt
  cat <<'MSG'

-----------------------------------------------------------------
No working local Android build toolchain was detected, so NO APK was built.
Use the GitHub Actions fallback (builds in the cloud, ~5-10 min):
  1. git init / commit / push this folder to a GitHub repo (TERMUX_GUIDE.md, section H)
  2. GitHub > Actions > "Android CI" > Run workflow
  3. Download the 'monova-debug-apk' artifact
-----------------------------------------------------------------
MSG
  exit 2
fi
GRADLE=./gradlew; [ -f gradle/wrapper/gradle-wrapper.jar ] || GRADLE=gradle
command -v "$GRADLE" >/dev/null || [ -x "$GRADLE" ] || { echo "No gradle available."; exit 2; }
echo "Running: $GRADLE :engine:test :app:testDebugUnitTest :app:assembleDebug"
$GRADLE --no-daemon :engine:test :app:testDebugUnitTest :app:assembleDebug || { echo "BUILD FAILED"; exit 1; }
APK=app/build/outputs/apk/debug/app-debug.apk
[ -f "$APK" ] && { echo "BUILD OK: $APK"; ls -lh "$APK"; } || { echo "Gradle reported success but APK missing."; exit 1; }
