#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
python3 scripts/check.py
bash scripts/test.sh
bash scripts/build.sh
"$sdk/cmdline-tools/latest/bin/lint" --exitcode --sdk-home "$sdk" \
    --sources apps/launcher/src --classpath "$sdk/platforms/android-36/android.jar" \
    --text build/lint.txt apps/launcher
tail -1 build/lint.txt
