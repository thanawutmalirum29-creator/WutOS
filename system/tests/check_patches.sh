#!/usr/bin/env bash
# Exercise both platform patches on a throwaway copy of the four pinned AOSP files.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd -P)
tag=$(sed -n 's/^tag=//p' "$root/cuttlefish.sh")
[[ $tag =~ ^android-[0-9]+\.[0-9]+\.[0-9]+_r[0-9]+$ ]]
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
cd "$tmp"
while read -r digest path; do
    [[ $digest =~ ^[0-9a-f]{64}$ && $path =~ ^(services|packages)/[a-zA-Z0-9/._-]+$ && $path != *..* ]]
    mkdir -p "$(dirname "$path")"
    curl --fail --silent --show-error --retry 3 --max-time 30 \
        "https://android.googlesource.com/platform/frameworks/base/+/refs/tags/$tag/$path?format=TEXT" \
        | base64 --decode > "$path"
done < "$root/upstream.sha256"
bash "$root/patch-framework.sh" "$tmp"
bash "$root/patch-framework.sh" "$tmp"
sha256sum --check --status "$root/patched.sha256"
git apply --reverse "$root/systemui/integrate.patch" "$root/keyboard/initial-ime.patch"
sha256sum --check "$root/upstream.sha256"

# An edited checkout must fail before applying even one patch.
echo '// unrelated change' >> services/core/Android.bp
sha256sum packages/SystemUI/Android.bp services/core/Android.bp > before.sha256
if bash "$root/patch-framework.sh" "$tmp" > rejection.log 2>&1; then
    echo "Unexpected acceptance of an edited framework." >&2
    exit 1
fi
sha256sum --check --status before.sha256
echo "Verified $tag patch application, repeat build, reversal and local edit rejection."

# Check that the actual tag still has our resources, tile specs and Keyguard slots.
curl --fail --silent --show-error --retry 3 --max-time 30 \
    "https://android.googlesource.com/platform/frameworks/base/+/refs/tags/$tag/packages/SystemUI/res/values/config.xml?format=TEXT" \
    | base64 --decode > config.xml
python3 "$root/tests/check_controls.py" config.xml

# Validate the platform members used by the live shade diagnostic at the same Android tag.
curl --fail --silent --show-error --retry 3 --max-time 30 \
    "https://android.googlesource.com/platform/frameworks/base/+/refs/tags/$tag/packages/SystemUI/src/com/android/systemui/shade/domain/interactor/ShadeInteractor.kt?format=TEXT" \
    | base64 --decode > ShadeInteractor.kt
for field in isUserInteracting isShadeEnabled isQsEnabled; do
    grep -Eq "^[[:space:]]*val $field: StateFlow<Boolean>$" ShadeInteractor.kt
done
for field in shadeExpansion qsExpansion; do
    grep -Eq "^[[:space:]]*val $field: Float$" ShadeInteractor.kt
done
echo "Verified $tag notification shade and Quick Settings observation APIs."
