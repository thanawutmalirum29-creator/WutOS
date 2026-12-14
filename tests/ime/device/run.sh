#!/usr/bin/env bash
# Test an already installed WutOS APK on a disposable, English Android emulator.
set -euo pipefail
cd "$(dirname "$0")/../../.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
bt="$sdk/build-tools/36.0.0"
api="$sdk/platforms/android-36/android.jar"
adb="$sdk/platform-tools/adb"
testdir=tests/ime/device
pkg=dev.wut.os.ime.test
ime=dev.wut.os/.WutKeyboard
mkdir -p build
tmp=$(mktemp -d "$PWD/build/ime.XXXXXXXX")
installed=0
device() { "$adb" shell "$@" | tr -d '\r'; }
setting() { device settings get secure "$1"; }
cleanup() {
    local status=$?
    if [[ $installed == 1 ]]; then
        if [[ "$previous" != "$ime" ]]; then device ime set "$previous" || status=1; fi
        if [[ $was_enabled == 0 ]]; then device ime disable "$ime" || status=1; fi
        if [[ "$hardware" == null ]]; then
            device settings delete secure show_ime_with_hard_keyboard || status=1
        else
            device settings put secure show_ime_with_hard_keyboard "$hardware" || status=1
        fi
        "$adb" uninstall "$pkg" || status=1
        if [[ "$(setting default_input_method)" != "$previous" ||
              "$(setting show_ime_with_hard_keyboard)" != "$hardware" ||
              "$(device ime list -s | sort)" != "$enabled" ]]; then
            echo "Emulator IME settings were not restored" >&2
            status=1
        else
            echo "Restored emulator IME selection, enabled list and hardware keyboard setting."
        fi
    fi
    rm -rf -- "$tmp"
    exit "$status"
}
trap cleanup EXIT
mkdir "$tmp/classes"
"$bt/aapt2" link -I "$api" --manifest "$testdir/AndroidManifest.xml" -o "$tmp/test.apk"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options,-deprecation \
    -bootclasspath "$api" -classpath "$bt/core-lambda-stubs.jar" -d "$tmp/classes" "$testdir"/*.java
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
"$bt/d8" --min-api 26 --lib "$api" --output "$tmp" "$tmp/classes.jar"
(cd "$tmp"; zip -q -X test.apk classes.dex)
"$bt/zipalign" -f -p 4 "$tmp/test.apk" "$tmp/aligned.apk"
keytool -genkeypair -keystore "$tmp/test.p12" -storetype PKCS12 -alias fixture \
    -storepass android -dname 'CN=WutOS IME test fixture' -keyalg RSA -keysize 2048 -validity 2
"$bt/apksigner" sign --ks "$tmp/test.p12" --ks-pass pass:android \
    --out "$tmp/signed.apk" "$tmp/aligned.apk"
"$bt/apksigner" verify "$tmp/signed.apk"
if [[ ${1:-} == --build-only ]]; then exit 0; fi
if [[ "$(device getprop ro.kernel.qemu)" != 1 ]]; then
    echo "Select a disposable Android emulator using ANDROID_SERIAL" >&2
    exit 1
fi
if device pm path "$pkg" | grep -q '^package:'; then
    echo "Fixture already installed. Use a clean emulator." >&2
    exit 1
fi
previous=$(setting default_input_method)
enabled=$(device ime list -s | sort)
hardware=$(setting show_ime_with_hard_keyboard)
if ! grep -Fxq "$previous" <<<"$enabled" || ! device ime list -a -s | grep -Fxq "$ime"; then
    echo "Need a working default keyboard and a registered Wut Keyboard" >&2
    exit 1
fi
was_enabled=0
if grep -Fxq "$ime" <<<"$enabled"; then was_enabled=1; fi
"$adb" install -t "$tmp/signed.apk"
installed=1
device settings put secure show_ime_with_hard_keyboard 1
if [[ $was_enabled == 0 ]]; then device ime enable "$ime"; fi
if [[ "$previous" != "$ime" ]]; then device ime set "$ime"; fi
[[ "$(setting default_input_method)" == "$ime" ]]
"$adb" shell am instrument -w -r "$pkg/.KeyboardInstrumentation" | tee "$tmp/result"
grep -q 'Wut Keyboard passed' "$tmp/result"
grep -q 'INSTRUMENTATION_CODE: -1' "$tmp/result"
