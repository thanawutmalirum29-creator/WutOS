# Home cold starts and keyboard payload

On a disposable emulator with setup completed, Balanced mode, no widget and a different IME selected, install each candidate using the same key. Disable automatic downloads and leave the same apps installed. Use the same emulator without a reboot. From WutOS run the following for each candidate.

```bash
adb -s "$ANDROID_SERIAL" install -r build/WutOS.apk
python3 benchmarks/home.py 5
```

The script force-stops only the WutOS package between launches. It records Android Activity Manager TotalTime and total process PSS three seconds after launch, with nearest-rank p95. A cold launch here means a fresh process. The OS can retain filesystem caches.

## Sample from 14 December 2026

The test used an API 26 x86 AVD in software emulation, 360 × 640 at 160 dpi. The second build defers creating the widget host and subscribing to widget changes until needed. It also adds the monochrome launcher icon. Both builds used versionCode 1.

| APK SHA-256 prefix | Launch samples in ms | Median | p95 | Median PSS in KiB |
| --- | --- | ---: | ---: | ---: |
| cba18127fcfc · before | 4485, 3329, 3049, 4210, 3475 | 3475 | 4485 | 15773 |
| 827af6555f7f · after | 2607, 2499, 3240, 3174, 2847 | 2847 | 3240 | 15696 |

The five samples per build describe this virtual machine only. They ran sequentially with variable host load, including a build during the baseline. The observed difference cannot be attributed solely to the widget change. Repeat in randomized order on the same physical test phone with matched thermal conditions before drawing performance conclusions. See [QA](../docs/qa.md) for frame, CPU, GPU and battery tracing.

A second check used Chromium 151.0.7922.34 at 390 × 844 with touch, a local receiver and 13 edits for Thai and English typing, movement, deletion and Enter. Serialized JSON occupied 607 bytes at Wut Browser c6ac4e9, 438 bytes on v0.1.9 and 438 bytes at 23fafc8. The shared keyboard preserved the 0.1.9 payload size. This measurement excludes transport, responses and rendering. See [Wut Browser's reproducible workload](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/23fafc85397d11bc29f2a990ecb9bd83e78eeb11/web/tests/keyboard-payload.mjs).
