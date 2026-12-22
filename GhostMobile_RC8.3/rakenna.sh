#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$HOME/GhostMobile/tools/gradle-8.9/bin:$HOME/tools/gradle-8.9/bin:$PATH"
export JAVA_HOME="${JAVA_HOME:-$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")}"
if [[ "${1:-}" == --public ]]; then
    unset GHOST_MOBILE_TOKEN GHOST_URL GHOST_IP
    APK=GhostMobile_RC8.3_Public.apk
else
    if [[ -r "$HOME/.ghost_mobile_token" ]]; then export GHOST_MOBILE_TOKEN="$(cat "$HOME/.ghost_mobile_token")"; fi
    export GHOST_URL="${GHOST_URL:?Set GHOST_URL or use --public}"
    export GHOST_IP="${GHOST_IP:?Set GHOST_IP or use --public}"
    GHOST_MOBILE_TOKEN="${GHOST_MOBILE_TOKEN:-}"
    if [[ ${#GHOST_MOBILE_TOKEN} -lt 32 ]]; then echo 'Puuttuva avain: ~/.ghost_mobile_token; käytä --public ilman avainta.' >&2; exit 1; fi
    APK=GhostMobile_RC8.3_Personal.apk
fi
gradle --no-daemon --no-build-cache :app:assembleDebug
mkdir -p "$HOME/Lataukset"
cp app/build/outputs/apk/debug/app-debug.apk "$HOME/Lataukset/$APK"
