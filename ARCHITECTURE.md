# WutOS architecture

## Android application

The APK uses one SDK-only application, `dev.wut.os`. This keeps the first release small and allows the APK and Soong build to use the same manifest, Java sources and resources. The only network client in the app is the update client. The permission and source checks in `scripts/check.py` catch changes to that boundary. All components in this APK share a UID and permissions. The static checks do not provide process isolation.

| Path in apps/launcher/src/dev/wut/os | Contract |
| --- | --- |
| HomeActivity, HomeModel, AppCatalog | Android HOME or LAUNCHER entry. Resolve launchable activities using package visibility. Read the version from PackageManager and show System Edition only on the Wut product with a bundled system package. Load labels and icons off the UI thread, refresh on package changes and save user choices. |
| ControlCenter, Navigation, RecentsActivity | Share Home and Back routes, update connection status while visible and resolve the bounded private launch list against current apps. System Edition opens the dedicated task screen by explicit intent. |
| BackupActivity, BackupStore, SettingsBackup | Validate versioned local documents before import and read back exports. Transfer only approved Home, display and keyboard settings. |
| WidgetSlot, Folders, SettingsActivity | Android widget host with explicit binding, user folders, searchable settings and intents into Android for restricted operations. |
| Ui, Tide, Motion | Central spacing, colors, vector wallpaper and cancellable motion. System, light, dark and AMOLED choices. Theme changes refresh the foreground surface. Thai resources live in values-th. |
| WutKeyboard, KeyboardLayout, KeyboardStandard | Android InputMethodService protected by BIND_INPUT_METHOD. Use the current editor connection for insertion, cursor and clipboard actions. No typed history or network code. |
| FilesActivity, SafStorage, PerformanceActivity | Storage Access Framework selections and provider operations. Large folders use a cancellable background search with bounded results. Measure available counters and per-frame deadlines only while visible. Performance choices tune Home's caches and sampling. [Limits and counters](docs/tools.md) |
| Browser, UpdateActivity, UpdateSource, UpdateJob, UpdateAlerts, UpdatePolicy, UpdateInstall, UpdateResult | Resolve the external app, bind the visible release and installed package to each choice, schedule optional work, resume downloads on a validated network, validate APK identity and confirm actual installation. [Trust model](docs/update.md) |

## Shared Wut Keyboard

[Wut Browser](https://github.com/thanawutmalirum29-creator/Wut-Browser) supplies the original layouts, interaction patterns and web editor. The versioned [Wut Keyboard specification](keyboard/standard.json) in WutOS is now the common source for all Wut products. [Generation](keyboard/README.md) emits content-stamped bindings for the IME, Browser's Compose panel and the Browser JavaScript used on Web, Cloud and desktop receivers. Each renderer keeps platform controls, focus, accessibility and cancellation local. Browser input stays on Wut Keyboard by default where the editor supports it. The system picker is explicit. Only the active remote session receives remote edits.

A spec change ships in each product's next tested release. No website or repository supplies executable input code to the IME at runtime. [CloudPolicy](cloud/README.md) models local selection and single-operation consent for future WutOS cloud clients. Browser retains its own Local and Cloud implementation.

## Display, boot and power

The [APK controller](docs/display.md) uses lifecycle and generation checks to reject stale transitions. The saved visual scene can be Lock, Sleep or Ambient. Only a current, opted-in Sleep completion may enter Ambient after checking the schedule and battery. Off, Fast, Balanced and Smooth affect app motion. Authentication requests go through the Android system prompt on an already unlocked device. The app observes current power and lock state and closes foreground work on pause.

The [System Edition](docs/system.md) product inherits Android 17 Cuttlefish. The boot archive draws the Wut mark. A SystemUI observer reads upstream wakefulness, Doze, bouncer, Keyguard, foreground task and battery signals. The state vocabulary covers BOOTING, SCREEN_OFF, ALWAYS_ON_DISPLAY, WAKING, LOCKED, AUTHENTICATING, UNLOCKING, HOME, APP_ACTIVE and SLEEPING. DOZE_PULSE and DOZE_TRANSITION distinguish temporary illumination from SCREEN_OFF. The battery callback supplies charge state and level together. CHARGING can coexist with another state. The observer has no authority to authenticate, force display changes or grant access. Android retains WindowManager, power, biometrics, Quickstep, ART, HALs, SELinux and Verified Boot.

WutTasks runs as a separate platform-signed system_ext app on the reference product. The caller must be the bundled Home on the same unlocked foreground user. Only WutTasks receives the three Android task permissions. It queries background tasks through ActivityTaskManager, discards protected or out-of-scope entries, rechecks identity before each action and confirms removal. It never returns task data to the APK. Android Quickstep still handles global Overview gestures. SystemUI reports notification shade and Quick Settings expansion, interaction and availability to the boot and panel tests.

## Distribution

The APK and system image use the same Home sources. System Edition adds a guarded initial IME choice, framework overlays and a presigned import of the separately released Wut Browser. Android checks role eligibility and keeps existing choices. Browser only comes from the upstream repository. Home, Files and the Android IME follow the WutOS APK version. Browser upgrades independently. GitHub Actions periodically verifies the upstream signed APK and checks generated keyboard files against one Browser main revision. Only the signed stable channel supplies app updates. A System Edition build resolves it again or takes a verified tag.

The [WutOS APK workflow](BUILD.md) keeps PR test certificates separate from the owner-provisioned stable identity. A protected runner signs the aligned package without checking out source. Another runner checks continuity and exercises that signed artifact. A separate publication request must identify the successful main candidate run and the SHA-256 of the APK tested on hardware. A read-only job verifies provenance and package identity. Only the last job has release write permission. The job checks both draft asset digests before making the release public. Developer prereleases remain outside Update Center.

OS upgrades require a separate platform channel. Before enabling OTA, bind signed metadata to device, build fingerprint and rollback index, verify payload and AVB keys, stage on the inactive slot through update_engine on a compatible A/B device, verify post-boot health before marking success, and test rollback and recovery. No OTA distribution keys or payloads are included.
