# Wut Update Center

ใน **การตั้งค่า Wut → แอป Wut → ศูนย์อัปเดต Wut** ให้แตะ **ตรวจสอบการอัปเดต** เพื่อดูรุ่นเสถียร ขนาดไฟล์ รายละเอียดรุ่น และเวลาที่ตรวจสอบล่าสุด ถ้าเครื่องยังไม่มี Wut Browser ให้เลือก **รับ Wut Browser** ในหน้าต้อนรับ หรือแตะไอคอนเบราว์เซอร์บนหน้าหลัก จากนั้นยืนยันการดาวน์โหลดและการติดตั้งผ่าน Android

การตรวจสอบและดาวน์โหลดอัตโนมัติปิดไว้ตอนเริ่มต้น เปิดการตรวจสอบอัตโนมัติเพื่อให้ Android จัดเวลาให้วันละครั้ง แล้วเลือกดาวน์โหลดรุ่นใหม่ของแอปที่ติดตั้งอยู่ผ่าน Wi-Fi ได้ การติดตั้งต้องได้รับการยืนยันจากผู้ใช้เสมอ การปิดหน้าต่างระหว่างดาวน์โหลดด้วยตนเองจะหยุดการดาวน์โหลดไว้ชั่วคราว เลือกดาวน์โหลดต่อเมื่อเปิดหน้านี้อีกครั้ง

ถ้าเครือข่ายหลุด ให้เปิดหน้าดาวน์โหลดค้างไว้จน Android ยืนยันว่าใช้อินเทอร์เน็ตได้ หาก Wi-Fi ต้องลงชื่อเข้าใช้ ให้ทำตามขั้นตอนของเครือข่ายก่อน ระบบจะตรวจรุ่นซ้ำหลังเชื่อมต่อและเมื่อกลับจากการอนุญาตให้ติดตั้งแอป หากรุ่น ไฟล์ หรือแอปที่ติดตั้งเปลี่ยนไป ให้ตรวจสอบรายละเอียดใหม่แล้วเลือกอีกครั้ง

เมื่อ GitHub จำกัดจำนวนครั้งที่เรียกข้อมูลรุ่น ศูนย์อัปเดตจะแสดงเวลาที่ลองใหม่ได้ ทั้งสองแอปใช้โควตาร่วมกัน ข้อมูลรุ่นล่าสุดที่เคยตรวจสำเร็จและไฟล์ที่ดาวน์โหลดไว้จะไม่ถูกลบ

## แจ้งเตือนรุ่นใหม่

เปิด **ตรวจสอบอัตโนมัติ** แล้วเลือก **แจ้งเตือนเมื่อมีอัปเดต** บน Android 13 ขึ้นไป ระบบจะขออนุญาตเมื่อเลือกปุ่มนี้เท่านั้น หากปฏิเสธ ยังตรวจอัปเดตเองได้ การแจ้งเตือนจะเปิดหน้ารายละเอียดเพื่อให้ตรวจรุ่น การดาวน์โหลดผ่าน Wi-Fi เป็นอีกตัวเลือกหนึ่ง การติดตั้งทุกครั้งต้องผ่าน Android

Android persists the daily JobScheduler job across reboots only after opt-in. RECEIVE_BOOT_COMPLETED enables that persisted job. The private MY_PACKAGE_REPLACED receiver restores a missing job and dismisses the stale self-update alert. After replacement the next Update Center visit verifies the installed ID, code, version and signer from the pending session. The app never replays an installer prompt on boot.

A scheduled check can post a private notification for a newer stable version of an installed app. A version and asset digest are announced once per product. The immutable tap target opens Update Center, without initiating an installation. Turning off daily checks also clears alerts and prefetch consent. Android notification settings and channel restrictions take precedence. The bundled System Edition Home is excluded from APK self-update and uses the separate platform channel.

## Distribution channels

| Component | Signed package | Upgrade path |
| --- | --- | --- |
| Wut Browser | `dev.wut.browser` | Independent [Wut Browser stable releases](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/latest), using `wut-browser-X.Y.Z.apk` |
| Wut Home, Wut Keyboard and Wut Files | `dev.wut.os` | One APK and one version, updated together via [WutOS stable releases](https://github.com/thanawutmalirum29-creator/WutOS/releases/latest), using `WutOS.apk` |
| Wut Cloud | No standalone APK published | The center reports this limitation. The local operation policy ships with source. |
| System Edition OS image | No OTA channel published | Requires separately signed OTA payloads, platform verification, rollback protection and recovery testing. APK installation cannot replace the OS. |

The update screen reads installed versions from Android and records the time of the last successful metadata check. A repository with only prereleases can return 404. The center displays that no stable release is available. Cached availability is an indication based on version names. Installation always revalidates the package and its numeric version code. A test-signed APK cannot upgrade to an APK signed with another key. Preserve the same protected signing identity across production builds.

**Update all** operates only on installed apps with known newer stable versions. It updates the browser first because a Home update can replace the running process. Each installation requires Android approval. A changed release, cancellation or failed validation stops the queue. Check again before retrying. The queue is in memory and must be restarted after activity recreation or process death.

Each action keeps the version, file size, SHA-256 and installed package identity shown when the card was rendered. This includes every queued item. **Get Wut Browser** can start without cached metadata and keeps the first stable result for that request. On reconnect and after returning from Android installation settings, the center fetches fresh metadata and compares it with the selection. A background check cannot substitute another build. The package ID, version name, version code and signer must still match the starting installation when staging the APK. Removing Browser during an update stops the request, as does installing it separately during an initial download.

## Network and trust boundaries

- The update client uses the public GitHub `releases/latest` API for the two fixed repositories. It sends a product user agent, never a list of installed apps, browsing data, typed text or GitHub credentials. It accepts published stable `vX.Y.Z` releases only. It rejects duplicate assets, unexpected names and origins, missing SHA-256 metadata and files over 256 MiB.
- Metadata responses with HTTP 429, or 403 with a numeric Retry-After delay or exhausted quota, pause new metadata requests across both repositories. WutOS remembers the later of the numeric Retry-After delay and an exhausted quota's X-RateLimit-Reset time. It defaults to 60 seconds without a usable deadline and caps the wait at 24 hours. Other 403 responses remain access errors. The user must retry the selection, including after the quota resets. Scheduled checks wait for another scheduled run.
- The app uses HTTPS. Asset redirects are limited to the GitHub release asset hosts in `UpdatePolicy`. Each request uses Android's active network with both INTERNET and VALIDATED capabilities. A captive portal or a network that blocks Android's validation may prevent checks. **Use Wi-Fi only** also limits metadata checks and manual downloads. Explicitly enabled automatic downloads always require Wi-Fi, cover only installed apps and stop when the job is canceled. No background job starts an installer.
- Android batches the opt-in daily job with a non-low battery constraint. Timing depends on Android, network availability, battery and manufacturer restrictions. Home also repairs a missing job on launch. Open the center to see the latest cached results. There is no permanent service.
- Partial files live under the private Android cache using the expected digest as their identity. If a request fails after the active network disappears or changes, the foreground screen retries on an eligible connection. Installer operations never trigger a connectivity retry. A timeout on the same network may require tapping Resume. A matching HTTP 206 range allows appending only when the cached prefix still has the requested length. An HTTP 200 without Content-Range replaces the partial file once the body starts arriving. An invalid range or digest is discarded. Android may evict cached files at any time.
- The installer checks the exact length and digest, package ID, minimum SDK, native library ABI, non-debuggable flag, version name, numeric upgrade and signer. Wut Browser has a pinned production certificate. Its minimum baseline is 0.1.8, version code 9, with a pinned file digest. Later stable versions must keep the signer and increase the code. WutOS uses the installed signer. Key rotation needs a reviewed migration.
- A private receiver accepts the explicit session callback from Android. The foreground activity opens Android's confirmation prompt only while visible. Success requires rereading the installed package and matching its ID, version, code and signer. The app never clears data, changes signing keys, uninstalls the browser, or requests permission to install silently. Existing sessions still depend on the browser's migration behavior and site policies.

## Validation

Run `bash scripts/test.sh` for stable release policy, compatibility, anti-downgrade, signer, installed-version, redirect, SHA-256 and range tests. Run `python3 scripts/browser-release.py --output build/WutBrowser.apk` to verify the latest published asset on a connected build host with the Android SDK. To check an older baseline without replacing a newer local APK, use `--tag v0.1.8 --output build/WutBrowser-baseline.apk`.

`UpdatePolicyTest` includes changed offers, package removal and network capability combinations. `UpdateTransferTest` passes synthetic response bodies through the production file writer. It checks pause, cancellation, empty and truncated responses, range resume, full replacement, cache eviction and oversized data. A successful run verifies the local bytes. Android callbacks, TLS, real connectivity changes and installation approval still require device testing.

On 2026-12-14 the independent build-host verifier accepted stable 0.1.9, version code 10, minimum API 26, 13,238,406 bytes. Its SHA-256 was `7a33c8472b5b3dd71e633bd0d7d8f75e2481479520e5612719a23e8cfeb93591` and its signer SHA-256 was `ed720ec7c91be313ee8ea4bc401e82aa1229abacd2353de7ebea0f49164aed71`. This verifies the release artifact only.

For an end-to-end test use an isolated Android test device with disposable data. Install the verified 0.1.8 baseline. Add a test bookmark, history entry, preference and test profile. Check for updates, disconnect and reconnect Wi-Fi during download, and verify Android's cancel and approve paths separately. Confirm the target stable code and same signer via PackageManager before checking retained data. Test denied unknown-source permission, an interrupted process, revoked network access and mixed installed versions. Never use a user's active browser profile for this test.

## Android verification without network access in the guest

Use a fresh AVD. The host downloads and inspects the public stable APK. The temporary tools fixture bundles that exact APK and host metadata as test assets. It has no network or installer permission. Its test creates a release record, checks the cached bytes through UpdateSource, compares Android package and signer results with the independent SDK tools, changes one byte and requires rejection and removal of the damaged cache. If the same version is installed the test requires rejection of a reinstall instead. No fixture APK or signing key ships in the product.

```bash
mkdir -p build/browser-qa
python3 scripts/browser-release.py --output build/browser-qa/WutBrowser.apk > build/browser-qa/browser.json
WUT_TEST_BROWSER_DIR=build/browser-qa bash tests/tools/device/run.sh
```

The Browser compatibility workflow runs this fixture on PR and manual checks. Scheduled checks verify the release on the host.

## First installation through Android

The hosted API 35 workflow runs `python3 scripts/browser-smoke.py --update-center` on an empty disposable emulator. It first installs Wut Home. Selecting Browser opens Update Center and downloads the public stable APK through Android with no GitHub token. The test waits for the verified release prompt and cancels. It confirms the package is absent, uses the saved APK, opens Android Settings for Wut Home and selects **Allow from this source** on the test image. It cancels the Android installer once, checks that the package is still absent and then selects **Install** on the next Android prompt.

A pass requires Update Center to confirm the installed package, an on-device SHA-256 match with the independently verified file, the correct version and code, a successful Home launch and no crash or ANR. The job retains the public confirmation screens and discards the entire AVD, including its temporary source permission. It cannot run on a user's phone. The ordinary command without the option still uses ADB to install the host-verified APK for offline launch checks. The [first successful end-to-end run](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49233768179) checked both cancellation paths and the exact installed SHA-256 for Browser 0.2.0, code 11.

## Upgrade through Update all

A second empty, English API 35 emulator uses `--upgrade`. The host independently checks the signature, package and digest of the fixed v0.1.9 baseline and the latest stable APK. The test installs the baseline with ADB, changes the Browser's own language from its Thai default to English and opens Update Center from Wut Settings. It checks for updates, selects **Update all installed apps** and confirms the upgrade in Android's installer. A pass requires identical Android app ID and first install time, the expected updated bytes and an English settings screen showing the new version after relaunching from Home. Both signed builds default to Thai, even on an English Android image. The test must find the Thai menu before changing the preference and the English menu after upgrading. This covers one real application preference. Network interruption during transfer, bookmarks, history, Cloud profiles, login sessions and hardware checks are separate.

## Stable 0.2.0

The verifier also accepted [0.2.0](https://github.com/thanawutmalirum29-creator/Wut-Browser/releases/tag/v0.2.0) on 2026-12-14. The signed APK has version code 11, 14,152,442 bytes, the same certificate and SHA-256 `d87b736c618b6b1652d6395db251668ebe73468d29fdc29a8b4c0a6ac3094517`. Its manifest still lacks the general link filter. Check role support again after a signed release containing the browser integration ships.

On the same day a host test retained the first 524,288 bytes of that verified APK and requested `Range: bytes=524288-` from the public download URL. GitHub returned HTTP 206 with `Content-Range: bytes 524288-14152441/14152442` and 13,628,154 bytes. A temporary Java harness passed those headers and bytes through `UpdatePolicy.offset` and `copyResponse`. The resumed APK matched the original byte for byte, including the SHA-256 above. Build Tools 36.0.0 `apksigner verify --print-certs` confirmed the same signer. The host supplied the HTTPS response. Android network callbacks and the installer still need a connected device.

The Home shortcut checks the upstream signer's identity and Android's active WebView provider before opening Wut Browser. A system image may contain a WebView APK without selecting a valid implementation. In that case Home explains how to open Android settings. Home never enables a provider, disables checks or installs a replacement engine.

To reproduce the startup check, use a fresh English Google APIs 35 AVD with an active WebView. From the repo root, run `bash scripts/build.sh`, then `python3 scripts/browser-release.py --output build/WutBrowser.apk >build/browser.json` and `python3 scripts/browser-smoke.py`. This installs both packages, compares the installed browser version with the verified release, taps the Home shortcut, checks the foreground app and event log, takes a screenshot and returns Home. Use disposable devices only.

During the first upgrade trial, looking for an English Menu on v0.1.9 timed out. The [second capture](https://github.com/thanawutmalirum29-creator/WutOS/actions/runs/49235806368) showed a Thai menu. The defaults are defined in BrowserModels.kt and SessionStore.kt in both tags. The current fixture uses the translated accessibility labels directly.
