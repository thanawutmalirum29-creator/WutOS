#!/usr/bin/env bash
# Standalone, self-instrumenting APK. Exercises production classes against a
# synthetic DocumentsProvider. No external storage or existing app data touched.
set -euo pipefail
cd "$(dirname "$0")/../../.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
bt="$sdk/build-tools/36.0.0"
api="$sdk/platforms/android-36/android.jar"
adb="$sdk/platform-tools/adb"
src=apps/launcher/src/dev/wut/os
testdir=tests/tools/device
pkg=dev.wut.os.tools.test
mkdir -p build
tmp=$(mktemp -d "$PWD/build/tools.XXXXXXXX")
installed=0
cleanup() {
    if [[ $installed == 1 ]]; then "$adb" uninstall "$pkg"; fi
    rm -rf -- "$tmp"
}
trap cleanup EXIT
mkdir -p "$tmp"/{gen,classes,assets}
if [[ -n ${WUT_TEST_BROWSER_DIR:-} ]]; then
    cp "$WUT_TEST_BROWSER_DIR"/{browser.json,WutBrowser.apk} "$tmp/assets/"
fi
"$bt/aapt2" compile --dir apps/launcher/res -o "$tmp/res.zip"
"$bt/aapt2" link -I "$api" --manifest "$testdir/AndroidManifest.xml" \
    -A "$tmp/assets" -0 apk --custom-package dev.wut.os --java "$tmp/gen" -o "$tmp/test.apk" "$tmp/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options,-deprecation \
    -bootclasspath "$api" -classpath "$bt/core-lambda-stubs.jar" -d "$tmp/classes" \
    "$src"/{Ui,Navigation,Tide,ToolsPolicy,HomeModel,BackupActivity,BackupStore,SettingsBackup,SafStorage,FilesActivity,PerformanceActivity,Update*}.java \
    "$tmp/gen/dev/wut/os/R.java" "$testdir"/*.java
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
"$bt/d8" --min-api 26 --lib "$api" --output "$tmp" "$tmp/classes.jar"
(cd "$tmp"; zip -q -X test.apk classes.dex)
"$bt/zipalign" -f -p 4 "$tmp/test.apk" "$tmp/aligned.apk"
keytool -genkeypair -keystore "$tmp/test.p12" -storetype PKCS12 -alias fixture \
    -storepass android -dname 'CN=WutOS file test fixture' -keyalg RSA -keysize 2048 -validity 2
"$bt/apksigner" sign --ks "$tmp/test.p12" --ks-pass pass:android \
    --out "$tmp/signed.apk" "$tmp/aligned.apk"
"$bt/apksigner" verify "$tmp/signed.apk"
if [[ ${1:-} == --build-only ]]; then exit 0; fi
if [[ $("$adb" shell getprop ro.kernel.qemu | tr -d '\r') != 1 ]]; then
    echo "Select an Android emulator using ANDROID_SERIAL" >&2
    exit 1
fi
if "$adb" shell pm path "$pkg" | grep -q '^package:'; then
    echo "An existing fixture is installed. Use a fresh emulator." >&2
    exit 1
fi
"$adb" install -t "$tmp/signed.apk"
installed=1
"$adb" shell am instrument -w -r "$pkg/dev.wut.os.ToolsInstrumentation" | tee "$tmp/result"
grep -q 'Tools device tests passed' "$tmp/result"
grep -q 'INSTRUMENTATION_CODE: -1' "$tmp/result"
if [[ -n ${WUT_TEST_BROWSER_DIR:-} ]]; then
    grep -q 'corrupt cache rejected' "$tmp/result"
fi
