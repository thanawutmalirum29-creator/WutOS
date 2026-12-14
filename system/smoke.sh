#!/usr/bin/env bash
# Only for a disposable, initially unlocked WutOS Cuttlefish instance.
set -euo pipefail
[[ $# == 1 ]] || { echo "Usage: bash system/smoke.sh ADB_SERIAL" >&2; exit 1; }
serial=$1
device() { timeout 20 adb -s "$serial" shell "$@" | tr -d '\r'; }
wait_for_display() {
    local attempt
    for attempt in {1..15}; do
        if device dumpsys activity service com.android.systemui/.SystemUIService \
            WutDisplayStartable | grep -E "WutDisplay .*$1"; then return 0; fi
        sleep 1
    done
    echo "WutDisplay did not report $1." >&2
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
[[ $(device getenforce) == Enforcing ]]
ui_pid=$(device pidof com.android.systemui)
[[ -n $ui_pid ]]
device pm path dev.wut.os | grep -F '/product/app/WutHome/'
device pm path dev.wut.browser | grep -F '/product/app/WutBrowser/'
device ime list -a -s | grep -Fx 'dev.wut.os/.WutKeyboard'
if [[ ${CHECK_INITIAL_DEFAULTS:-0} == 1 ]]; then
    [[ $(device settings --user 0 get secure default_input_method) == dev.wut.os/.WutKeyboard ]]
    for scheme in http https; do
        device cmd package resolve-activity --brief --user 0 -a android.intent.action.VIEW \
            -c android.intent.category.BROWSABLE -d "$scheme://example.invalid/" | grep -F 'dev.wut.browser/'
    done
fi
device cmd package set-home-activity --user 0 dev.wut.os/.HomeActivity
device cmd package resolve-activity --brief --user 0 \
    -a android.intent.action.MAIN -c android.intent.category.HOME | grep -F 'dev.wut.os/'
device am start -W --user 0 -a android.settings.SETTINGS | grep -F 'Status: ok'
wait_for_display 'phase=APP_ACTIVE'
device am start -W --user 0 -a android.intent.action.MAIN \
    -c android.intent.category.HOME | grep -F 'Status: ok'
wait_for_display 'phase=HOME'

trap 'device cmd battery reset' EXIT
device cmd battery unplug
device cmd battery set status 3
device cmd battery set level 10
wait_for_display 'CHARGING=false'
device cmd battery set ac 1
device cmd battery set status 2
wait_for_display 'CHARGING=true'
device cmd battery reset
trap - EXIT

# Test Android's own power path from a different foreground app, with no keyguard bypass.
device am start -W --user 0 -a android.settings.SETTINGS | grep -F 'Status: ok'
wait_for_display 'phase=APP_ACTIVE'
for cycle in 1 2 3; do
    device input keyevent KEYCODE_SLEEP
    wait_for_display 'phase=(SCREEN_OFF|ALWAYS_ON_DISPLAY)'
    device dumpsys power | grep -E 'mWakefulness=(Asleep|Dozing)'
    device input keyevent KEYCODE_WAKEUP
    wait_for_display 'phase=(LOCKED|AUTHENTICATING|APP_ACTIVE)'
    [[ $(device pidof com.android.systemui) == "$ui_pid" ]]
done
echo 'WutOS Cuttlefish home, battery and display smoke passed.'
