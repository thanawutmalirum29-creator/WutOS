# Wut Control Center

บน Wut Home แตะปุ่มแบตเตอรี่ที่มีลูกศรลง หรือปัดลงจากบริเวณนาฬิกาเมื่อเลื่อนหน้าหลักกลับถึงด้านบน ปิดแผงด้วยปุ่มปิด ปุ่มย้อนกลับ หรือแตะนอกแผง หากต้องการอ่านการแจ้งเตือนให้ปัดจากขอบบนสุดของจอเพื่อใช้แผงของ Android

On Wut Home, tap the battery button or pull down from the clock or header when Home is scrolled to the top. The button supports keyboard focus and has a spoken name and battery level. The panel shows local time, battery and charging state, and the active connection type when available. It refreshes when opened, on battery or clock changes when the active network changes and each minute while visible. The status uses Android broadcasts, without polling or storing a history.

| Shortcut | Destination |
| --- | --- |
| Wi-Fi | Android Wi-Fi panel on Android 10+, or Wi-Fi settings |
| Bluetooth | Android Bluetooth settings |
| Brightness | Android Display settings |
| Sound | Android volume panel on Android 10+, or Sound settings |
| Notifications | App notification list on Android 13+, or Wut Home notification settings |
| Wut Update Center | Local WutOS and Browser update controls |
| Wut Recents | Recent launches on APK Edition, task manager on the WutOS system image |
| Wut Settings | Local appearance, Home, input and device options |

These are shortcuts. The user makes any changes in Android. If an optional panel is absent, Wut Home tries the corresponding settings screen. If the device restricts that screen, Wut Home reports it as unavailable. No extra permission, accessibility service, notification listener, overlay or unlock action is required.

Both editions share this Home panel. Android retains the top-edge gesture, notification contents, Keyguard and Quick Settings. The [System Edition](system.md) has a separate SystemUI build and device verification process.

## Navigation and recent launches

แตะไอคอนสี่เหลี่ยมข้างช่องค้นหาบน Home หรือเปิดผ่านศูนย์ควบคุมและหน้าเครื่องมือ ปุ่มย้อนกลับกลับหน้าก่อนหน้า ปุ่มบ้านกลับ Wut Home ปุ่มล็อกเก็บรายการไว้เมื่อล้างประวัติ หากปิดการบันทึก ระบบล้างประวัติรวมทั้งรายการที่ล็อก

Home and the drawer expose Recents. Tool pages share Back, Home and Recents actions. Close on a display preview still dismisses just that preview. Android owns system gestures and Overview. APK Edition saves up to 20 distinct successful external launches from Wut Home and its shortcuts in private preferences. It resolves those entries against the current launcher list before reopening. Locking protects an entry from bulk clearing and eviction. Removing an entry has no effect on the app or Android task. Turning off recording clears the list. No usage access, screenshots, app contents, Android task IDs or exported history are involved.

## Checks

- Run `bash scripts/test.sh` for swipe direction, threshold and scroll eligibility checks.
- On the clean English test emulator from [APK verification](qa.md), `python3 scripts/smoke.py build/WutOS.apk` tests a pull from beside the battery button, Back, the accessible button and opening Android Display settings. Inspect `build/control-center.png` and `build/home.png`.
- Repeat manually with large type, Thai, portrait and landscape, a tablet, TalkBack and animations off. Rotate with the panel open. Scroll to the last tile and return by Close. Switch networks and compare the status on next open. Try all shortcuts with and without an Android panel provider.
- Add a widget. Pull down inside the widget, scroll Home from below the header, and use the app drawer. These gestures must leave Control Center closed. Pulling down at the top edge should still reach Android. Check that the global shade and lock screen remain under Android control.
