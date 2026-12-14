# Wut Keyboard 1.0.0

The WutOS repository owns [standard.json](standard.json). The Android IME, Wut Browser Compose keyboard and its Web, Cloud and desktop clients consume generated bindings. The original layouts came from [Wut Browser](https://github.com/thanawutmalirum29-creator/Wut-Browser/blob/c6ac4e9b3a2c8587daf31d696d6ca999cace76d4/app/src/main/assets/cloud/keyboard.js). The adapters incorporate the subsequent 0.1.9 editing, masking and accessibility changes. Preserve local input as the default inside Wut Browser. Switching to the Android IME is a user action.

Edit the rows, alternate characters and thresholds once. Bump the semantic version for each published change. Introduce a new major version for schema or operation changes, a minor for compatible additions, a patch for corrections. Version 1 uses one printable BMP character per key and up to eight alternatives. English capitals are derived. Thai combining marks have a dotted circle on the key only.

From WutOS with Wut-Browser checked out next to it, run the following.

```sh
python3 keyboard/generate.py --browser ../Wut-Browser
python3 keyboard/generate.py --check --browser ../Wut-Browser
bash scripts/test.sh
cd ../Wut-Browser
bash gradlew :core:test :app:testDebugUnitTest :app:assembleDebug
npm --prefix web run build
npm --prefix web run test:keyboard
node --test cloud/test/keyboard.test.mjs
```

Commit generated output with the same version and digest to each consumer. A normal offline Android build needs only its own checkout. No code, layout or user input is fetched at typing time. WutOS CI rejects stale Java output. Wut Browser testing uses the existing editor, WebView, remote receiver and transport, with preview masking and explicit system keyboard fallback. Browser deployments pick up changes via the regular signed browser release. Android IME updates ship with the containing WutOS APK.

The [Browser compatibility workflow](../.github/workflows/browser.yml) compares the two upstream bindings with the WutOS generator daily, on manual runs and on relevant pull requests. It reads the files as text from one revision of Browser main and records the revision in the job summary. Use this check to detect drift between repositories. Eligibility for installation still depends on the independently signed [stable release](../docs/update.md).

Renderer behavior stays in platform adapters. Browser inserts use the existing editor protocol. A connected desktop receiver can also handle Tab, Escape, arrows and modifiers. Only a selected remote input session should ever receive remote edits. A standalone WutOS remote desktop transport is pending. The IME sends edits to Android's current InputConnection, never to that receiver. See [Android usage and privacy](../docs/keyboard.md).
