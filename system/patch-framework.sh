#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd -P)
[[ $# == 1 && -d $1 ]] || { echo 'Expected path to AOSP frameworks/base.' >&2; exit 1; }
cd -P "$1"
if sha256sum --check --status "$root/patched.sha256"; then
    echo "WutOS framework patches already verified."
    exit 0
fi
# A mixed checkout or unrelated local edits must not be patched by guessing.
sha256sum --check "$root/upstream.sha256"
patches=("$root/systemui/integrate.patch" "$root/keyboard/initial-ime.patch")
git apply --check "${patches[@]}"
git apply "${patches[@]}"
sha256sum --check "$root/patched.sha256"
