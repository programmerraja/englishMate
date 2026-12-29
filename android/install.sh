#!/bin/sh
# Builds from the local cache (no downloads) and installs on the connected phone.
# After changing dependencies, run once with: ONLINE=1 ./install.sh
set -e
cd "$(dirname "$0")"
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export GRADLE_USER_HOME="$PWD/.gradle-home"
[ -n "$ONLINE" ] || OFFLINE=--offline
./gradlew $OFFLINE assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.englishmate.app/.MainActivity
