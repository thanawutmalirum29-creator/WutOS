#!/usr/bin/env bash
# Exercise the complete shell driver with a synthetic target. No Android guest is used.
set -euo pipefail
FIXTURE=$(mktemp -d "$1/smoke.XXXXXX")
export FIXTURE
export PATH="$FIXTURE:$PATH"
printf '#!/bin/sh\nexit 0\n' > "$FIXTURE/sleep"
cat > "$FIXTURE/adb" <<'SH'
#!/usr/bin/env bash
set -eu
[[ $1 == -s && $2 == synthetic && $3 == shell ]]
shift 3
step=$(<"$FIXTURE/step")
advance() { echo "$((step + 1))" > "$FIXTURE/step"; }
case "$*" in
    'getprop sys.boot_completed'|'getprop ro.hardware.virtual_device') echo 1 ;;
    'getprop ro.product.name') echo wutos_cf_x86_64_phone ;;
    'getprop ro.hardware') echo cutf_cvm ;;
    'getprop ro.product.cpu.abi') echo x86_64 ;;
    'getprop ro.build.type') echo userdebug ;;
    'getprop ro.build.version.sdk') if [[ $FAULT == wrong_api ]]; then echo 36; else echo 37; fi ;;
    getenforce) echo Enforcing ;;
    'pidof com.android.systemui')
        if [[ $FAULT == restart && $step == 3 ]]; then echo 1235; else echo 1234; fi ;;
    'pm path dev.wut.os') echo package:/product/app/WutHome/WutHome.apk ;;
    'pm path dev.wut.browser') echo package:/product/app/WutBrowser/WutBrowser.apk ;;
    'pm path dev.wut.tasks')
        if [[ $FAULT == wrong_tasks ]]; then echo package:/data/app/tasks.apk
        else echo package:/system_ext/app/WutTasks/WutTasks.apk; fi ;;
    'dumpsys package dev.wut.tasks')
        echo '    android.permission.REAL_GET_TASKS: granted=true'
        echo '    android.permission.START_TASKS_FROM_RECENTS: granted=true'
        if [[ $FAULT == task_grant ]]; then echo '    android.permission.REMOVE_TASKS: granted=false'
        else echo '    android.permission.REMOVE_TASKS: granted=true'; fi ;;
    'ime list -a -s') echo dev.wut.os/.WutKeyboard ;;
    'settings --user 0 get secure default_input_method')
        if [[ $FAULT == wrong_ime ]]; then echo other/.IME; else echo dev.wut.os/.WutKeyboard; fi ;;
    'sha256sum /product/'*|'sha256sum /system/'*|'sha256sum /system_ext/'*)
        if [[ $FAULT == guest_digest && $2 == /system_ext/priv-app/SystemUI/SystemUI.apk ]]; then
            echo "bad  $2"
        else
            sha256sum "$FIXTURE/out$2"
        fi ;;
    'cmd package resolve-activity --brief --user 0 -a android.intent.action.VIEW '*)
        if [[ $FAULT == wrong_browser ]]; then echo other/.Browser; else echo dev.wut.browser/.MainActivity; fi ;;
    'cmd package set-home-activity '*) ;;
    'cmd package resolve-activity '*) echo dev.wut.os/.HomeActivity ;;
    'am start -W '*) advance; echo 'Status: ok' ;;
    'cmd statusbar '*)
        echo "$3" >> "$FIXTURE/panels" ;;
    'cmd battery unplug'|'cmd battery set status 3'|'cmd battery set ac 1') ;;
    'cmd battery set level 10'|'cmd battery set status 2'|'input keyevent '*) advance ;;
    'cmd battery reset') echo reset >> "$FIXTURE/resets" ;;
    'dumpsys activity service com.android.systemui/.SystemUIService WutDisplayStartable'|'dumpsys power')
        phases=(BOOTING APP_ACTIVE HOME HOME HOME APP_ACTIVE SCREEN_OFF LOCKED ALWAYS_ON_DISPLAY LOCKED SCREEN_OFF AUTHENTICATING)
        phase=${phases[step]}
        level=100 charging=true power=Awake changing=false changes=$step
        case $step in
            3) level=10 charging=false ;;
            4) level=10 ;;
            6) power=Asleep ;;
            8|10) power=Dozing ;;
        esac
        case "$FAULT/$step" in
            battery/3) level=100 ;;
            disagreement/4) if [[ $2 == power ]]; then level=100; fi ;;
            stale/7) changes=6 ;;
            waking/7) changing=true ;;
            wrong_wake/7) power=Dozing ;;
            wrong_aod/8) power=Asleep ;;
            pulse/8) phase=DOZE_PULSE ;;
            partial/9) phase=LOCKED_OLD ;;
        esac
        if [[ $2 == power ]]; then
            printf 'Power Manager State:\n  mWakefulness=%s\n  mWakefulnessChanging=%s\n  mBatteryLevel=%s\n' "$power" "$changing" "$level"
            echo '  mWakefulness=Awake' # Unrelated group after global state.
        else
            echo "    WutDisplay phase=$phase CHARGING=$charging level=$level changes=$changes"
            if [[ $FAULT != ignored_overlay ]]; then
                tiles=internet,bt,dnd,rotation,ime,battery,flashlight,airplane,alarm,controls,wallet,cast,screenrecord
                if [[ $FAULT == split ]]; then
                    tiles=wifi,bt,cell,dnd,rotation,battery,ime,flashlight,airplane,alarm,controls,wallet,cast,screenrecord
                fi
                echo "    WutDefaults tiles=$tiles autoExpand=false lock=bottom_start:flashlight,bottom_end:camera"
            fi
            shade=CLOSED qs=CLOSED
            case $(tail -1 "$FIXTURE/panels") in
                expand-notifications) shade=OPEN ;;
                expand-settings) qs=OPEN ;;
            esac
            if [[ $FAULT == split && $shade$qs != CLOSEDCLOSED ]]; then shade=OPEN qs=OPEN; fi
            if [[ $FAULT == shade_stuck && $shade == OPEN ]]; then shade=MOVING; fi
            if [[ $FAULT == qs_stuck ]]; then qs=CLOSED; fi
            busy=false
            qs_enabled=true
            if [[ $FAULT == interacting && $shade == OPEN ]]; then busy=true; fi
            if [[ $FAULT == disabled_qs ]]; then qs_enabled=false; fi
            echo "    WutPanel shade=$shade qs=$qs interacting=$busy shadeEnabled=true qsEnabled=$qs_enabled"
        fi ;;
    *) echo "Unexpected adb command $*" >&2; exit 2 ;;
esac
SH
chmod +x "$FIXTURE/adb" "$FIXTURE/sleep"
export FAULT CHECK_INITIAL_DEFAULTS=0 CHECK_INITIAL_IME=0 CHECK_INITIAL_BROWSER=0
for FAULT in none split interacting disabled_qs shade_stuck qs_stuck battery disagreement restart stale waking wrong_wake wrong_aod pulse partial; do
    echo 0 > "$FIXTURE/step"
    : > "$FIXTURE/panels"
    : > "$FIXTURE/resets"
    if bash system/smoke.sh synthetic > "$FIXTURE/result" 2>&1; then
        [[ ( $FAULT == none || $FAULT == split ) && $(<"$FIXTURE/step") == 11 ]]
        [[ $(xargs < "$FIXTURE/panels") == 'collapse expand-notifications collapse expand-settings collapse' ]]
    else
        case $FAULT in
            shade_stuck|qs_stuck|interacting|disabled_qs)
                grep -q 'No stable WutPanel' "$FIXTURE/result"
                [[ $(tail -1 "$FIXTURE/panels") == collapse && ! -s $FIXTURE/resets ]]
                continue ;;
            none|split) cat "$FIXTURE/result" >&2; exit 1 ;;
            restart) grep -q 'SystemUI process changed' "$FIXTURE/result" ;;
            *) grep -q 'No fresh WutDisplay' "$FIXTURE/result" ;;
        esac
    fi
    [[ $(<"$FIXTURE/resets") == reset ]]
done
echo 'Synthetic Cuttlefish smoke driver passed two sequences and rejected thirteen faults.'
bash system/tests/cuttlefish_test.sh
