#!/usr/bin/env bash
# SDK-only APK build for Linux. No repository downloads or Gradle daemon.
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
bt="$sdk/build-tools/36.0.0"
android="$sdk/platforms/android-36/android.jar"
app=apps/launcher
mkdir -p build
stage=$(mktemp -d "$PWD/build/apk.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT
mkdir -p "$stage"/{gen,classes}
"$bt/aapt2" compile --dir "$app/res" -o "$stage/res.zip"
"$bt/aapt2" link -I "$android" --manifest "$app/AndroidManifest.xml" \
    --java "$stage/gen" -o "$stage/package.apk" "$stage/res.zip"
find "$app/src" "$stage/gen" -name '*.java' -print0 | sort -z | xargs -0 \
    javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options,-deprecation \
    -bootclasspath "$android" -classpath "$bt/core-lambda-stubs.jar" -d "$stage/classes"
jar cf "$stage/classes.jar" -C "$stage/classes" .
"$bt/d8" --min-api 26 --lib "$android" --output "$stage" "$stage/classes.jar"
(cd "$stage"; zip -q -X package.apk classes.dex)
"$bt/zipalign" -f -p 4 "$stage/package.apk" "$stage/aligned.apk"
if [[ ${WUT_UNSIGNED_ONLY:-false} == true ]]; then
    # Protected releases sign on a fresh runner, after host tests and lint.
    mv "$stage/aligned.apk" build/unsigned.apk
    exit 0
fi
if [[ -n "${WUT_KEYSTORE:-}" ]]; then
    : "${WUT_ALIAS:?}" "${WUT_STORE_PASSWORD:?}" "${WUT_KEY_PASSWORD:?}"
else
    # Only for local and prerelease testing. Never use this key for production.
    WUT_KEYSTORE="$PWD/build/test.p12"
    WUT_ALIAS=wut-test
    export WUT_STORE_PASSWORD=android WUT_KEY_PASSWORD=android
    if [[ ! -f "$WUT_KEYSTORE" ]]; then
        keytool -genkeypair -keystore "$WUT_KEYSTORE" -storetype PKCS12 \
            -alias "$WUT_ALIAS" -storepass:env WUT_STORE_PASSWORD -dname 'CN=WutOS test only' \
            -keyalg RSA -keysize 3072 -validity 3650
    fi
fi
"$bt/apksigner" sign --ks "$WUT_KEYSTORE" --ks-key-alias "$WUT_ALIAS" \
    --ks-pass env:WUT_STORE_PASSWORD --key-pass env:WUT_KEY_PASSWORD \
    --out "$stage/WutOS.apk" "$stage/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs "$stage/WutOS.apk"
"$bt/zipalign" -c -p 4 "$stage/WutOS.apk"
mv "$stage/WutOS.apk" build/WutOS.apk
(cd build; sha256sum WutOS.apk | tee WutOS.apk.sha256)
