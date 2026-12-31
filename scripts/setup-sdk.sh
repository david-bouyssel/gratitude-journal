#!/usr/bin/env bash
# Installs the Android SDK on a fresh Linux machine (needs access to dl.google.com).
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-/opt/android-sdk}"
TOOLS="$SDK/cmdline-tools/latest"
if [ ! -x "$TOOLS/bin/sdkmanager" ]; then
  tmp="$(mktemp -d)"
  base=https://dl.google.com/android/repository
  zip="$(curl -fsS $base/repository2-3.xml | grep -oE 'commandlinetools-linux-[0-9]+_latest.zip' | sort -V | tail -1)"
  curl -fsS -o "$tmp/tools.zip" "$base/$zip"
  unzip -q "$tmp/tools.zip" -d "$tmp"
  mkdir -p "$SDK/cmdline-tools"
  mv "$tmp/cmdline-tools" "$TOOLS"
  rm -rf "$tmp"
fi
"$TOOLS/bin/sdkmanager" platforms/android-37.2 build-tools/36.0.0 platform-tools
[ -f local.properties ] || echo "sdk.dir=$SDK" > local.properties
echo "SDK ready in $SDK"
