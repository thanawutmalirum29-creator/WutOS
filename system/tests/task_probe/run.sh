#!/usr/bin/env bash
# The production image never ships this disposable launcher target.
set -euo pipefail
cd "$(dirname "$0")/../../.."
case "${1:-}" in
    --build-only) [[ $# == 1 ]] ;;
    --apk|--system) [[ $# == 2 && -n $2 && $2 != -* ]] ;;
    *) echo 'Use --build-only, --apk EMULATOR_SERIAL or --system CUTTLEFISH_SERIAL' >&2; exit 2 ;;
esac
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
bt="$sdk/build-tools/36.0.0"
api="$sdk/platforms/android-36/android.jar"
src=system/tests/task_probe
d=$(mktemp -d)
trap 'rm -rf -- "$d"' EXIT
"$bt/aapt2" link -I "$api" --manifest "$src/AndroidManifest.xml" -o "$d/base.apk"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options -bootclasspath "$api" \
    -classpath "$bt/core-lambda-stubs.jar" -d "$d/classes" "$src/Probe.java"
jar cf "$d/classes.jar" -C "$d/classes" .
"$bt/d8" --min-api 36 --lib "$api" --output "$d" "$d/classes.jar"
(cd "$d" && zip -q -X base.apk classes.dex)
"$bt/zipalign" -p 4 "$d/base.apk" "$d/aligned.apk"
keytool -genkeypair -keystore "$d/test.p12" -storetype PKCS12 -alias probe \
    -storepass android -dname 'CN=WutOS task test only' -keyalg RSA -keysize 2048 -validity 2
"$bt/apksigner" sign --ks "$d/test.p12" --ks-pass pass:android --out "$d/probe.apk" "$d/aligned.apk"
"$bt/apksigner" verify "$d/probe.apk"
if [[ $1 != --build-only ]]; then
    ANDROID_SERIAL="$2" python3 -B system/tests/task_probe.py "$1" "$d/probe.apk"
fi
