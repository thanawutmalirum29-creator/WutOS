# Build and verify WutOS

## APK Edition

Use Linux, JDK 21 with keytool, Python 3.10+, Git, zip, unzip and Android SDK command-line tools. CI uses command-line tools 13114758. Point ANDROID_HOME to the SDK and put its command-line tools and platform-tools on PATH. Review and accept the Android SDK licenses for your environment.

```bash
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platform-tools' 'platforms;android-36' 'build-tools;36.0.0'
bash scripts/verify.sh
(cd build && sha256sum -c WutOS.apk.sha256)
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs build/WutOS.apk
```

The build uses aapt2, javac, D8, zipalign and apksigner. After SDK setup these steps can run offline. Run `bash scripts/test.sh` for the host suites, `bash scripts/build.sh` for the APK alone. The verification script also checks the permission and dependency policy, generated keyboard, locale parity and lint. See `build/lint.txt`. The generated classes target Java 8. Minimum Android API 26, target 36.

On a clean English **test emulator** select its serial from `adb devices`. Set ANDROID_SERIAL to that serial when using multiple targets. The smoke test installs the indicated APK and opens apps. Do not use personal profiles.

```bash
# On a fresh emulator before smoke, outside the release environment
bash tests/upgrade/run.sh --device
python3 scripts/smoke.py build/WutOS.apk
bash tests/ime/device/run.sh
bash tests/tools/device/run.sh
```

Use `WUT_SMOKE_TIMEOUT=180` on slow software emulation. Review the screenshots and [test matrix](docs/qa.md). Follow the [IME test](docs/keyboard.md) and [update scenarios](docs/update.md). A different signing key prevents in-place replacement. Use a separate fresh emulator in that case.

## Repositories and release checks

```bash
python3 keyboard/generate.py --check --browser ../Wut-Browser
python3 scripts/browser-release.py --output build/WutBrowser.apk
bash system/check.sh
```

The first command expects matching [Wut Keyboard](keyboard/README.md) revisions in adjacent checkouts. Normal APK builds use checked-in bindings. The second requires network access and verifies the latest public stable Browser release. Use `--tag v0.2.0` for a fixed reference and a separate output file for each baseline. The optional WUT_RELEASE_READ_TOKEN is limited to GitHub release metadata requests. It is never bundled in the application.

By default a test key is created in build/test.p12 and reused in that working directory. For a controlled signing job, provide WUT_KEYSTORE, WUT_ALIAS, WUT_STORE_PASSWORD and WUT_KEY_PASSWORD through protected secrets outside Git. Record the app ID, versionCode, version, certificate SHA-256, APK hash, source SHA and test evidence. Preserve the key across upgrades and increment the code. Never use the test key for stable distribution.

[APK CI](.github/workflows/apk.yml) passes the same signed artifact to a fresh API 35 emulator. Pushes, PRs and manual runs with an empty version use isolated test keys. These hosted tests also run the [WutOS migration and self-update suite](tests/upgrade/README.md) on a disposable emulator before the ordinary APK smoke test. Wut Update Center ignores prereleases. [Browser compatibility](.github/workflows/browser.yml) and [system checks](.github/workflows/system.yml) run separately.

### Publish a stable APK

1. Follow the [key and recovery guide](docs/signing.md) once. Restrict the GitHub Environment `wutos-signing` to main. Retain the original PKCS12 backup, password and certificate fingerprint separately. Never enter a key or password as a workflow input.
2. Increase both versionName (three numeric components above 0.1.1) and versionCode (above 2) in the launcher manifest. Review changes to the app, workflows and changelog. Merge after the applicable checks pass. Verify the intended SHA on main and confirm no earlier publication is pending.
3. Open [Actions → APK Edition](https://github.com/thanawutmalirum29-creator/WutOS/actions/workflows/apk.yml), Run workflow, choose **main** and type the exact version without v. This prepares a signed test candidate. It cannot publish. Approve the signing environment only for the reviewed revision.
4. CI runs host tests, builds the unsigned APK and lints before signing. Only the signing step on a fresh runner receives secrets. The Android job checks package, version, certificate, v2/v3, alignment and previously published stable bytes. When a preceding stable exists, it installs that version before installing this build with `adb install -r` and compares app ID, first install time and installed bytes. The first stable uses a clean install. Home, display, IME and storage tests must pass.
5. After a successful signed run, download its `signed-candidate` artifact for the [phone and tablet checks](docs/qa.md). The repository is public. Treat CI artifacts as publicly readable. Compare the signing fingerprint to the offline record, check the checksum, and record the exact APK SHA-256 on both test devices. Keep the QA evidence with the source SHA and run ID. An APK hash confirms file identity. The release operator must review actual QA results.
6. Only after all gates pass, dispatch [Publish tested APK](https://github.com/thanawutmalirum29-creator/WutOS/actions/workflows/publish.yml) on **main** with the original numeric run ID and the 64 lowercase hexadecimal digits of the tested APK SHA-256. This requests public distribution. A read-only job checks the source, job outcomes, artifact ID, version, certificate, digest and baseline again. A changed main or expired artifact requires a fresh candidate and QA. Only the final job can write a release. It downloads that same artifact by ID without rebuilding, checks main, refuses an existing tag or release, and compares both draft asset digests before publication. Verify the public tag, download `WutOS.apk` and `WutOS.apk.sha256`, then run the checksum and apksigner commands above. Record the URL, source and run IDs and both fingerprints in PROJECT_STATE.md. If a job stops after creating a draft, inspect its source and bytes before any recovery. Do not overwrite a published tag or replace a key.

## System Edition

Follow [Cuttlefish setup](docs/system.md) for preflight, pinned repo sync, verified prebuilt, build, boot, smoke and stop. Use a dedicated Linux x86_64 host with KVM, 64 GB RAM and at least 400 GB free disk. Keep its AOSP checkout outside this repository. `bash system/check.sh` runs offline integration checks only. Run `bash system/tests/check_patches.sh` with Git, curl and GNU coreutils to verify the two patches against Android source over HTTPS. Run `bash system/tests/compile_recents.sh` with the SDK and JDK above to check WutTasks against a hash-pinned Android 17 framework JAR. This is a compile check. Use `verify-boot` and then `verify-recents` on the unlocked disposable English guest after onboarding. Follow [the OTA steps](docs/system.md) for local test artifacts, replay and read-only slot verification. Never use the virtual phone images on physical hardware.
