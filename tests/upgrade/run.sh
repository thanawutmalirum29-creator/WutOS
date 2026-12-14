#!/usr/bin/env bash
# Fresh emulators only. Build local versions under one throwaway signer, with no release inputs.
set -euo pipefail
cd "$(dirname "$0")/../.."
[[ $# == 1 && ( $1 == --build-only || $1 == --device ) ]] || {
    echo "Usage: bash tests/upgrade/run.sh --build-only|--device" >&2
    exit 2
}
[[ ${RELEASE:-false} == false && -z ${WUT_KEYSTORE:-} && -z ${WUT_KEYSTORE_B64:-} &&
    -z ${WUT_STORE_PASSWORD:-} && -z ${WUT_KEY_PASSWORD:-} && ${WUT_UNSIGNED_ONLY:-false} == false ]] || {
    echo 'Run this fixture outside the signing environment.' >&2
    exit 1
}

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
bt="$sdk/build-tools/36.0.0"
api="$sdk/platforms/android-36/android.jar"
adb="$sdk/platform-tools/adb"
baseline=37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c
target=dev.wut.os
fixture=dev.wut.os.upgrade.test
umask 077
mkdir -p build
tmp=$(mktemp -d "$PWD/build/upgrade.XXXXXXXX")
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp"/{previous,current,classes}
# A hosted checkout may have only one commit. Never execute scripts from a fetched tree.
repo=.
if ! git cat-file -e "$baseline^{commit}" 2>/dev/null; then
    repo="$tmp/repo"
    git init -q --bare "$repo"
    git -C "$repo" fetch -q --depth=1 --no-tags https://github.com/thanawutmalirum29-creator/WutOS.git "$baseline"
fi
git -C "$repo" archive "$baseline" apps/launcher | tar -x -C "$tmp/previous"
mkdir "$tmp/current/apps"
cp -R apps/launcher "$tmp/current/apps/"
for tree in previous current; do
    mkdir "$tmp/$tree/scripts"
    cp scripts/build.sh "$tmp/$tree/scripts/"
done
bash "$tmp/previous/scripts/build.sh"
export WUT_KEYSTORE="$tmp/previous/build/test.p12" WUT_ALIAS=wut-test
export WUT_STORE_PASSWORD=android WUT_KEY_PASSWORD=android
bash "$tmp/current/scripts/build.sh"
old="$tmp/previous/build/WutOS.apk"
new="$tmp/current/build/WutOS.apk"
# Generate a local test successor with a higher patch and code. Never publish it.
mkdir -p "$tmp"/{assets,next/apps,next/scripts,gen,target-classes}
cp -R apps/launcher "$tmp/next/apps/"
cp scripts/build.sh "$tmp/next/scripts/"
python3 - "$tmp/next/apps/launcher/AndroidManifest.xml" <<'PYTHON'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
path = Path(sys.argv[1])
tree = ET.parse(path)
root = tree.getroot()
namespace = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', namespace)
code = '{' + namespace + '}versionCode'
name = '{' + namespace + '}versionName'
major, minor, patch = root.get(name).split('.')
root.set(name, f"{major}.{minor}.{int(patch) + 1}")
root.set(code, str(int(root.get(code)) + 1))
tree.write(path, encoding='utf-8')
PYTHON
bash "$tmp/next/scripts/build.sh"
next="$tmp/assets/next.apk"
cp "$tmp/next/build/WutOS.apk" "$next"
# Compile against target classes but include only instrumentation bytecode in the test dex.
"$bt/aapt2" compile --dir apps/launcher/res -o "$tmp/res.zip"
"$bt/aapt2" link -I "$api" --manifest apps/launcher/AndroidManifest.xml \
    --java "$tmp/gen" -o "$tmp/resources.apk" "$tmp/res.zip"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$api" \
    -classpath "$bt/core-lambda-stubs.jar" -d "$tmp/target-classes" \
    apps/launcher/src/dev/wut/os/*.java "$tmp/gen/dev/wut/os/R.java"
testapk="$tmp/fixture.apk"
"$bt/aapt2" link -I "$api" --manifest tests/upgrade/AndroidManifest.xml -A "$tmp/assets" -o "$tmp/test.apk"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:all,-options -bootclasspath "$api" \
    -classpath "$bt/core-lambda-stubs.jar:$tmp/target-classes" -d "$tmp/classes" tests/upgrade/*.java
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
"$bt/d8" --min-api 26 --lib "$api" --output "$tmp" "$tmp/classes.jar"
(cd "$tmp" && zip -q -X test.apk classes.dex)
"$bt/zipalign" -f -p 4 "$tmp/test.apk" "$tmp/aligned.apk"
"$bt/apksigner" sign --ks "$WUT_KEYSTORE" --ks-pass env:WUT_STORE_PASSWORD \
    --out "$testapk" "$tmp/aligned.apk"
certificate() {
    "$bt/apksigner" verify --print-certs "$1" | awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}'
}
signer=$(certificate "$old")
[[ $signer =~ ^[a-f0-9]{64}$ && $(certificate "$new") == "$signer" && $(certificate "$next") == "$signer" && $(certificate "$testapk") == "$signer" ]]
echo "Same isolated test signer for $baseline and current launcher: $signer"
if [[ $1 == --build-only ]]; then exit 0; fi

# Bind every command to the same emulator, including cleanup. Refuse retained user data.
serial=$("$adb" get-serialno)
[[ $serial =~ ^emulator-[0-9]+$ ]]
export ANDROID_SERIAL="$serial"
[[ $("$adb" shell getprop ro.kernel.qemu) == 1 && $("$adb" shell am get-current-user) == 0 ]]
packages=$("$adb" shell pm list packages -u)
grep -Fxq package:android <<< "$packages"
if grep -Fxq -e "package:$target" -e "package:$fixture" <<< "$packages"; then
    echo 'Use a fresh emulator without WutOS or the test package.' >&2
    exit 1
fi
verify_bytes() {
    local path digest
    path=$("$adb" shell pm path "$1")
    [[ $path == package:/data/app/*/base.apk && $path != *$'\n'* ]]
    digest=$("$adb" shell sha256sum "${path#package:}")
    [[ ${digest%% *} == "$(sha256sum "$2" | cut -d' ' -f1)" ]]
}
exercise() {
    "$adb" shell am instrument -w -r -e phase "$1" "$fixture/.Retention" | tee "$tmp/result"
    grep -Fq "$2 Home, folder, dock" "$tmp/result"
    grep -Fq 'INSTRUMENTATION_CODE: -1' "$tmp/result"
}
"$adb" install "$old"
verify_bytes "$target" "$old"
"$adb" install -t "$testapk"
verify_bytes "$fixture" "$testapk"
exercise seed Seeded
# The CI artifact was built in an independent job, under another test certificate.
# Require an actual signer rejection and read the original data before replacing it.
if [[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]; then
    other=$(certificate build/WutOS.apk)
    [[ $other =~ ^[a-f0-9]{64}$ && $other != "$signer" ]]
    if "$adb" install -r build/WutOS.apk > "$tmp/rejection" 2>&1; then
        echo "Unexpected cross-signer replacement" >&2
        exit 1
    fi
    cat "$tmp/rejection"
    grep -q INSTALL_FAILED_UPDATE_INCOMPATIBLE "$tmp/rejection"
    verify_bytes "$target" "$old"
    exercise unchanged Retained
fi
"$adb" install -r "$new"
verify_bytes "$target" "$new"
exercise verify Retained
# On failure leave the disposable emulator intact for diagnosis.
verify_bytes "$fixture" "$testapk"
verify_bytes "$target" "$new"
if [[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]; then
    self_check() {
        "$adb" shell am instrument -w -r -e phase "$1" "$fixture/dev.wut.os.SelfUpdate" | tee "$tmp/result"
        grep -Fq "Self-update $1 passed" "$tmp/result"
        grep -Fq 'INSTRUMENTATION_CODE: -1' "$tmp/result"
    }
    self_check denied
    "$adb" shell pm grant "$target" android.permission.POST_NOTIFICATIONS
    self_check allowed
    PYTHONPATH=scripts python3 tests/upgrade/approve.py "$next"
    verify_bytes "$target" "$next"
    self_check confirm
    exercise verify Retained
    verify_bytes "$fixture" "$testapk"
    verify_bytes "$target" "$next"
fi
"$adb" uninstall "$fixture"
"$adb" uninstall "$target"
