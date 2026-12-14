#!/usr/bin/env bash
# Use a dedicated empty AOSP checkout outside the WutOS repository.
set -euo pipefail
tag=android-17.0.0_r2
manifest_commit=8946a827cad2f74782fc4aa96ce9196e56a40d15
root=$(cd "$(dirname "$0")/.." && pwd -P)
product=wutos_cf_x86_64_phone

fail() { echo "$*" >&2; exit 1; }
case ${1:-} in
    preflight|sync|build|boot|stop) ;;
    *) fail "Usage: bash system/cuttlefish.sh {preflight|sync|build|boot|stop} AOSP_DIR" ;;
esac
[[ $# == 2 && -d $2 ]] || fail "Give an existing AOSP workspace directory."
cd -P "$2"
[[ $PWD != "$root" && $PWD != "$root/"* ]] || fail "Use a separate AOSP workspace."
if [[ $1 == preflight ]]; then
    failed=0
    for cmd in git repo python3 make; do
        command -v "$cmd" || { echo "Missing $cmd"; failed=1; }
    done
    df -h .
    free -h
    if [[ -r /sys/fs/cgroup/memory.max ]]; then
        echo "Memory limit (bytes): $(cat /sys/fs/cgroup/memory.max)"
    fi
    [[ $(uname -sm) == 'Linux x86_64' ]] || { echo 'Use Linux x86_64.'; failed=1; }
    [[ -r /dev/kvm && -w /dev/kvm ]] || { echo 'Cuttlefish needs KVM for boot.'; failed=1; }
    echo 'Plan for at least 400 GB of disk and 64 GB of RAM. See docs/system.md.'
    exit "$failed"
fi

if [[ $1 == sync ]]; then
    [[ -z $(ls -A) ]] || fail "sync requires an empty directory to protect existing checkouts."
    revision=$(git -C "$root" rev-parse HEAD)
    upstream=$(git -C "$root" symbolic-ref -q HEAD || echo refs/heads/main)
    repo init -u https://android.googlesource.com/platform/manifest -b "refs/tags/$tag" \
        --partial-clone --no-use-superproject
    [[ $(git -C .repo/manifests rev-parse HEAD) == "$manifest_commit" ]] ||
        fail "Unexpected platform manifest commit."
    mkdir -p .repo/local_manifests
    python3 - "$root/system/wutos.xml" "$revision" "$upstream" <<'PY'
import sys
import xml.etree.ElementTree as ET
tree = ET.parse(sys.argv[1])
project = tree.find("project")
project.set("revision", sys.argv[2])
project.set("upstream", sys.argv[3])
tree.write(".repo/local_manifests/wutos.xml", encoding="utf-8", xml_declaration=True)
PY
    repo sync -c -j"${SYNC_JOBS:-4}" --fail-fast
    [[ $(git -C vendor/wutos rev-parse HEAD) == "$revision" ]] || fail "Unexpected WutOS commit."
    repo manifest -r -o "$PWD/.repo/wutos-resolved.xml"
    exit
fi

[[ -f vendor/wutos/system/wutos.xml && -f build/envsetup.sh ]] || fail "Sync WutOS first."
[[ $(git -C .repo/manifests rev-parse HEAD) == "$manifest_commit" ]] ||
    fail "Unexpected platform manifest commit."
if [[ $1 == build ]]; then
    browser="$PWD/vendor/wutos/system/browser/WutBrowser.apk"
    browser_args=()
    if [[ -n ${WUT_BROWSER_TAG:-} ]]; then
        browser_args=(--tag "$WUT_BROWSER_TAG")
    fi
    python3 vendor/wutos/scripts/browser-release.py --output "$browser" "${browser_args[@]}"
    [[ -s $browser ]] || fail "Verified Wut Browser release is missing."
    browser_hash=$(sha256sum "$browser" | cut -d' ' -f1)
    bash vendor/wutos/system/patch-framework.sh "$PWD/frameworks/base"
fi
# Upstream shell libraries probe optional, unset build variables.
set +u
source build/envsetup.sh || fail "AOSP envsetup failed."
lunch "$product" cp4a userdebug || fail "Unable to select WutOS."
[[ $TARGET_PRODUCT == "$product" && $TARGET_BUILD_VARIANT == userdebug &&
    $TARGET_RELEASE == cp4a && -n $ANDROID_PRODUCT_OUT && -n $ANDROID_HOST_OUT ]] ||
    fail "Unexpected build target."
case $1 in
    build)
        m -j"${BUILD_JOBS:-4}" droid superimage cvd-host_package
        for path in super.img product/app/WutHome/WutHome.apk product/media/bootanimation.zip; do
            [[ -s $ANDROID_PRODUCT_OUT/$path ]] || fail "Missing image output $path"
        done
        installed="$ANDROID_PRODUCT_OUT/product/app/WutBrowser/WutBrowser.apk"
        [[ -s $installed && $(sha256sum "$installed" | cut -d' ' -f1) == "$browser_hash" ]] ||
            fail "The built browser differs from the verified release."
        ;;
    boot)
        [[ -r /dev/kvm && -w /dev/kvm ]] || fail "KVM unavailable."
        [[ -s $ANDROID_PRODUCT_OUT/super.img ]] || fail "Build this Cuttlefish product first."
        mkdir -p "$ANDROID_PRODUCT_OUT/wutos-cvd"
        HOME="$ANDROID_PRODUCT_OUT/wutos-cvd" "$ANDROID_HOST_OUT/bin/launch_cvd" \
            --system_image_dir="$ANDROID_PRODUCT_OUT" --daemon
        ;;
    stop)
        HOME="$ANDROID_PRODUCT_OUT/wutos-cvd" "$ANDROID_HOST_OUT/bin/stop_cvd"
        ;;
esac
