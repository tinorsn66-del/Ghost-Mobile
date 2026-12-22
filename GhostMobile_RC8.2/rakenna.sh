#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$HOME/GhostMobile/tools/gradle-8.9/bin:$HOME/tools/gradle-8.9/bin:$PATH"
gradle :app:assembleDebug
mkdir -p "$HOME/Lataukset"
cp app/build/outputs/apk/debug/app-debug.apk "$HOME/Lataukset/GhostMobile_RC8.2.apk"
