#!/bin/bash
# Installs the built phone app over USB (or on the only connected device).
#   ./install.sh phone
set -euo pipefail
cd "$(dirname "$0")"
source ~/.cache/ride-toolchain/env.sh
case "${1:-}" in
  phone)
    adb install -r app/build/outputs/apk/debug/app-debug.apk ;;
  *)
    echo "usage: ./install.sh phone"; exit 1 ;;
esac
