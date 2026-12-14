# Wut Files, Wut Performance and Wut Browser

Open these tools in **Wut Settings → Wut apps**. Files and Performance run inside Wut Home. Browser is a separate install.

## Wut Files

**วิธีใช้** เลือกโฟลเดอร์ผ่าน Android ค้นหาชื่อไฟล์ในโฟลเดอร์นั้น แล้วแตะไฟล์เพื่อเปิด คัดลอก หรือย้าย หากต้องการโอนไฟล์ ให้เปิดโฟลเดอร์ปลายทางหรือแตะ **เลือกโฟลเดอร์** อีกครั้ง ตรวจชื่อไฟล์และปลายทางก่อนยืนยัน เปิดหน้าจอนี้ไว้จนกว่าจะเสร็จ

- The system folder picker grants access through the Storage Access Framework. The picker receives the local-only hint. Android and the selected provider control which folders are available. No broad storage permission, persistent grant, local file index or search history is requested.
- Browse up to the first 2,000 entries returned by Android, 20 rows per page. Open subfolders or use **Up one folder**. Virtual or incomplete files only offer opening. Opening asks Android for a viewer and grants read access to the selected document.
- Type a name to search the current folder, including entries beyond the browsing limit. Large folders are scanned on a single background thread after a 250 ms pause in typing. While choosing a destination, only folders count as matches. A broad search shows up to the first 2,000 matches in provider order, sorted with folders first. Refine the name if the limit appears. Clearing the query restores browsing and requests cancellation. Results from old searches are discarded even if a provider takes time to stop.
- หากมีมากกว่า 2,000 รายการ ให้พิมพ์ชื่อเพื่อค้นหาทั้งโฟลเดอร์ ล้างข้อความเพื่อหยุดค้นหาและกลับไปดูรายการเดิม หากผลการค้นหาเกิน 2,000 รายการ ให้ระบุชื่อให้เจาะจงขึ้น
- Copy and move operate on a single file. Choose another folder, then tap **Copy here** or **Move here** and confirm. The worker checks source metadata, write support and destination names again. Conflicts stop the operation. Independent changes by another app during a provider call remain possible.
- Copy creates a new document, streams in 64 KiB blocks and verifies the SHA-256 digest by reading the destination back. The source is never deleted. If a provider fails or the process exits during transfer, inspect both folders before retrying. A partial copy may remain.
- Move uses Android's provider-side move operation, available only for supported files and writable destinations on the same provider. The provider reports completion and controls atomicity. There is no copy-and-delete fallback.
- The current operation survives screen rotation. Exiting interrupts the worker where possible. A provider can finish a move already in progress. Android process death ends the session without silently retrying an operation. Reopen the folder and check the result. Files suppresses recents thumbnails on Android 13 and later.

## Wut Performance

**วิธีใช้** เลือกโหมดประหยัด สมดุล หรือเทอร์โบเพื่อปรับการทำงานของ Wut Home เท่านั้น ค่าต่าง ๆ มาจาก Android เมื่อเปิดหน้านี้ และขึ้นว่า **ไม่มีข้อมูล** หากระบบไม่ส่งค่าให้

| Reading | Source and scope |
| --- | --- |
| Process CPU | Change in process CPU time divided by elapsed uptime between samples. Two busy logical cores can reach 200%. |
| Frame and GPU time | Mean positive durations from Android FrameMetrics for this panel since resume or the last measurement restart. GPU timing requires API 31+ and a supporting driver. Neither reading measures global GPU load or delivered FPS. |
| Frames over the Android deadline | On Android 12+, the fraction of observed panel frames whose TOTAL_DURATION exceeds the individual FrameMetrics.DEADLINE. Only positive durations and deadlines count. Missed callbacks give no data. |
| Available RAM and storage | Android MemoryInfo and StatFs for the volume containing app files. |
| Battery and temperature | Android battery level, scale and reported battery temperature. This is a battery sensor reading, separate from CPU temperature. |
| Network | Active network transport from ConnectivityManager. No SSIDs, host names, packets or speed tests. |

Use **Restart measurement** to start a new CPU interval and clear the frame counters. No measurements are saved when the panel closes. Sampling and frame callbacks stop when the panel pauses. Modes control launcher icon caching, prefetch and the interval used for this panel. Eco also reduces Home motion. The current intervals are five seconds for Eco, two for Balanced and one for Turbo. Android manages device clock speeds. Benchmark changes separately on comparable hardware.

## Wut Browser

Inspection of [the manifest](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/058ff088c04b4a68433e7c92080dc42ddc2e65db/app/src/main/AndroidManifest.xml) and [app configuration](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/058ff088c04b4a68433e7c92080dc42ddc2e65db/app/build.gradle.kts) found package `dev.wut.browser`, min API 26, target API 36 and exported MAIN/LAUNCHER activity. That revision has no public URL intent filter. Wut Home resolves an exported launcher entry in that package when the user taps it. It sends no URL, file, token or browsing data. If the launcher is unavailable, Home offers the Update Center. Wut Browser installs separately with Android user confirmation. Automatic update checks and Wi-Fi downloads of updates for installed packages are opt-in. The Home shortcut additionally verifies the installed signer and checks the active WebView provider. Android still controls app roles. The published Browser v0.2.0 also predates the external web link change. Wut Settings opens Android defaults only when a trusted Browser supports exported BROWSABLE handlers for both HTTP and HTTPS with general scheme matches. The probes do not open a URL or set the default.

## Verification

- Run `scripts/test.sh` for stream integrity, interruption, case folding, Thai search, CPU arithmetic, cadence and cloud consent policy.
- Run `tests/tools/device/run.sh --build-only` to build and verify the signature of a temporary test APK. Select a disposable AVD with `ANDROID_SERIAL` and omit the flag for a live run. The script refuses an existing fixture package and removes only its own installation.
- Device instrumentation runs production storage code through Android's ContentResolver and a test-only DocumentsProvider. It checks copy, duplicate refusal, an unreadable destination, preservation of the source, provider move, Thai search and launching the performance panel. Synthetic picker results exercise the app boundary. Test real system picker grants, revoked access, low space and OEM providers separately with disposable data.
- On a device, also check absent and installed Wut Browser, screen rotation, 200% font scale, dark mode, offline transport and unavailable GPU timings. Check performance overhead with the panel open and after leaving it.
