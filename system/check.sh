#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for file in system/*.sh; do bash -n "$file"; done
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
python3 system/tests/check_product.py "$tmp"
python3 system/tests/check_controls.py
python3 -B system/tests/ota_test.py
python3 -B system/tests/ota_guest_test.py
python3 -B system/tests/recents_guest_test.py
python3 -B system/tests/task_probe_test.py
javac -Xlint:all -Werror -d "$tmp" system/systemui/DisplayController.java \
    system/tests/DisplayControllerTest.java system/keyboard/WutInitialIme.java system/tests/ime/*.java
javac -Xlint:all -Werror -d "$tmp" system/recents/src/dev/wut/tasks/TaskPolicy.java system/tests/TaskPolicyTest.java
java -cp "$tmp" dev.wut.tasks.TaskPolicyTest
java -cp "$tmp" com.android.systemui.wutos.DisplayControllerTest
java -cp "$tmp" com.android.server.inputmethod.WutInitialImeTest

# Simulate an unrelated phone. The smoke runner must stop at read-only identity checks.
export ADB_LOG="$tmp/adb.log"
cat > "$tmp/adb" <<'SH'
#!/usr/bin/env bash
echo "$*" >> "$ADB_LOG"
case "$*" in
    '-s unrelated shell getprop sys.boot_completed') echo 1 ;;
    '-s unrelated shell getprop ro.product.name') echo other_phone ;;
    *) exit 2 ;;
esac
SH
chmod +x "$tmp/adb"
if PATH="$tmp:$PATH" bash system/smoke.sh unrelated; then
    echo "Unexpected smoke acceptance of unrelated phone." >&2
    exit 1
fi
grep -q 'getprop ro.product.name' "$ADB_LOG"
if grep -v ' shell getprop ' "$ADB_LOG"; then
    echo "Smoke runner attempted to change an unrelated phone." >&2
    exit 1
fi
echo 'Cuttlefish-only smoke guard passed.'
bash system/tests/smoke_test.sh "$tmp"
