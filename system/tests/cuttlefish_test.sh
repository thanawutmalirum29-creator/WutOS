#!/usr/bin/env bash
# Continue the synthetic ADB fixture. Exercise the build and boot proof without
# downloading Android, launching a VM or running commands on a connected phone.
set -euo pipefail
aosp="$FIXTURE/tree"
mkdir -p "$aosp"/{.repo,build,vendor/wutos/{scripts,system/browser}} "$FIXTURE/host/bin"
cp system/{wutos.xml,upstream.sha256,patched.sha256} "$aosp/vendor/wutos/system/"
cp "$FIXTURE/adb" "$FIXTURE/host/bin/adb"
export PIN=$(sed -n 's/^manifest_commit=//p' system/cuttlefish.sh)
cat > "$FIXTURE/git" <<'SH'
#!/bin/bash
case "$*" in
    '-C .repo/manifests rev-parse HEAD') echo "$PIN" ;;
    '-C vendor/wutos rev-parse HEAD') echo synthetic ;;
    '-C vendor/wutos status --porcelain') ;;
    *) exit 1 ;;
esac
SH
chmod +x "$FIXTURE/git"
cat > "$aosp/.repo/wutos-resolved.xml" <<'XML'
<manifest><project path="vendor/wutos" revision="synthetic"/></manifest>
XML
cat > "$aosp/vendor/wutos/scripts/browser-release.py" <<'PY'
from pathlib import Path
import sys
Path(sys.argv[2]).write_bytes(b"verified browser")
PY
echo 'exit 0' > "$aosp/vendor/wutos/system/patch-framework.sh"
cat > "$aosp/build/envsetup.sh" <<'SH'
[[ $TOP == "$PWD" ]] || return 1
lunch() {
    TARGET_PRODUCT=$1 TARGET_RELEASE=$2 TARGET_BUILD_VARIANT=$3
    ANDROID_HOST_OUT="$FIXTURE/host" ANDROID_PRODUCT_OUT="$FIXTURE/out"
}
m() {
    if [[ $* != '-j4 droid superimage cvd-host_package' ]]; then
        [[ $* == '-j4 droid superimage cvd-host_package target-files-package otapackage check_ota_package_signature simulate_ota delta_generator simg2img' ]]
        mkdir -p build/make/target/product/security "$ANDROID_PRODUCT_OUT/obj/PACKAGING/target_files_intermediates"
        echo invalid > build/make/target/product/security/testkey.x509.pem
        touch "$ANDROID_PRODUCT_OUT"/{ota_metadata,ota_metadata.pb,build_fingerprint-wutos_cf_x86_64_phone.txt,wutos_cf_x86_64_phone-ota.zip}
        touch "$ANDROID_PRODUCT_OUT/obj/PACKAGING/target_files_intermediates/wutos_cf_x86_64_phone-target_files.zip"
        touch "$ANDROID_HOST_OUT/bin"/{check_ota_package_signature,simulate_ota,delta_generator,simg2img}
    fi
    for tool in launch_cvd stop_cvd; do
        echo 'exit 1' > "$ANDROID_HOST_OUT/bin/$tool"
        chmod +x "$ANDROID_HOST_OUT/bin/$tool"
    done
    mkdir -p "$ANDROID_PRODUCT_OUT/product"/{media,app/WutHome,app/WutBrowser}
    cd "$ANDROID_PRODUCT_OUT"
    mkdir -p system/framework system_ext/priv-app/SystemUI system_ext/app/WutTasks
    for file in super.img boot.img init_boot.img vendor_boot.img vbmeta.img vbmeta_system.img \
        system/framework/services.jar system_ext/priv-app/SystemUI/SystemUI.apk \
        system_ext/app/WutTasks/WutTasks.apk product/app/WutHome/WutHome.apk product/media/{bootanimation,bootanimation-dark}.zip; do
        echo "$file" > "$file"
    done
    cp "$TOP/vendor/wutos/system/browser/WutBrowser.apk" product/app/WutBrowser/WutBrowser.apk
    if [[ $FAULT == bad_import ]]; then echo changed >> product/app/WutBrowser/WutBrowser.apk; fi
    cd "$TOP"
}
SH
export TOP=/unrelated BUILD_JOBS=4 CHECK_INITIAL_IME=1
echo 1 > "$FIXTURE/step"
: > "$FIXTURE/panels"
: > "$FIXTURE/resets"
driver() { bash system/cuttlefish.sh "$1" "$aosp" "${@:2}" > "$FIXTURE/result" 2>&1; }
verify() { driver verify-boot synthetic; }
evidence="$aosp/.repo/wutos-build.sha256"
export FAULT=none
driver build || { cat "$FIXTURE/result" >&2; exit 1; }
verify || { cat "$FIXTURE/result" >&2; exit 1; }
grep -q 'Verified boot of WutOS synthetic' "$FIXTURE/result"
grep -q 'Wut Keyboard is the initial input method' "$FIXTURE/result"
[[ $(<"$FIXTURE/step") == 1 && ! -s $FIXTURE/resets && ! -s $FIXTURE/panels ]]
export CHECK_INITIAL_BROWSER=1
verify || { cat "$FIXTURE/result" >&2; exit 1; }
for FAULT in wrong_api wrong_ime wrong_browser guest_digest ignored_overlay task_grant wrong_tasks; do
    if verify; then echo "Accepted guest fault $FAULT" >&2; exit 1; fi
done
FAULT=none
if driver verify-ota; then echo 'Accepted missing OTA record' >&2; exit 1; fi
grep -q 'Run build-ota first' "$FIXTURE/result"
if driver build-ota; then echo 'Accepted unknown OTA certificate' >&2; exit 1; fi
grep -q 'Expected the pinned Android 17 Cuttlefish test certificate' "$FIXTURE/result"
[[ ! -e "$aosp/.repo/wutos-ota.sha256" ]]
echo 'Cuttlefish OTA guard rejected a missing record and unknown test certificate.'
cp "$evidence" "$FIXTURE/reference"
sed -i '/super.img/d' "$evidence"
if verify; then echo 'Accepted incomplete build record' >&2; exit 1; fi
cp "$FIXTURE/reference" "$evidence"
echo 'changed' >> "$FIXTURE/out/super.img"
if verify; then echo 'Accepted changed super.img' >&2; exit 1; fi
grep -q 'super.img' "$FIXTURE/result"
FAULT=bad_import
if driver build; then echo 'Accepted modified Browser' >&2; exit 1; fi
grep -q 'differs from the verified release' "$FIXTURE/result"
[[ ! -e $evidence ]]
sed -i 's/synthetic/unrelated/' "$aosp/.repo/wutos-resolved.xml"
if driver build; then echo 'Accepted changed source revision' >&2; exit 1; fi
grep -q 'differs from the resolved manifest' "$FIXTURE/result"
echo 'Synthetic build and read-only boot verification passed. Rejected eleven faults.'
