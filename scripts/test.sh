#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}
mkdir -p build
out=$(mktemp -d "$PWD/build/unit.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
src=apps/launcher/src/dev/wut/os
python3 keyboard/generate.py --check
python3 -m unittest discover -s tests/release -p "test_*.py"
javac -encoding UTF-8 --release 8 -Xlint:all,-options -cp "$sdk/platforms/android-36/android.jar" \
    -d "$out" cloud/src/dev/wut/os/CloudPolicy.java "$src"/{DisplayController,KeyboardStandard,KeyboardLayout,UpdatePolicy,HomeModel,SettingsBackup,ToolsPolicy}.java tests/*/*Test.java
for test in tests/*/*Test.java; do
    echo "Running $test"
    java -ea -cp "$out" "dev.wut.os.$(basename "$test" .java)"
done
