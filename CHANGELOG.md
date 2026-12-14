# Changes

## 0.2.0 · development, build 3

- Open [Wut Recents and Control Center](docs/control.md) from Home. Reopen, lock, remove or disable recent launch history locally. Tool pages share Back, Home and Recents actions.
- Export and preview a [settings backup](docs/settings-backup.md). Launch history, credentials and update permissions stay out of the export.
- Opt into daily update alerts separately from Wi-Fi prefetch. Recheck installation identity after a process replacement. The System Edition Home package stays on the system channel.
- Search beyond the first 2,000 folder entries in Wut Files. New requests cancel previous scans. Results stay bounded.
- Restart Wut Performance measurements and see how many observed frames exceeded their Android deadlines on supported devices.
- Show the GitHub API retry time in Thai or English and share quota waits across update checks.
- Verify general HTTP and HTTPS handling before opening browser defaults. Check the two upstream Wut Keyboard bindings against the central spec in CI.
- Guide the owner through [offline key backup and recovery](docs/signing.md). Separate signing from publication. Verify the tested APK digest, candidate run, version and both draft assets before release.
- Add [WutTasks](docs/system.md) to Cuttlefish for foreground-user task switching and confirmed removal. Test task continuity and confirmed removal with an isolated test app. Verify SystemUI shade and Quick Settings state against Android.
- Check Wut Home and Browser installation identities, full Virtual A/B packages and read-only boot evidence before and after a separate Cuttlefish update. Guest testing and production OTA remain pending.
- Record Cuttlefish build hashes and compare Android and WutOS files with the running guest before changing roles.

## 0.1.1 · [APK Edition developer preview 1](https://github.com/thanawutmalirum29-creator/WutOS/releases/tag/v0.1.1-dev.1), build 2

- Added optional AOD after preview Sleep. Wake cancels pending transitions. An expired preview returns to Sleep, including after a pause.
- Cancel held keyboard actions on multi-touch and input changes. Added a separate Android editor fixture for Thai, English, delete repeat, protected fields and IME restoration.
- Bind Update Center choices to the displayed release and installed package through retries, Wi-Fi changes, permission prompts and staging. Preserve usable partial files on an empty response.
- Read the edition and package version at runtime. Retired the one-time Alpha 1 publishing job. Existing release files are unchanged.
- Extended the Android 17 SystemUI observer for Doze pulses, transitions and battery level. Added smoke checks for stale snapshots and inconsistent power readings.

## 0.1.0-alpha.1 · APK Edition

- Added a native Thai and English Home app with drawer, installed app search, dock, folders, widget slot, wallpapers, accessible theme settings and Android default app controls.
- Added the Android Wut Keyboard IME and version 1.0.0 of the shared standard derived from Wut Browser. Added offline Thai, English, symbols, alternatives, repeating deletion, navigation, clipboard actions and appearance controls.
- Added lock, wake, sleep, unlock and AOD previews with foreground-only motion and optional Android authentication testing.
- Added scoped file operations, performance readings, app-level tuning, optional upstream Browser installation and the stable-only Wut Update Center.
- Added host tests, Android tests, emulator screenshots, checksum and signed test APK workflows. The alpha is for evaluation under an existing Android installation.

## System Edition · development

- Pinned an Android 17 Cuttlefish product with Home, a verified upstream Browser import, IME selection, boot graphics, SystemUI state observation and build and smoke scripts. Hardware support and OTA remain future work.
