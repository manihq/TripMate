#!/usr/bin/env bash
# Builds the iOS app for a simulator and captures README screenshots.
# Used by .github/workflows/screenshots.yml; also works locally on a Mac with Xcode 16+.
set -euo pipefail

BUNDLE_ID=com.manihq.tripmate
OUT=docs/screenshots/ios
SCREENS=(home trip itinerary expenses explore destination)
mkdir -p "$OUT"

DEVICE=$(xcrun simctl list devices available -j | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
runtimes = sorted((r for r in devices if "iOS" in r), reverse=True)
for preferred in ("iPhone 16 Pro", "iPhone 16", "iPhone 15 Pro"):
    for runtime in runtimes:
        for d in devices[runtime]:
            if d["name"] == preferred:
                print(d["udid"]); sys.exit(0)
for runtime in runtimes:
    for d in devices[runtime]:
        if d["name"].startswith("iPhone"):
            print(d["udid"]); sys.exit(0)
sys.exit(1)')

xcrun simctl boot "$DEVICE" 2>/dev/null || true
xcrun simctl bootstatus "$DEVICE" -b

xcodebuild build \
  -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination "id=$DEVICE" -derivedDataPath build/ios CODE_SIGNING_ALLOWED=NO -quiet

xcrun simctl install "$DEVICE" build/ios/Build/Products/Debug-iphonesimulator/TripMate.app
xcrun simctl status_bar "$DEVICE" override --time "9:41" --batteryState charged --batteryLevel 100 --cellularBars 4 --wifiBars 3

capture() {
  local screen=$1 file=$2
  xcrun simctl terminate "$DEVICE" "$BUNDLE_ID" 2>/dev/null || true
  xcrun simctl launch "$DEVICE" "$BUNDLE_ID" -screenshot "$screen" >/dev/null
  sleep 12   # seed on first launch + load destination photos
  xcrun simctl io "$DEVICE" screenshot "$OUT/$file.png" >/dev/null
  echo "Captured $file"
}

xcrun simctl ui "$DEVICE" appearance light
for screen in "${SCREENS[@]}"; do capture "$screen" "$screen"; done

xcrun simctl ui "$DEVICE" appearance dark
capture home home-dark
