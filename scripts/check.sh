#!/usr/bin/env bash
# Build, unit tests, screenshot comparison, lint and permission gate: everything that must pass before a commit. Exits non-zero on the first failure.
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew --console=plain :app:assembleDebug :app:verifyRoborazziDebug :app:lintDebug \
  :app:assembleDebugAndroidTest \
  :app:verifyDebugPermissions :app:verifyReleasePermissions "$@"
echo "CHECK OK"
