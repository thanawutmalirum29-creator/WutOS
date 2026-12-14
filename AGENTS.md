# Working on WutOS

Start with [project state](PROJECT_STATE.md), [handoff](HANDOFF.md) and [next tests](NEXT_TASKS.md). Check the current branch, worktree, open PRs, release assets and failing checks in both repositories before editing related components. Keep unrelated user changes. Use a focused branch and PR. Merge only the reviewed HEAD after the relevant checks pass.

## Product boundaries

- Keep Home, Settings, Files, display previews and typing local. Build with native Android views and the SDK. Preserve Android 8 support, Thai and English strings, screen reader labels, resizing, orientation and animation-off behavior. Test slow devices.
- Wut Keyboard is the standard for all Wut products. Its original layouts came from Wut Browser. Change [the central spec](keyboard/standard.json), bump its semantic version and run [the generator and checks](keyboard/README.md) for both checkouts. Preserve existing editing, masking, touch and remote session behavior. Keep the Android IME optional in the APK. Allow changing it in System Edition. Never record keystrokes, clipboard contents, credentials or biometric material.
- [Wut Browser](https://github.com/thanawutmalirum29-creator/Wut-Browser) owns the browser source, app ID, signing key and stable release process. Change the browser there. Keep the browser independent from WutOS releases. Never use branch builds for consumer updates. Maintain [verification and data retention](docs/update.md), require Android consent and re-read installed versions.
- Label APK lock, power and ambient previews. Never intercept or bypass Keyguard, draw over it or take ownership of system calls, emergencies, alarms or power. Keep real SystemUI integration under system/. Retain upstream SELinux, AVB, framework, kernel and license obligations. Use disposable virtual devices first. Never flash a Cuttlefish image onto a phone.
- Do not commit secrets, signing stores, private traces, APKs, synced AOSP trees or real user data. Keep CI privileges narrow and signing out of PR jobs. Keep baseline functionality available without a server.

## Before handoff

Run the relevant steps in [BUILD.md](BUILD.md). Retain failing logs, test the fix and report skipped checks. Measure both versions before claiming an improvement. Update PROJECT_STATE.md and HANDOFF.md every session with revisions, commands, evidence, limitations and the next concrete checks. Keep architecture, roadmap, tasks, known issues, build and change history current. Distinguish model tests, device tests, published APKs and a booted system image.
