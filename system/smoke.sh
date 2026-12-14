#!/usr/bin/env bash
# Only for a disposable, initially unlocked WutOS Cuttlefish instance.
set -euo pipefail
[[ $# == 1 || ( $# == 3 && $2 == --boot-only && -d $3 ) ]] ||
    { echo "Usage: bash system/smoke.sh ADB_SERIAL [--boot-only PRODUCT_OUT]" >&2; exit 1; }
[[ -n $1 && $1 != -* ]] || exit 1
serial=$1
device() { timeout 20 adb -s "$serial" shell "$@" | tr -d '\r'; }

# Compare the global PowerManager state and battery reading from one dump.
# A per-display group can have a different wakefulness state.
stable_power() {
    device dumpsys power | awk -v level="$1" '
        /^Power Manager State:$/ {active=1}
        active && $1 ~ /^mWakefulness=/ {wake=$1}
        active && $1 == "mWakefulnessChanging=false" {stable=1}
        active && $1 ~ /^mBatteryLevel=/ {
            if (stable && $1 == ("mBatteryLevel=" level)) print wake
            active=0
        }'
}

wut_dump() {
    device dumpsys activity service com.android.systemui/.SystemUIService WutDisplayStartable |
        awk -v name="Wut$1" '$1 == name {sub(/^[[:space:]]+/, ""); print}'
}

# Resolve the real overlay in the running SystemUI. Never query a user's saved tile list.
check_defaults() {
    local defaults tiles
    defaults=$(wut_dump Defaults)
    tiles='(internet,bt,dnd,rotation,ime,battery|wifi,bt,cell,dnd,rotation,battery,ime)'
    tiles+=',flashlight,airplane,alarm,controls,wallet,cast,screenrecord'
    local expected="^WutDefaults tiles=$tiles autoExpand=false lock=bottom_start:flashlight,bottom_end:camera$"
    [[ $defaults =~ $expected ]] || { echo 'Unexpected SystemUI defaults.' >&2; return 1; }
    echo "$defaults"
}

# On a split display both surfaces may be open. Always close both between commands.
check_panel() {
    local attempt snapshot previous= expected="^WutPanel shade=($2) qs=($3) interacting=false shadeEnabled=true qsEnabled=true$"
    device cmd statusbar "$1"
    for attempt in {1..15}; do
        snapshot=$(wut_dump Panel)
        if [[ $snapshot =~ $expected && $snapshot == "$previous" ]]; then
            [[ $(device pidof com.android.systemui) == "$ui_pid" ]] ||
                { echo 'SystemUI process changed during smoke.' >&2; return 1; }
            echo "$1 $snapshot"
            return 0
        fi
        previous=$snapshot
        sleep 1
    done
    echo "No stable WutPanel match for $1." >&2
    return 1
}

last_changes=0
wait_for_display() {
    local attempt snapshot phase charging level changes power
    local expected="^($1)$"
    local format='^WutDisplay phase=([A-Z_]+) CHARGING=(true|false) level=([0-9]|[1-9][0-9]|100) changes=([1-9][0-9]*)$'
    for attempt in {1..15}; do
        snapshot=$(wut_dump Display)
        if [[ $snapshot =~ $format ]]; then
            phase=${BASH_REMATCH[1]}
            charging=${BASH_REMATCH[2]}
            level=${BASH_REMATCH[3]}
            changes=${BASH_REMATCH[4]}
            if [[ $phase =~ $expected && $charging == "${2:-$charging}" && $level == "${3:-$level}" ]] \
                && (( changes > last_changes )); then
                power=$(stable_power "$level")
                case "$phase/$power" in
                    SCREEN_OFF/mWakefulness=Asleep|SCREEN_OFF/mWakefulness=Dozing|\
                    ALWAYS_ON_DISPLAY/mWakefulness=Dozing|HOME/mWakefulness=Awake|\
                    APP_ACTIVE/mWakefulness=Awake|LOCKED/mWakefulness=Awake|\
                    AUTHENTICATING/mWakefulness=Awake)
                        if [[ $(device pidof com.android.systemui) != "$ui_pid" ]]; then
                            echo 'SystemUI process changed during smoke.' >&2
                            return 1
                        fi
                        last_changes=$changes
                        echo "$snapshot $power"
                        return 0
                        ;;
                esac
            fi
        fi
        sleep 1
    done
    echo "No fresh WutDisplay and stable Android power match for $*." >&2
    return 1
}
for attempt in {1..90}; do
    if [[ $(device getprop sys.boot_completed) == 1 ]]; then break; fi
    sleep 2
done
# Verify the product and virtual hardware before changing any device settings.
[[ $(device getprop sys.boot_completed) == 1 ]]
[[ $(device getprop ro.product.name) == wutos_cf_x86_64_phone ]]
[[ $(device getprop ro.hardware) == cutf_cvm ]]
[[ $(device getprop ro.hardware.virtual_device) == 1 ]]
[[ $(device getprop ro.product.cpu.abi) == x86_64 ]]
[[ $(device getprop ro.build.type) == userdebug ]]
[[ $(device getprop ro.build.version.sdk) == 37 ]]
[[ $(device getenforce) == Enforcing ]]
ui_pid=$(device pidof com.android.systemui)
[[ -n $ui_pid ]]
device pm path dev.wut.os | grep -Fx 'package:/product/app/WutHome/WutHome.apk'
device pm path dev.wut.browser | grep -Fx 'package:/product/app/WutBrowser/WutBrowser.apk'
device pm path dev.wut.tasks | grep -Fx 'package:/system_ext/app/WutTasks/WutTasks.apk'
grants=$(device dumpsys package dev.wut.tasks)
for permission in REAL_GET_TASKS START_TASKS_FROM_RECENTS REMOVE_TASKS; do
    grep -Eq "^[[:space:]]*android[.]permission[.]$permission: granted=true([, ]|$)" <<<"$grants" ||
        { echo "Missing WutTasks permission $permission" >&2; exit 1; }
done
device ime list -a -s | grep -Fx 'dev.wut.os/.WutKeyboard'
if [[ ${CHECK_INITIAL_IME:-${CHECK_INITIAL_DEFAULTS:-0}} == 1 ]]; then
    [[ $(device settings --user 0 get secure default_input_method) == dev.wut.os/.WutKeyboard ]]
    echo 'Wut Keyboard is the initial input method.'
fi
if [[ ${CHECK_INITIAL_BROWSER:-${CHECK_INITIAL_DEFAULTS:-0}} == 1 ]]; then
    for scheme in http https; do
        device cmd package resolve-activity --brief --user 0 -a android.intent.action.VIEW \
            -c android.intent.category.BROWSABLE -d "$scheme://example.invalid/" | grep -F 'dev.wut.browser/'
    done
fi
check_defaults
if [[ ${2:-} == --boot-only ]]; then
    # Check the patched services and SystemUI as well as apps and boot assets.
    # This path must not select Home, send key events or alter the guest battery.
    mapfile -t guest_files < "$(dirname "$0")/product/guest-files.txt"
    for path in "${guest_files[@]}"; do
        [[ $path =~ ^(system|system_ext|product)/[a-zA-Z0-9/._-]+$ && $path != *..* ]] || exit 1
        expected=$(sha256sum "$3/$path")
        observed=$(device sha256sum "/$path")
        [[ ${expected%% *} == "${observed%% *}" ]] || { echo "Guest mismatch: $path" >&2; exit 1; }
        echo "$observed"
    done
    wait_for_display 'HOME|APP_ACTIVE|LOCKED|AUTHENTICATING|SCREEN_OFF|ALWAYS_ON_DISPLAY'
    echo 'WutOS Cuttlefish boot, installed files and SystemUI checks passed.'
    exit 0
fi
device cmd package set-home-activity --user 0 dev.wut.os/.HomeActivity
device cmd package resolve-activity --brief --user 0 \
    -a android.intent.action.MAIN -c android.intent.category.HOME | grep -F 'dev.wut.os/'
device am start -W --user 0 -a android.settings.SETTINGS | grep -F 'Status: ok'
wait_for_display APP_ACTIVE
device am start -W --user 0 -a android.intent.action.MAIN \
    -c android.intent.category.HOME | grep -F 'Status: ok'
wait_for_display HOME

trap 'device cmd statusbar collapse' EXIT
check_panel collapse CLOSED CLOSED
check_panel expand-notifications OPEN 'CLOSED|OPEN'
check_panel collapse CLOSED CLOSED
check_panel expand-settings 'CLOSED|OPEN' OPEN
check_panel collapse CLOSED CLOSED
trap - EXIT

trap 'device cmd battery reset' EXIT
device cmd battery unplug
device cmd battery set status 3
device cmd battery set level 10
wait_for_display 'HOME|APP_ACTIVE' false 10
device cmd battery set ac 1
device cmd battery set status 2
wait_for_display 'HOME|APP_ACTIVE' true 10
device cmd battery reset
trap - EXIT

# Test Android's own power path from a different foreground app, with no keyguard bypass.
device am start -W --user 0 -a android.settings.SETTINGS | grep -F 'Status: ok'
wait_for_display APP_ACTIVE
for cycle in 1 2 3; do
    device input keyevent KEYCODE_SLEEP
    wait_for_display 'SCREEN_OFF|ALWAYS_ON_DISPLAY'
    device input keyevent KEYCODE_WAKEUP
    wait_for_display 'LOCKED|AUTHENTICATING|APP_ACTIVE'
done
echo 'WutOS Cuttlefish home, battery and display smoke passed.'
