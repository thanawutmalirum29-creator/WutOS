# WutOS upgrade regression

Use the SDK and JDK in [BUILD.md](../../BUILD.md). The test reads launcher sources at
[0.1.1](https://github.com/thanawutmalirum29-creator/WutOS/commit/37fb55aeb3d1db2debd2bf63d8f7ed26b8da7d7c)
and the current checkout. A shallow clone needs network access for that pinned commit.
Both APKs and an instrumentation APK are signed in a temporary directory under
`build/` with one isolated test key. The fixture refuses release credentials.

```bash
bash tests/upgrade/run.sh --build-only
# Select a fresh, unlocked, disposable emulator with adb devices.
ANDROID_SERIAL=emulator-5554 bash tests/upgrade/run.sh --device
```

The Android test runs before the normal hosted APK smoke test on test builds. It
refuses existing WutOS data, renders a Thai folder on Home, installs the new build
with `adb install -r`, and checks the installed APK bytes, first install time, UID,
private file, folder membership, dock, display settings, keyboard preferences and
Wi-Fi update choice. It removes only the two test packages after a successful check.
On GitHub-hosted test builds the suite first attempts the independently signed
test artifact, requires INSTALL_FAILED_UPDATE_INCOMPATIBLE, and verifies the
original APK and seeded data before proceeding to the same-signer upgrade.
Discard the AVD after a failed test.

This verifies Android replacement under one signer. The original published
Developer Preview used a separate test certificate. Its users cannot install this
build over that download. Stable publication tests its own exact artifacts separately.
