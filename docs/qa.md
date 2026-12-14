# WutOS verification

ใช้เครื่องจำลองที่ไม่มีข้อมูลส่วนตัวเพื่อทดสอบ APK สคริปต์จะติดตั้งแอปและเก็บภาพหน้าจอไว้ใน `build/` การทดสอบตัวอย่างการพักหน้าจอและ AOD ไม่ได้ยืนยันว่าฮาร์ดแวร์เข้าสู่โหมดประหยัดพลังงาน

This is a test plan. Report executed checks and any skipped targets in PROJECT_STATE.md. Keep APK, host and Cuttlefish results separate.

## APK smoke test

Use a fresh, unlocked AOSP emulator with English UI, default font size, portrait orientation, a working IME, at least 16% charge and the built-in Settings app. Select it with `ANDROID_SERIAL` when multiple devices are connected. Use synthetic data only. Screenshots contain visible screen content.

From the repository root, run the following after SDK setup.

```sh
scripts/test.sh
scripts/build.sh
python3 scripts/smoke.py build/WutOS.apk
bash tests/ime/device/run.sh
bash tests/tools/device/run.sh
```

The API 35 APK job first waits for Android's boot broadcasts to drain. During the initial CI launch only, a Pixel Launcher ANR can obscure the welcome screen. The script saves the dialog and selects Android's **Wait** action at most once for that specific launcher. It leaves WutOS failures and all other alerts untouched. The normal screen assertions and WutOS crash/ANR checks still apply.

On test builds only the [migration suite](../tests/upgrade/README.md) runs first with its own isolated signer and synthetic files. It checks Android signature rejection, in-place replacement, notification behavior and local self-update with explicit Android approval. The following smoke suite uses the separately built artifact. The Recents screen is marked secure, so use the accessibility assertions for its rows. Its pixels may be blank in screenshots.

The UI script installs the supplied APK with `adb install -r`. It waits for IME registration and uses `am start -W`. If the stock launcher took focus during boot, the initial launch can be repeated once. The script opens Wut Home by explicit intent, accepts the welcome screen if present, finds Settings through app search and waits for the Android package `com.android.settings`. It then opens Wut Home again, exercises the in-app sleep, wake, AOD and preview exit actions, and searches Wut Settings for the lock controls. On an emulator, the script turns on **Show AOD after Sleep in the preview**, checks the automatic transition and simulates 15% charge. It resets battery simulation even if that assertion fails. A successful run wakes the preview, turns off the switch and returns to lock settings. Use a fresh test profile if the run is interrupted. Android's home role, credentials and permissions stay unchanged.

The [IME fixture](keyboard.md) temporarily changes the keyboard selection and tests the installed service from a separate app. It verifies restoration of the original selection, enabled list and hardware keyboard setting. The fixture never saves editor text or screenshots.

Each UI wait is bounded. A failed wait on GitHub Actions also captures the visible test screen. Set `WUT_SMOKE_TIMEOUT=180` for slow software emulation. Missing UI, a failed command, a corrupt capture or a new WutOS crash or ANR in Android's event buffer fails the run. On success, review the PNGs, including `aod-settings`, `sleep-aod` and `aod-cutoff`, under `build/` for layout and contrast. The separate tools fixture uses a disposable app and a synthetic Android DocumentsProvider. The host suite covers state transitions including interrupted animations, stale authentication responses and scheduled AOD battery cutoffs.

## Scheduled checks across upgrades

Use an unlocked, disposable API 26 emulator with no personal data. Choose **Wut Control Center → Wut Update Center**. Leave automatic downloads off. Enable automatic checks, then update notifications. The notification setting and the automatic download setting are independent.

```sh
adb -s "$SERIAL" shell cmd jobscheduler get-job-state dev.wut.os 5723476
adb -s "$SERIAL" shell dumpsys jobscheduler dev.wut.os
```

1. Check that UpdateJob is periodic, persisted and scheduled for one day. A waiting job is expected when there is no validated network.
2. Stop the disposable test app, reopen Home and verify that the job and notification choice return. Disable automatic checks and confirm Android no longer lists the job. Re-enable checks and confirm notifications stay off until explicitly selected.
3. Enable notifications, then install a higher local test build under the same temporary certificate. Verify installed bytes, the original first install time and UID, and the persisted job. Restart the emulator and check the job before opening Home. Recheck both switches afterward and turn off daily checks. Verify permission denial on API 33 or later separately.
4. A scheduled job is evidence of registration. Observe execution under normal OS scheduling, doze, Wi-Fi loss and recovery on a separate long-running device before claiming background delivery reliability.

## Device acceptance matrix

Repeat on the minimum API, target API, a small low-memory AVD and a tablet. Use both English and Thai, portrait and landscape, standard and 200% font size, TalkBack, light, dark, AMOLED and dynamic colours where supported. Test with animations disabled in Android and at every Wut motion speed. Keep results per device and configuration.

| Exercise | Expected outcome |
| --- | --- |
| Browse a folder with more than 2,000 entries. Search for a late Thai filename, try a broad query, rapidly clear it and rotate during another search. | Browsing and matching limits are distinct. Results show up to 2,000 matches in the current folder. Stale searches never replace newer results. TalkBack announces progress, failure or the match count. |
| Open Performance, scroll and restart measurement. Test API 26 and 31+ with supported drivers. | CPU restarts at Measuring. Only valid samples with a positive Android deadline count. Older devices show Unavailable. No timer remains after leaving. |
| With a test quota response or the offline fixture, attempt metadata checks for both repositories during a known rate limit. | No connection starts during the pause. Cached release and partial download data remain. Retry only after the displayed time. |
| Set and remove the Home role using Android settings. Add a dock app, folder and widget. Install, update and remove a test app. | The Home key follows the selected launcher. Search and app icons reflect package changes. Only available activities run. Choices survive a restart. |
| Alternate Sleep and Wake in the preview. Rotate mid-transition and leave by Back. Rapidly cycle the actual power button from Home and from another app. | Preview always identifies itself and offers an exit. The actual display turns off under Android control. No stuck black frame, duplicate launch, forced wake or screen over Keyguard. |
| While locked, trigger an alarm, simulated incoming call and notification containing a unique test string. | Android retains the alarm, call, emergency and notification controls. Check emergency UI availability without placing a call. The test string stays out of WutOS views, logs and recents. |
| Enable a test credential via Android. Test the system prompt, cancellation, failed and successful fingerprint, and a power interruption during the prompt. Repeat with available face or credential fallback. | Only Android authenticates. A cancelled, failed, stale or interrupted result never completes a pending authentication. The explicit preview exit has no effect on device security. |
| Plug and unplug during transitions. Cross 16% → 15% in AOD. Test an overnight interval on both sides of midnight. | Battery and charge indicators follow the OS. At 15% AOD exits and remains unavailable. Wake stays reachable. The clock shifts between minute ticks. |
| Background the app, let Android reclaim the process, reopen it and reboot the AVD. | No stale credential prompt, orphaned widget, unattended preview or duplicate listener. Android retains secure boot and first unlock. |
| Rotate during a search, on the keyboard, in lock settings and in the preview. Try long labels and large fonts. | Search, scrolling, controls and navigation remain reachable. Text and touches clear the status area, cutout, keyboard and gesture insets. |
| Test offline, deny optional selections, revoke a document grant and attempt a same-name copy or interrupted move on synthetic files. | Core features remain usable. The source survives an incomplete transfer. No silent overwrite or broad storage grant. Follow the [keyboard checks](keyboard.md) for input privacy. |
| Repeat with a small RAM limit and compare Eco, Balanced and Turbo on the same hardware. | No crash or growing retained activity count. Each displayed metric has a real source or an unavailable state. |

## Measurement and System Edition

For each change, record both commit IDs. Keep the SDK, model, refresh rate, resolution, temperature, battery level and workload fixed where possible. Record repeated cold starts with `adb shell am start -W -S -n dev.wut.os/.HomeActivity`. Use `adb shell dumpsys meminfo dev.wut.os` and `adb shell dumpsys gfxinfo dev.wut.os framestats` around the same drawer scroll and preview cycle. Inspect missed frames, CPU, rendering and supported GPU counters in Perfetto. Compare battery use over repeated fixed-duration idle and active runs using batterystats or a power monitor on matched hardware. Report medians, tail latency, sample count and unavailable counters. Software-emulated timings cannot establish physical-device FPS, battery life or thermal performance.

For System Edition, run `bash system/check.sh` and follow [Cuttlefish setup](system.md). Run `bash system/smoke.sh SERIAL` only on a disposable WutOS image. Recheck the matrix against real Android Keyguard, display power and Doze events. Verify SELinux enforcing, signed images, verified boot, rollback and recovery on the chosen target before any device release. A launcher smoke pass provides no evidence of an AOSP boot or hardware AOD.
