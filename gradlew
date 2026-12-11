#!/bin/sh
# Minimal wrapper launcher. gradle-wrapper.jar could not be bundled (no network when generated).
# If the jar is missing, fall back to a system `gradle`, or run: gradle wrapper --gradle-version 8.11.1
DIR="$(cd "$(dirname "$0")" && pwd)"
JAR="$DIR/gradle/wrapper/gradle-wrapper.jar"
if [ -f "$JAR" ]; then exec java -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"; fi
if command -v gradle >/dev/null 2>&1; then exec gradle "$@"; fi
echo "ERROR: no gradle-wrapper.jar and no 'gradle' on PATH. See TERMUX_GUIDE.md (GitHub Actions fallback)." >&2
exit 1
