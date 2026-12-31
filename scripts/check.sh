#!/usr/bin/env bash
# Everything that must pass before a commit. Exits non-zero on the first failure.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew --console=plain :app:assembleDebug :app:testDebugUnitTest :app:lintDebug \
  :app:assembleDebugAndroidTest "$@"
echo "CHECK OK"
