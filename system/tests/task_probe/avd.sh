#!/usr/bin/env bash
# Hosted CI only. Run an isolated, stock API 37 emulator, never a connected phone.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted && -w /dev/kvm ]]
cd "$(dirname "$0")/../../.."
sdk=${ANDROID_HOME:?}
export PATH="$sdk/platform-tools:$PATH"
export ANDROID_SERIAL=emulator-5560 WUT_SMOKE_TIMEOUT=90
adb start-server
if adb devices | grep -q "^$ANDROID_SERIAL[[:space:]]"; then exit 1; fi
temp=$(mktemp -d)
cleanup() {
    if [[ -n ${pid:-} ]]; then
        kill "$pid" 2>/dev/null || true
        wait "$pid" || true
    fi
    rm -rf -- "$temp"
}
trap cleanup EXIT
# Keep the image revision fixed across SDK repository updates.
curl -fsSL --retry 2 --max-time 300 \
    https://dl.google.com/android/repository/sys-img/android/x86_64-37.0_r06.zip -o "$temp/image.zip"
echo "a80ad9f0f8b487df146df1c1412ee4744ba95dde471b601843b8039616be28d2  $temp/image.zip" | sha256sum -c -
unzip -q "$temp/image.zip" -d "$temp/image"
export ANDROID_AVD_HOME="$temp/avd"
dir="$ANDROID_AVD_HOME/WutProbe37.avd"
mkdir -p "$dir"
cat > "$ANDROID_AVD_HOME/WutProbe37.ini" <<EOF
avd.ini.encoding=UTF-8
path=$dir
target=android-37.0
EOF
cat > "$dir/config.ini" <<EOF
AvdId=WutProbe37
avd.ini.displayname=WutProbe37
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.lcd.density=320
hw.lcd.width=720
hw.lcd.height=1280
hw.keyboard=yes
hw.ramSize=4096
hw.mainKeys=no
hw.gpu.enabled=yes
hw.gpu.mode=software
disk.dataPartition.size=4096M
vm.heapSize=384
image.sysdir.1=$temp/image/x86_64/
tag.id=default
tag.display=Default
PlayStore.enabled=false
showDeviceFrame=no
EOF
"$sdk/emulator/emulator" -avd WutProbe37 -port 5560 -no-window -accel on -no-snapshot \
    -no-boot-anim -no-audio -gpu software -cores 2 -camera-back none -camera-front none -no-metrics &
pid=$!
for attempt in {1..90}; do
    kill -0 "$pid"
    if [[ $(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null || true) == 1 ]]; then break; fi
    sleep 2
done
[[ $(adb shell getprop sys.boot_completed) == 1 && $(adb shell getprop ro.kernel.qemu) == 1 ]]
[[ $(adb shell getprop ro.build.version.sdk) == 37 && $(adb shell getprop ro.product.name) == sdk_phone64_x86_64 ]]
adb shell am wait-for-broadcast-idle
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
    adb shell settings put global "$scale" 0
done
adb install build/WutOS.apk
PYTHONPATH=scripts:system/ota python3 -B - <<'PY'
import guest
import smoke

first = smoke.initial_home()
if "Explore Wut Home" in smoke.labels(first):
    smoke.tap(first)
    smoke.wait_for("Open all apps")
guest.installation(smoke.PACKAGE, smoke.adb("shell", "dumpsys", "package", smoke.PACKAGE).decode())
print("Android 17 Wut Home installation record recognized.")
PY
bash system/tests/task_probe/run.sh --apk "$ANDROID_SERIAL"
PYTHONPATH=scripts python3 -B - <<'PY'
import smoke

smoke.home()
smoke.wait_for("Open all apps")
smoke.check_controls()
if smoke.events():
    raise SystemExit("Android recorded a Wut Home failure")
PY
