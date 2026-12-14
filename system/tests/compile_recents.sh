#!/usr/bin/env bash
# Compile only. The SHA-pinned Android 17 framework is never executed or packaged.
set -euo pipefail
cd "$(dirname "$0")/../.."
d=$(mktemp -d)
trap 'rm -rf -- "$d"' EXIT
bt="${ANDROID_HOME:?}/build-tools/36.0.0"
api="$ANDROID_HOME/platforms/android-36/android.jar"
v=17-robolectric-16653203
jar_path=${ANDROID_17_COMPILE_JAR:-$d/framework.jar}
if [[ -z ${ANDROID_17_COMPILE_JAR:-} ]]; then
    curl --fail --silent --show-error --retry 2 --max-time 150 \
        "https://repo.maven.apache.org/maven2/org/robolectric/android-all/$v/android-all-$v.jar" -o "$jar_path"
fi
echo "60f983b8bf180fa0790596c22a130c79ecf18b6d991b719de23100d4d6ff61a1  $jar_path" | sha256sum -c -
"$bt/aapt2" compile --dir system/recents/res -o "$d/res.zip"
"$bt/aapt2" link -I "$api" --manifest system/recents/AndroidManifest.xml --java "$d" \
    -o "$d/res.apk" "$d/res.zip"
javac -proc:none -encoding UTF-8 -classpath "$jar_path" -d "$d/classes" \
    "$d/dev/wut/tasks/R.java" system/recents/src/dev/wut/tasks/*.java
jar cf "$d/tasks.jar" -C "$d/classes" .
"$bt/d8" --min-api 36 --lib "$jar_path" --output "$d" "$d/tasks.jar"
test -s "$d/classes.dex"
echo 'WutTasks resources, Android 17 API compilation and DEX passed. Soong and guest checks are separate.'
bash system/tests/task_probe/run.sh --build-only
