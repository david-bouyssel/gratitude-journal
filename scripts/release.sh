#!/usr/bin/env bash
# Builds the signed APK and Play Store bundle into build/release, and checks them.
# Needs SIGNING_KEYSTORE (path), SIGNING_PASSWORD and SIGNING_ALIAS in the environment.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${SIGNING_KEYSTORE:?}" "${SIGNING_PASSWORD:?}" "${SIGNING_ALIAS:?}"

# The configuration cache would write the password to disk.
./gradlew --console=plain --no-configuration-cache :app:verifyReleasePermissions :app:assembleRelease :app:bundleRelease

tools=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)
apk=app/build/outputs/apk/release/app-release.apk
"$tools/apksigner" verify --print-certs "$apk"
badging=$("$tools/aapt2" dump badging "$apk")
version=$(sed -n "s/^package:.* versionName='\([^']*\)'.*/\1/p" <<<"$badging")
if grep -q "application-debuggable" <<<"$badging"; then echo "The APK is debuggable" >&2; exit 1; fi

rm -rf build/release && mkdir -p build/release
cp "$apk" "build/release/gratitude-$version.apk"
cp app/build/outputs/bundle/release/app-release.aab "build/release/gratitude-$version.aab"
(cd build/release && sha256sum "gratitude-$version.apk" > "gratitude-$version.apk.sha256")
echo "$version" > build/release/version
echo "RELEASE OK $version"
