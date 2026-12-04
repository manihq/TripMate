#!/usr/bin/env bash
# Runs the instrumented UI tests on the connected emulator, then captures README screenshots.
# Used by .github/workflows/screenshots.yml; also works locally with one emulator running.
set -euo pipefail

PACKAGE=com.manihq.tripmate
ACTIVITY=com.manihq.tripmate.android.MainActivity
OUT=docs/screenshots/android
SCREENS=(home trip itinerary expenses explore destination)
mkdir -p "$OUT"

./gradlew :androidApp:connectedDebugAndroidTest --stacktrace

# connectedDebugAndroidTest uninstalls the app afterwards, so install a fresh debug build.
adb install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk

# CI emulators are slow and System UI often raises an "isn't responding" dialog; hide such dialogs and let it settle.
adb shell settings put global hide_error_dialogs 1
sleep 30

# Clean status bar (System UI demo mode).
adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

capture() {
  local screen=$1 file=$2
  adb shell am force-stop "$PACKAGE"
  adb shell am start -W -n "$PACKAGE/$ACTIVITY" --es tripmate.screenshot "$screen" >/dev/null
  sleep 12   # seed on first launch + load destination photos
  adb exec-out screencap -p > "$OUT/$file.png"
  echo "Captured $file"
}

for screen in "${SCREENS[@]}"; do capture "$screen" "$screen"; done

adb shell cmd uimode night yes
capture home home-dark
adb shell cmd uimode night no
