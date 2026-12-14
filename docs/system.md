# WutOS System Edition · Cuttlefish

This is an experimental product definition for an Android virtual phone. It builds from AOSP source in a separate tree. The APK release runs on an existing Android device. Its lock and ambient previews have no authority over Keyguard, authentication or panel power.

## Baseline and integration

On 2026-12-13 the upstream [latest release manifest](https://android.googlesource.com/platform/manifest/+/refs/heads/android-latest-release/default.xml) named `android17-qpr2-release`. We chose [android-17.0.0_r2](https://android.googlesource.com/platform/manifest/+/refs/tags/android-17.0.0_r2/default.xml) to keep builds on a fixed release. Its manifest commit is `8946a827cad2f74782fc4aa96ce9196e56a40d15`, [build ID](https://android.googlesource.com/platform/build/+/refs/tags/android-17.0.0_r2/core/build_id.mk) is `CP4A.261205.010` and [aosp_current resolves to cp4a](https://android.googlesource.com/platform/build/release/+/refs/tags/android-17.0.0_r2/release_config_map.textproto). Review Android Security Bulletins, tag provenance and component changes before updating these pins.

- `system/wutos.xml` adds this repository at `vendor/wutos`. The sync helper replaces the branch revision with the invoking commit and records the resolved manifest. Use a published branch or a merged commit. Uncommitted edits stay outside the build.
- `system/product` inherits the [x86_64 phone](https://android.googlesource.com/device/google/cuttlefish/+/refs/tags/android-17.0.0_r2/vsoc_x86_64/phone/aosp_cf.mk). It adds Wut Home as an SDK-only product app. [Quickstep](https://android.googlesource.com/platform/build/+/refs/tags/android-17.0.0_r2/target/product/handheld_system_ext.mk) stays installed for Recents and gesture support. Home is selected via Android's default-app UI or the disposable guest test below. Android Settings, Provision and the emergency, alarm and telephony paths stay intact.
- `system/boot` renders a two-color W in 14 small PNGs. The [AOSP player](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/cmds/bootanimation/BootAnimation.cpp) can interrupt either part and checks for exit during the still-frame pause. The two product paths cover light and dark boot. A boot animation APEX or a product file override can take precedence. Verify the actual screen on first boot.
- `system/overlay` adjusts the [small clock margin](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/keyguard/ui/viewmodel/KeyguardClockViewModel.kt) and [wireless charge animation](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/charging/WirelessChargingLayout.java) through existing resources. A powered-off charger UI needs a device-specific health HAL and bootloader path.
- `system/systemui/integrate.patch` adds a source filegroup to [SystemUI-core](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/Android.bp) and a Dagger module to [ReferenceSystemUIModule](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/dagger/ReferenceSystemUIModule.java). The build applies it and the IME patch together. `system/patch-framework.sh` verifies SHA-256 for all four upstream files before and after patching and accepts an already verified tree. For a source-level test, `bash system/tests/check_patches.sh` downloads just those files from the pinned tag into a temporary directory, exercises repeat application and reversal, and checks rejection of an edited checkout. System CI runs it after the offline suite. A successful patch check still requires a separate Soong build and boot test. Both patches affect this checkout. Reverse them before switching products or syncing another baseline.

```bash
git -C "$AOSP/frameworks/base" apply --reverse \
    "$AOSP/vendor/wutos/system/systemui/integrate.patch" \
    "$AOSP/vendor/wutos/system/keyboard/initial-ime.patch"
```

## Initial keyboard and browser

The product ships `dev.wut.os/.WutKeyboard` in Wut Home. [InputMethodManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/inputmethod/InputMethodManagerService.java) normally chooses among [enabled system keyboards](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/inputmethod/InputMethodInfoUtils.java). Declaring another default in IME metadata would leave selection dependent on list order. The small service patch checks for the WutOS product, owner 0, incomplete setup, unlocked storage, normal boot, no enabled or selected keyboards, no saved default-device choice, and an installed non-auxiliary system Wut keyboard. It lets Android restore all normal fallbacks, appends the candidate, checks enablement and rechecks selection before using Android's existing selection method. No changes to app privileges, credential entry or Device Policy.

[Direct Boot filters unavailable IMEs](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/inputmethod/RawInputMethodMap.java) and [pre-unlock settings are volatile](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/inputmethod/SecureSettingsWrapper.java). The stock fallback handles early boot. Setup or restore that has already selected another IME takes precedence. Check first-unlock ordering on a fresh image. After changing the IME in Settings, reboot and check the persisted choice. There is no startup loop or APK-side default assignment.

The build calls `scripts/browser-release.py` for the latest verified stable Wut Browser. For a repeat build, set `WUT_BROWSER_TAG` to a verified release tag and record the emitted SHA-256 and signer. An incompatible or unverified APK stops the build. The [Soong preprocessed import](https://android.googlesource.com/platform/build/soong/+/refs/tags/android-17.0.0_r2/java/app_import.go) implies PRESIGNED. It validates the package and alignment, copies the APK into `/product/app/WutBrowser/` and retains the upstream signer. The build compares the staged and installed hashes. No privileged allowlist, platform re-signing or APK modification is used.

The framework overlay supplies `dev.wut.browser` as [config_defaultBrowser](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/core/res/res/values/config.xml). Android's [role controller](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/tags/android-17.0.0_r2/PermissionController/role-controller/java/com/android/role/controller/service/RoleControllerServiceImpl.java) retains valid existing holders and requires a [qualifying exported handler for general web links](https://android.googlesource.com/platform/packages/modules/Permission/+/refs/tags/android-17.0.0_r2/PermissionController/role-controller/java/com/android/role/controller/behavior/BrowserRoleBehavior.java). The inspected v0.1.8 APK passes Soong's prebuilt checker but lacks the required web intent filter. The subsequent stable v0.1.9 and v0.2.0 APKs also lack that filter. All three can be launched explicitly on devices with an active Android WebView. Test default links with an eligible signed release before claiming role support. The Android 17 browser role may grant a preinstalled holder requested coarse and fine location permissions. WutOS does not grant runtime permissions itself. Check revocation in Android Settings and independent site consent before distribution.

## Display and security boundaries

[CoreStartable](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/pods/src/api/CoreStartable.kt) starts the process-scoped observer. Once Android signals boot completion, a single collector combines [wakefulness](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/power/domain/interactor/PowerInteractor.kt), [Doze and bouncer](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/keyguard/domain/interactor/KeyguardInteractor.kt), [Keyguard transitions](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/keyguard/domain/interactor/KeyguardTransitionInteractor.kt), Home task type and battery callbacks. The controller records the phase, charging flag, battery percentage and change count in memory. Charging and level come from one callback. A level of `-1` means the first reading is pending. Duplicate snapshots leave the counter unchanged.

Sleep takes precedence over dismissal. While asleep, [DozeMachine](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/doze/DozeMachine.java) can still illuminate the display. The observer maps every [Doze state](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/keyguard/shared/model/DozeStateModel.kt) explicitly. Starting to wake supersedes these phases immediately.

| Android Doze state while asleep | WutDisplay phase |
| --- | --- |
| AOD, docked AOD, minimum mode | `ALWAYS_ON_DISPLAY` |
| Pulse, bright pulse, pulse without UI, authentication UI pulse | `DOZE_PULSE` |
| Initializing, AOD pausing, pulse requested or ending | `DOZE_TRANSITION` |
| AOD paused, ordinary Doze, suspended triggers, uninitialized or finished | `SCREEN_OFF` |

This is a diagnostic view. It never decides whether to grant access or draw sensitive content. After a SystemUI restart Home classification waits for a foreground task callback. Occlusion, an open shade, pulses, split screen and alternate displays can make this conservative approximation differ from actual focus, physical display state or authorization. The observer records no package names, notification text, passwords or biometrics. It runs no timer, acquires no wake lock and sends no network requests.

The following source boundaries were inspected at the release tag. Keep these policies upstream while extending Wut UI.

| Path in AOSP | Responsibility |
| --- | --- |
| [WindowManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/wm/WindowManagerService.java) | Window policy, focus, display and lock visibility |
| [PowerManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/power/PowerManagerService.java) and [DisplayPowerController](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/display/DisplayPowerController.java) | Actual sleep, wake, brightness and display readiness |
| [DozeMachine](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/packages/SystemUI/src/com/android/systemui/doze/DozeMachine.java) | Ambient mode, pulses, sensors and low-power behavior |
| [BiometricService](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/biometrics/BiometricService.java) | Sensor authentication and lockout |
| [Hardware Composer](https://android.googlesource.com/platform/hardware/interfaces/+/refs/tags/android-17.0.0_r2/graphics/composer/aidl/android/hardware/graphics/composer3/IComposer.aidl) | Composition HAL beneath SurfaceFlinger |

ART, Linux, Package Manager, input routing, LMKD, SELinux and AVB remain upstream. Preserve upstream licenses and notices. Review derivative and kernel-source distribution obligations before sharing an image.

## Build and run

Use a dedicated Linux x86_64 host. Plan at least 400 GB free disk, 64 GB RAM and additional space for build artifacts. Install [AOSP prerequisites and Repo](https://source.android.com/docs/setup/start/requirements), KVM and [Cuttlefish host packages and groups](https://android.googlesource.com/device/google/cuttlefish/+/refs/tags/android-17.0.0_r2/README.md). Provide Android SDK Build Tools 36.0.0 via `ANDROID_HOME` or `ANDROID_SDK_ROOT` for browser verification. Restrict the guest's WebRTC and ADB ports to the private test host. Run builds under an unprivileged account. Only build trusted revisions on a dedicated runner. No signing keys are needed for this userdebug target.

Run from a clean, published WutOS checkout. Set `AOSP` to an empty directory on the build volume. Preflight checks the SDK tools used to verify the Browser, Repo, Java, available disk, RAM including the cgroup v2 limit and KVM. Its capacity checks apply to a fresh checkout.

```bash
bash system/check.sh
export AOSP=/work/android/wutos-r2
mkdir -p "$AOSP"
bash system/cuttlefish.sh preflight "$AOSP"
bash system/cuttlefish.sh sync "$AOSP"
BUILD_JOBS=8 bash system/cuttlefish.sh build "$AOSP"
bash system/cuttlefish.sh boot "$AOSP"
adb devices -l
# Set SERIAL to this guest's ADB serial, then check the boot before changing any roles.
bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"
```

The target is `lunch wutos_cf_x86_64_phone cp4a userdebug`. If the network interrupts synchronization after the local manifest was written, resume inside the AOSP directory with `repo sync -c -j4 --fail-fast`. Verify the WutOS SHA and run `repo manifest -r -o "$PWD/.repo/wutos-resolved.xml"` before building.

The build checks the clean `vendor/wutos` revision against the resolved manifest and sets `TOP` to this AOSP tree. A successful build writes `.repo/wutos-build.sha256` after verifying the Browser import. It records the resolved manifest, patch manifests, boot, vendor boot, init boot, super and verified boot images, [six installed files](../system/product/guest-files.txt), launcher, stop tool and ADB. Keep the two manifests, hash record, patches, build log, host package and guest output together. Both `boot` and `verify-boot` re-compute the full list and fail if an input or hash is missing or changed. Rebuild if necessary. The record is a local consistency check. It provides no signing authority or remote attestation.

`boot` starts Cuttlefish. The separate `verify-boot` command waits for Android boot completion on the specified serial, checks the API 37 x86_64 userdebug product and enforcing SELinux, then compares the guest's services.jar, SystemUI, Wut Home, Wut Browser and both boot animations against the build. It requires a live WutDisplay observation consistent with PowerManager and a stable SystemUI PID. Save this output with the build log. This check only reads the guest and works while locked. Run before installing app updates, which can move the active APK to `/data/app`.

On the first unlocked boot use `CHECK_INITIAL_IME=1 bash system/cuttlefish.sh verify-boot "$AOSP" "$SERIAL"` to test keyboard selection independently of Browser v0.2.0. With an eligible signed release, `CHECK_INITIAL_BROWSER=1` tests HTTP and HTTPS resolution. `CHECK_INITIAL_DEFAULTS=1` still enables both on either verification or smoke. For later boots omit these flags to respect user choices.

On a disposable unlocked guest the full smoke test below changes user 0's Home role, opens Settings, simulates 10% battery unplugged and charging, restores live battery readings and sleeps/wakes the virtual phone three times. It leaves Wut Home selected and may leave the guest locked. It never enters or dismisses credentials.

Each checkpoint requires a new WutDisplay change count from the original SystemUI process and a matching battery level in [PowerManagerService](https://android.googlesource.com/platform/frameworks/base/+/refs/tags/android-17.0.0_r2/services/core/java/com/android/server/power/PowerManagerService.java). Wait for Android's global wakefulness to settle. `SCREEN_OFF` accepts Asleep or Dozing, `ALWAYS_ON_DISPLAY` requires Dozing and every wake check requires Awake. A temporary pulse or AOD transition cannot satisfy a sleep check. Keep the printed observations with the build manifest. A run that only observes `SCREEN_OFF` leaves AOD untested.

```bash
bash system/smoke.sh "$SERIAL"
adb -s "$SERIAL" shell dumpsys activity service com.android.systemui/.SystemUIService WutDisplayStartable
bash system/cuttlefish.sh stop "$AOSP"
```

## Evidence and remaining gates

The offline host check compiles the Java controller and tests initial IME eligibility with an isolated settings fixture. It runs 10,000 synthetic cycles, checks package wiring, compares two generated archives byte for byte and decodes each frame. It rejects an unrelated ADB target before any state change. The [synthetic ADB test](../system/tests/smoke_test.sh) exercises the shell driver with one successful sequence and nine faults, including a stale counter, a SystemUI restart, level mismatches and conflicting wake states. It also checks battery cleanup on failure. The [build and boot fixture](../system/tests/cuttlefish_test.sh) simulates lunch, image output and read-only verification. It rejects an unexpected API, wrong IME or browser, mismatched guest SystemUI, incomplete build record, changed super image, modified Browser import and a changed source revision.

Repo initialized the pinned manifest and resolved the local project without syncing the platform. Both patches were checked, applied and reversed on all four tagged upstream files. AAPT2 compiled the two overlay resource sets. The signed Wut Browser v0.2.0 code 11 passed the pinned Soong [preprocessed APK](https://android.googlesource.com/platform/build/soong/+/refs/tags/android-17.0.0_r2/scripts/check_prebuilt_presigned_apk.py) and [uses-library](https://android.googlesource.com/platform/build/soong/+/refs/tags/android-17.0.0_r2/scripts/manifest_check.py) checks with Build Tools 36.0.0. These checks leave the full Soong build, Dagger linkage, actual resource resolution, boot animation selection, on-device behavior and performance unverified. The development container had a 32 GB volume, a 16 GiB memory limit and no KVM. No AOSP image or hardware support is claimed.

1. Build and boot this guest. Compare boot time, frame pacing, memory and suspend behavior against the same upstream tag. Test English/Thai, RTL fallback, large fonts, rotation, calls, alarms and redacted notifications while locked. Exercise PIN, pattern, password, failed and successful biometrics, process restart, low battery, rapid power events and interrupted unlock. Do not place a real emergency call.
2. Validate Home, Recents, IME selection, settings, gestures, notification shade, status bar, volume and charging before further visual changes. Verify Keyguard policy and emergency affordances before moving preview styles to real lock surfaces. Use device-supported Doze, burn-in movement, proximity sensing and power policy for ambient scheduling. Measure on capable hardware before reporting energy savings.
3. Gate any hardware work on a verified device tree, bootloader compatibility, vendor licenses, drivers and a tested recovery path. Never flash a Cuttlefish image to a phone. For updates, generate target-files and OTA packages using isolated release signing, verify OTA and AVB trust, test failed updates, slot fallback and rollback indices, then run CTS/VTS and recovery drills. No userdebug build or public test key is suitable for production.
