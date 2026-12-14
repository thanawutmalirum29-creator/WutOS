#!/usr/bin/env bash
# Use a dedicated empty AOSP checkout outside the WutOS repository.
set -euo pipefail
tag=android-17.0.0_r2
manifest_commit=8946a827cad2f74782fc4aa96ce9196e56a40d15
root=$(cd "$(dirname "$0")/.." && pwd -P)
product=wutos_cf_x86_64_phone

fail() { echo "$*" >&2; exit 1; }
case ${1:-} in
    preflight|sync|build|boot|stop) [[ $# == 2 ]] || fail "Expected AOSP_DIR only." ;;
    verify-boot) [[ $# == 3 && -n $3 ]] || fail "Expected AOSP_DIR and ADB_SERIAL." ;;
    *) fail "Usage: bash system/cuttlefish.sh {preflight|sync|build|boot|verify-boot|stop} AOSP_DIR [ADB_SERIAL]" ;;
esac
[[ -d $2 ]] || fail "Give an existing AOSP workspace directory."
cd -P "$2"
[[ $PWD != "$root" && $PWD != "$root/"* ]] || fail "Use a separate AOSP workspace."
if [[ $1 == preflight ]]; then
    failed=0
    for cmd in git repo python3 make java sha256sum; do
        command -v "$cmd" || { echo "Missing $cmd"; failed=1; }
    done
    sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
    for tool in aapt zipalign apksigner; do
        [[ -n $sdk && -x $sdk/build-tools/36.0.0/$tool ]] ||
            { echo "Missing Android SDK Build Tools 36.0.0 $tool"; failed=1; }
    done
    df -h .
    free -h
    disk=$(df -B1 --output=avail . | tail -n 1)
    memory=$(awk '/^MemTotal:/ {printf "%.0f", $2 * 1024}' /proc/meminfo)
    if [[ -r /sys/fs/cgroup/memory.max ]]; then
        limit=$(< /sys/fs/cgroup/memory.max)
        echo "Memory limit (bytes): $limit"
        if [[ $limit != max ]] && (( limit < memory )); then memory=$limit; fi
    fi
    (( disk >= 400000000000 )) || { echo 'Less than 400 GB free for a fresh checkout and build.'; failed=1; }
    (( memory >= 64000000000 )) || { echo 'Less than 64 GB RAM available to the build.'; failed=1; }
    [[ $(uname -sm) == 'Linux x86_64' ]] || { echo 'Use Linux x86_64.'; failed=1; }
    [[ -r /dev/kvm && -w /dev/kvm ]] || { echo 'Cuttlefish needs KVM for boot.'; failed=1; }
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
evidence="$PWD/.repo/wutos-build.sha256"
if [[ $1 != stop ]]; then
    revision=$(git -C vendor/wutos rev-parse HEAD)
    python3 - "$revision" <<'PY'
import sys
import xml.etree.ElementTree as ET

manifest = ET.parse(".repo/wutos-resolved.xml")
projects = manifest.findall("project[@path='vendor/wutos']")
if len(projects) != 1 or projects[0].get("revision") != sys.argv[1]:
    sys.exit("vendor/wutos differs from the resolved manifest.")
PY
    changes=$(git -C vendor/wutos status --porcelain)
    [[ -z $changes ]] || fail "Build from a clean vendor/wutos checkout."
fi
if [[ $1 == build ]]; then
    # Invalidate a previous build before touching any inputs or outputs.
    rm -f "$evidence"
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
# An inherited TOP can silently redirect lunch to another AOSP checkout.
export TOP="$PWD"
set +u
source build/envsetup.sh || fail "AOSP envsetup failed."
lunch "$product" cp4a userdebug || fail "Unable to select WutOS."
[[ $TARGET_PRODUCT == "$product" && $TARGET_BUILD_VARIANT == userdebug &&
    $TARGET_RELEASE == cp4a && -n $ANDROID_PRODUCT_OUT && -n $ANDROID_HOST_OUT ]] ||
    fail "Unexpected build target."

# Compute this list from fixed paths every time. An incomplete record must fail
# even if every remaining line would pass sha256sum --check.
build_hashes() {
    sha256sum .repo/wutos-resolved.xml vendor/wutos/system/{upstream,patched}.sha256
    (
        mapfile -t guest_files < "$root/system/product/guest-files.txt"
        cd "$ANDROID_PRODUCT_OUT"
        for path in super.img boot.img init_boot.img vendor_boot.img vbmeta.img vbmeta_system.img \
            "${guest_files[@]}"; do
            [[ -s $path ]] || fail "Missing image output $path"
            sha256sum "$path"
        done
    )
    (
        cd "$ANDROID_HOST_OUT"
        for tool in bin/{launch_cvd,stop_cvd,adb}; do
            [[ -x $tool ]] || fail "Missing Cuttlefish host tool $tool"
            sha256sum "$tool"
        done
    )
}
if [[ $1 == boot || $1 == verify-boot ]]; then
    [[ -s $evidence ]] || fail "No successful WutOS build recorded. Run build first."
    build_hashes | diff -u "$evidence" -
fi
case $1 in
    build)
        m -j"${BUILD_JOBS:-4}" droid superimage cvd-host_package
        installed="$ANDROID_PRODUCT_OUT/product/app/WutBrowser/WutBrowser.apk"
        [[ -s $installed && $(sha256sum "$installed" | cut -d' ' -f1) == "$browser_hash" ]] ||
            fail "The built browser differs from the verified release."
        build_hashes > "$evidence.tmp"
        mv "$evidence.tmp" "$evidence"
        echo "Built WutOS $revision. Keep $evidence with the resolved manifest."
        ;;
    boot)
        [[ -r /dev/kvm && -w /dev/kvm ]] || fail "KVM unavailable."
        mkdir -p "$ANDROID_PRODUCT_OUT/wutos-cvd"
        HOME="$ANDROID_PRODUCT_OUT/wutos-cvd" "$ANDROID_HOST_OUT/bin/launch_cvd" \
            --system_image_dir="$ANDROID_PRODUCT_OUT" --daemon
        echo "Run verify-boot with this guest's ADB serial to confirm Android startup."
        ;;
    verify-boot)
        PATH="$ANDROID_HOST_OUT/bin:$PATH" bash "$root/system/smoke.sh" "$3" --boot-only "$ANDROID_PRODUCT_OUT"
        echo "Verified boot of WutOS $revision using $(sha256sum "$evidence")"
        ;;
    stop)
        HOME="$ANDROID_PRODUCT_OUT/wutos-cvd" "$ANDROID_HOST_OUT/bin/stop_cvd"
        ;;
esac
