#!/bin/bash
# Installs the built apps.
#   ./install.sh phone            -> phone over USB (or the only connected device)
#   ./install.sh watch IP:PORT    -> watch over wireless debugging (run `adb pair` first)
set -euo pipefail
cd "$(dirname "$0")"
source ~/.cache/ride-toolchain/env.sh
case "${1:-}" in
  phone)
    adb install -r app/build/outputs/apk/debug/app-debug.apk ;;
  watch)
    target="${2:?usage: ./install.sh watch IP:PORT  (shown on the Wireless debugging screen of the watch)}"
    adb connect "$target"
    adb -s "$target" install -r wear/build/outputs/apk/debug/wear-debug.apk ;;
  *)
    echo "usage: ./install.sh phone | ./install.sh watch IP:PORT"; exit 1 ;;
esac
