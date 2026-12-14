# Wut Lock and display previews

เปิด **Wut Settings → หน้าจอล็อกและการแสดงผล → ดูตัวอย่างหน้าจอล็อก** แล้วเลือก **พักจอ** หรือ **AOD** เปิด **แสดง AOD หลังพักจอในหน้าตัวอย่าง** หากต้องการให้นาฬิกาแสดงหลังพักจอโดยอัตโนมัติ แตะ **เปิดจอ** เพื่อกลับ หรือ **ปิด** เพื่อออกจากตัวอย่าง โทรศัพท์ยังปลดล็อกอยู่ หากต้องการล็อกจริงให้ใช้ปุ่มเปิดปิดของเครื่องตามปกติ

In **Wut Settings → Lock & display**, pick a wallpaper, clock style, motion level and return destination. **Match Wut Home** tracks the current wallpaper. **Open lock preview** shows the foreground design. **Preview unlock** plays the exit transition on an already unlocked phone. It returns to the previous screen or Wut Home. **Close** always just closes the preview. The camera and empty dialer open ordinary Android activities where available.

## Boundaries

- `LockActivity` and `LockSettingsActivity` are private. The APK checks `PowerManager.isInteractive()`, `KeyguardManager.isDeviceLocked()` and `isKeyguardLocked()`. It never requests `setShowWhenLocked`, `setTurnScreenOn`, `requestDismissKeyguard`, overlays, accessibility access or wake locks. These could put a design preview over a protected screen or change the actual device state.
- **Test Android authentication** appears on a device with a secure lock. Android 11+ uses `BiometricPrompt` with strong biometrics or device credentials. Android 8–10 uses Android's credential confirmation activity. Hardware, enrollment and policy determine available methods. The APK only handles a success or cancellation signal in memory. Actual unlocking, call handling, emergencies, torch access, alarms, pocket detection and lock-screen notifications remain with Android.
- **Sleep** fades only the preview. **AOD** displays a black background, time, date, measured battery status and optionally a sample icon. All sample content is local. No notification access is requested. Manual AOD is the default. With **Show AOD after Sleep in the preview** enabled, the current sleep fade checks the schedule and battery when it finishes, even with animations off. A wake or interruption cancels the pending change. Both entry paths honor the all-day, 07:00–22:00 or overnight schedule in local time. If the interval expires while paused, resuming shows Sleep until the user wakes it. It stops at 15% battery or below when a reading is available. The clock group shifts a few dp each minute. Normal display timeout still applies. Hardware Doze and actual power transitions belong in [System Edition](../system/).

## Implementation

`DisplayController` serializes foreground scenes on Android's main thread. A generation number invalidates stale animation and confirmation callbacks. Charging changes never wake the preview. `LockStatus` listens for protected Android time and battery broadcasts while resumed and samples the active network on refresh. `Motion` uses Off, Fast, Balanced and Smooth durations of 0, 110, 190 and 285 ms before Android's own animator scaling. Pausing unregisters the receiver and cancels animation. Only a pending system credential flow can survive a pause in memory. Recreation restores a preview selection without restoring an authentication result.

## Verification

`scripts/test.sh` runs `tests/display/DisplayControllerTest.java`, including 10,000 interrupted wake/sleep cycles, stale callbacks, interrupted confirmation, charging changes, both exit destinations, battery cutoff and overnight schedule boundaries. These deterministic host tests exercise the state model. Use this additional checklist for a disposable Android emulator or test device.

| Exercise | Expected behavior |
| --- | --- |
| Switch between Thai and English, 12/24-hour time, rotation, a narrow viewport, tablet and large text | Controls remain reachable by scrolling. Clock and date follow the selected format. TalkBack can reach visible buttons. |
| Select Off and then each motion speed, rapidly reverse Sleep and Wake and try both optional double taps in the clock area | Latest action wins. Close and Wake remain available in dark scenes. |
| Enable AOD after Sleep, then disable it. Try the same steps at 15% and above. | Only the enabled, eligible preview enters AOD after Sleep. The default stays dark until Wake. |
| Select AOD, cross a minute boundary, plug and unplug power, drop battery to 15% | Clock shifts, battery reflects Android and low battery exits AOD without waking the phone. |
| On a secured test device, try an enrolled fingerprint, cancel the system prompt, rotate during confirmation | Android alone collects credentials. Only a current successful test triggers the exit transition. |
| Lock while another app is active. Use test incoming calls, alarm and notification events. Reboot or terminate a background process | Android retains control. No overlay, notification text, automatic preview launch or saved authorization. |
| Profile a low-memory phone during repeated transitions and after backgrounding | Record frame times, memory, CPU, GPU and battery traces where supported. Verify the receiver and animation stop on pause. |
