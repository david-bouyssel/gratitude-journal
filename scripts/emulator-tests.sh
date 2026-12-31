#!/usr/bin/env bash
# Runs the tests that need a device, and prints what failed: the Gradle log alone only says "see the report".
set -uo pipefail
cd "$(dirname "$0")/.."
./gradlew --console=plain :app:connectedDebugAndroidTest
status=$?
python3 - <<'PY'
import glob
import xml.etree.ElementTree as ET
total = 0
for path in glob.glob("app/build/outputs/androidTest-results/connected/**/TEST-*.xml", recursive=True):
    for case in ET.parse(path).getroot().iter("testcase"):
        total += 1
        for failure in case.findall("failure"):
            print(f"\nFAILED {case.get('classname')}.{case.get('name')}")
            print("\n".join((failure.text or "").splitlines()[:12]))
print(f"\n{total} emulator tests ran")
PY
echo "== Restart, lock and full erase"
python3 scripts/device_checks.py "${RELEASE_APK:?}" || status=1
exit $status
