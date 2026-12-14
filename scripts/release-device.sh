#!/usr/bin/env bash
# Only for the protected release job's fresh hosted emulator.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]
[[ $(adb shell getprop ro.kernel.qemu) == 1 && $(adb shell getprop ro.build.version.sdk) == 35 ]]
identity() {
    local dump first uid
    dump=$(adb shell dumpsys package dev.wut.os)
    first=$(grep -m1 -E '^[[:space:]]*firstInstallTime=[0-9]{4}-' <<< "$dump")
    uid=$(grep -m1 -E '^[[:space:]]*(appId|userId)=[0-9]+' <<< "$dump")
    printf '%s %s\n' "$uid" "$first"
}
verify_bytes() {
    local path hash
    path=$(adb shell pm path dev.wut.os)
    [[ $path == package:/data/app/*/base.apk && $path != *$'\n'* ]]
    hash=$(adb shell sha256sum "${path#package:}")
    [[ ${hash%% *} == "$(sha256sum "$1" | cut -d' ' -f1)" ]]
}
case "$1" in
  before)
    [[ -z $(adb shell pm path dev.wut.os) ]]
    if [[ $UPGRADE == true ]]; then
        adb install build/previous.apk
        verify_bytes build/previous.apk
        identity > build/identity
    fi ;;
  after)
    verify_bytes build/WutOS.apk
    if [[ $UPGRADE == true ]]; then
        identity > build/identity-after
        cmp build/identity build/identity-after
    fi ;;
  *) exit 1 ;;
esac
