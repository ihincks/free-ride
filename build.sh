#!/bin/bash
# Builds both apps and runs unit tests. Run from a normal terminal (not the sandbox).
# Output is also saved to build.log so it can be shared.
set -euo pipefail
cd "$(dirname "$0")"
source ~/.cache/ride-toolchain/env.sh
if [ ! -f gradlew ]; then
  ~/.cache/ride-toolchain/gradle-9.9.4/bin/gradle wrapper --gradle-version 9.9.4
fi
./gradlew :app:testDebugUnitTest :app:assembleDebug :wear:assembleDebug "$@" 2>&1 | tee build.log
echo
echo "Phone APK: app/build/outputs/apk/debug/app-debug.apk"
echo "Watch APK: wear/build/outputs/apk/debug/wear-debug.apk"
