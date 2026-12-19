#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR/android"

BUILD_TYPE="${1:-debug}"

case "$BUILD_TYPE" in
  debug)
    gradle testDebugUnitTest assembleDebug --no-daemon
    echo "✅ Debug APK: android/app/build/outputs/apk/debug/"
    ;;
  release)
    gradle testDebugUnitTest assembleRelease --no-daemon
    echo "✅ Release APK: android/app/build/outputs/apk/release/"
    ;;
  *)
    echo "Usage: $0 [debug|release]"
    exit 1
    ;;
esac
