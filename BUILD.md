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

[APK CI](.github/workflows/apk.yml) passes the same signed artifact to a fresh API 35 emulator. The one-time Alpha 1 publisher has been retired. Current jobs use an ephemeral test key and have read-only repository access. Keep the version name numeric (three components) so Update Center recognizes the installed package. A subsequent public release needs a protected signing job, a new code, matching checksums and tests on the exact signed APK. Checksums vary with the signing key and archive timestamps. The [Browser check](.github/workflows/browser.yml) and [system checks](.github/workflows/system.yml) are separate. The APK updater ignores alpha releases.

## System Edition

Follow [Cuttlefish setup](docs/system.md) for preflight, pinned repo sync, verified prebuilt, build, boot, smoke and stop. Use a dedicated Linux x86_64 host with KVM, 64 GB RAM and at least 400 GB free disk. Keep its AOSP checkout outside this repository. `bash system/check.sh` runs offline integration checks only. Run `bash system/tests/check_patches.sh` with Git, curl and GNU coreutils to verify the two patches against Android source over HTTPS. Never use the virtual phone images on physical hardware.
