#!/usr/bin/env bash
# Reports what this device can build. Exit 0 = full local build possible, 2 = use GitHub Actions.
set -u
ok=1
say(){ printf '%s\n' "$*"; }
say "== MONOVA environment check =="
say "Architecture : $(uname -m)"
say "Kernel       : $(uname -sr)"
if command -v java >/dev/null; then say "Java         : $(java -version 2>&1 | head -1)"; else say "Java         : MISSING  -> pkg install openjdk-17"; ok=0; fi
command -v git >/dev/null && say "Git          : $(git --version)" || { say "Git          : MISSING  -> pkg install git"; }
if command -v gradle >/dev/null; then say "Gradle       : $(gradle --version 2>/dev/null | grep -m1 Gradle)"; else say "Gradle       : not on PATH (project wrapper jar may be used)"; fi
[ -f gradle/wrapper/gradle-wrapper.jar ] && say "Wrapper jar  : present" || say "Wrapper jar  : absent (CI generates it)"
say "Free storage : $(df -h . | awk 'NR==2{print $4}')"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -n "$SDK" ] && [ -d "$SDK/platforms" ]; then
  say "Android SDK  : $SDK"; ls "$SDK/platforms" 2>/dev/null | sed 's/^/   platform: /'
  [ -d "$SDK/build-tools" ] && ls "$SDK/build-tools" | sed 's/^/   build-tools: /' || { say "   build-tools MISSING"; ok=0; }
  [ -d "$SDK/platform-tools" ] && say "   platform-tools present" || say "   platform-tools missing"
else
  say "Android SDK  : NOT FOUND (ANDROID_HOME unset)"; ok=0
fi
case "$(uname -m)" in aarch64|arm64) say "NOTE: Google's SDK build-tools (aapt2) are x86_64 binaries; on aarch64 Termux they normally do not run natively." ; ok=0;; esac
if [ "$ok" = 1 ]; then say "RESULT: local build looks possible."; exit 0
else say "RESULT: local APK build NOT available here. Use the GitHub Actions workflow (see TERMUX_GUIDE.md)."; exit 2; fi
