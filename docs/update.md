# Wut Update Center

ใน **การตั้งค่า Wut → แอป Wut → ศูนย์อัปเดต Wut** ให้แตะ **ตรวจสอบการอัปเดต** เพื่อดูรุ่นเสถียร ขนาดไฟล์ รายละเอียดรุ่น และเวลาที่ตรวจสอบล่าสุด ถ้าเครื่องยังไม่มี Wut Browser ให้เลือก **รับ Wut Browser** ในหน้าต้อนรับ หรือแตะไอคอนเบราว์เซอร์บนหน้าหลัก จากนั้นยืนยันการดาวน์โหลดและการติดตั้งผ่าน Android

การตรวจสอบและดาวน์โหลดอัตโนมัติปิดไว้ตอนเริ่มต้น เปิดการตรวจสอบอัตโนมัติเพื่อให้ Android จัดเวลาให้วันละครั้ง แล้วเลือกดาวน์โหลดรุ่นใหม่ของแอปที่ติดตั้งอยู่ผ่าน Wi-Fi ได้ การติดตั้งต้องได้รับการยืนยันจากผู้ใช้เสมอ การปิดหน้าต่างระหว่างดาวน์โหลดด้วยตนเองจะหยุดการดาวน์โหลดไว้ชั่วคราว เลือกดาวน์โหลดต่อเมื่อเปิดหน้านี้อีกครั้ง

## Distribution channels

| Component | Signed package | Upgrade path |
| --- | --- | --- |
| Wut Browser | `dev.wut.browser` | Independent [Wut Browser stable releases](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/latest), using `wut-browser-X.Y.Z.apk` |
| Wut Home, Wut Keyboard and Wut Files | `dev.wut.os` | One APK and one version, updated together via [WutOS stable releases](https://github.com/thanawutmalirum29-creator/WutOS/releases/latest), using `WutOS.apk` |
| Wut Cloud | No standalone APK published | The center reports this limitation. The local operation policy ships with source. |
| System Edition OS image | No OTA channel published | Requires separately signed OTA payloads, platform verification, rollback protection and recovery testing. APK installation cannot replace the OS. |

The update screen reads installed versions from Android and records the time of the last successful metadata check. A repository with only prereleases can return 404. The center displays that no stable release is available. Cached availability is an indication based on version names. Installation always revalidates the package and its numeric version code. A test-signed APK cannot upgrade to an APK signed with another key. Preserve the same protected signing identity across production builds.

**Update all** operates only on installed apps with known newer stable versions. It updates the browser first because a Home update can replace the running process. Each installation requires Android approval. A changed release, cancellation or failed validation stops the queue. Check again before retrying. The queue is in memory and must be restarted after activity recreation or process death.

## Network and trust boundaries

- The update client uses the public GitHub `releases/latest` API for the two fixed repositories. It sends a product user agent, never a list of installed apps, browsing data, typed text or GitHub credentials. It accepts published stable `vX.Y.Z` releases only. It rejects duplicate assets, unexpected names and origins, missing SHA-256 metadata and files over 256 MiB.
- The app uses HTTPS. Asset redirects are limited to the GitHub release asset hosts in `UpdatePolicy`. Downloads stay on the selected Android network. **Use Wi-Fi only** also limits metadata checks and manual downloads. Explicitly enabled automatic downloads always require Wi-Fi, cover only installed apps and stop when the job is canceled. No background job starts an installer.
- Android batches the opt-in daily job with a non-low battery constraint. Timing depends on Android, network availability, battery and manufacturer restrictions. The job is restored when Home starts after reboot. Open the center to see the latest cached results. There is no permanent service.
- Partial files live under the private Android cache using the expected digest as their identity. Reconnecting while the screen remains open retries a download after loss of the active network. A timeout on a still-connected network may require tapping Resume. A matching HTTP 206 range allows appending. A full HTTP 200 replaces the partial file. An invalid range or digest is discarded. Android may evict cached files at any time.
- The installer checks the exact length and digest, package ID, minimum SDK, native library ABI, non-debuggable flag, version name, numeric upgrade and signer. Wut Browser has a pinned production certificate. Its minimum baseline is 0.1.8, version code 9, with a pinned file digest. Later stable versions must keep the signer and increase the code. WutOS uses the installed signer. Key rotation needs a reviewed migration.
- A private receiver accepts the explicit session callback from Android. The foreground activity opens Android's confirmation prompt only while visible. Success requires rereading the installed package and matching its ID, version, code and signer. The app never clears data, changes signing keys, uninstalls the browser, or requests permission to install silently. Existing sessions still depend on the browser's migration behavior and site policies.

## Validation

Run `bash scripts/test.sh` for stable release policy, compatibility, anti-downgrade, signer, installed-version, redirect, SHA-256 and range tests. Run `python3 scripts/browser-release.py --output build/WutBrowser.apk` to verify the latest published asset on a connected build host with the Android SDK. To check an older baseline without replacing a newer local APK, use `--tag v0.1.8 --output build/WutBrowser-baseline.apk`.

On 2026-12-14 the independent build-host verifier accepted stable 0.1.9, version code 10, minimum API 26, 13,238,406 bytes. Its SHA-256 was `7a33c8472b5b3dd71e633bd0d7d8f75e2481479520e5612719a23e8cfeb93591` and its signer SHA-256 was `ed720ec7c91be313ee8ea4bc401e82aa1229abacd2353de7ebea0f49164aed71`. This verifies the release artifact only.

For an end-to-end test use an isolated Android test device with disposable data. Install the verified 0.1.8 baseline. Add a test bookmark, history entry, preference and test profile. Check for updates, disconnect and reconnect Wi-Fi during download, and verify Android's cancel and approve paths separately. Confirm code 10 and the same signer via PackageManager before checking retained data. Test denied unknown-source permission, an interrupted process, revoked network access and mixed installed versions. Never use a user's active browser profile for this test.

## Android verification without network access in the guest

Use a fresh AVD. The host downloads and inspects the public stable APK. The temporary tools fixture bundles that exact APK and host metadata as test assets. It has no network or installer permission. Its test creates a release record, checks the cached bytes through UpdateSource, compares Android package and signer results with the independent SDK tools, changes one byte and requires rejection and removal of the damaged cache. If the same version is installed the test requires rejection of a reinstall instead. No fixture APK or signing key ships in the product.

```bash
mkdir -p build/browser-qa
python3 scripts/browser-release.py --output build/browser-qa/WutBrowser.apk > build/browser-qa/browser.json
WUT_TEST_BROWSER_DIR=build/browser-qa bash tests/tools/device/run.sh
```

The Browser compatibility workflow also runs this on PR and manual checks. Scheduled checks verify the release on the host. A successful fixture test leaves live GitHub access from Android, interrupted transfer and interactive installation to the separate end-to-end scenario above.

## Stable 0.2.0

The verifier also accepted [0.2.0](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/tag/v0.2.0) on 2026-12-14. The signed APK has version code 11, 14,152,442 bytes, the same certificate and SHA-256 `d87b736c618b6b1652d6395db251668ebe73468d29fdc29a8b4c0a6ac3094517`. Its manifest still lacks the general link filter. Check role support again after a signed release containing the browser integration ships.

The Home shortcut checks the upstream signer's identity and Android's active WebView provider before opening Wut Browser. A system image may contain a WebView APK without selecting a valid implementation. In that case Home explains how to open Android settings. Home never enables a provider, disables checks or installs a replacement engine.

To reproduce the startup check, use a fresh English Google APIs 35 AVD with an active WebView. From the repo root, run `bash scripts/build.sh`, then `python3 scripts/browser-release.py --output build/WutBrowser.apk >build/browser.json` and `python3 scripts/browser-smoke.py`. This installs both packages, compares the installed browser version with the verified release, taps the Home shortcut, checks the foreground app and event log, takes a screenshot and returns Home. Use disposable devices only.
