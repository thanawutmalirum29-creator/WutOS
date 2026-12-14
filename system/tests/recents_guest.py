"""English, unlocked, disposable WutOS phone only. Cancel removal and resume a Settings task."""
import os
from pathlib import Path
import re
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import smoke

TASKS = "dev.wut.tasks"
SETTINGS = "com.android.settings"
ROW = "Settings " + SETTINGS


def check(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def settings_task(dump):
    # Android 17 r2 Task.dump and ActivityRecord.toString. Never print or persist the dump.
    ids = re.findall(r"(?m)^\s*topResumedActivity=ActivityRecord\{[0-9a-f]+ u0 "
                     r"com\.android\.settings/\S+ t(\d+)\}\s*$", dump)
    check(len(ids) == 1, "Expected a single resumed Settings task for user 0")
    return ids[0]


def require_guest(shell):
    for name, value in (("ro.product.name", "wutos_cf_x86_64_phone"), ("ro.hardware", "cutf_cvm"),
                        ("ro.hardware.virtual_device", "1"), ("ro.build.type", "userdebug"),
                        ("ro.build.version.sdk", "37"), ("sys.boot_completed", "1")):
        check(shell("getprop", name) == value, "Expected the WutOS virtual phone")
    check(shell("getenforce") == "Enforcing" and shell("am", "get-current-user") == "0",
          "Expected user 0 and enforcing SELinux")
    check(shell("pm", "path", TASKS) == "package:/system_ext/app/WutTasks/WutTasks.apk",
          "Expected the built-in task manager")


def exercise(shell, ui):
    require_guest(shell)
    ui.home()
    ui.wait_for("Open all apps", required="Wut Recents")
    # An explicit external launch without Home as the result recipient must finish immediately.
    shell("am", "start", "-W", "-n", TASKS + "/.TasksActivity")
    ui.wait_for("Open all apps", required="Wut Recents")
    check("Status: ok" in shell("am", "start", "-W", "-a", "android.settings.SETTINGS"),
          "Android Settings launch failed")
    ui.wait_for(package=SETTINGS)
    original = settings_task(shell("dumpsys", "activity", "activities"))
    ui.home()
    ui.tap(ui.wait_for("Wut Recents", required="Open all apps"))

    def press(target, required):
        ui.tap(ui.wait_for(target, required=required, package=TASKS))

    lock, unlock = "Lock · " + ROW, "Unlock · " + ROW
    remove = "Remove task · " + ROW
    press(lock, ROW)
    press(unlock, ROW)
    press(remove, lock)
    # Never press the positive button, use Android Back to cancel the dialog.
    ui.wait_for("Remove the task for com.android.settings from Android Recents? Unsaved work may be lost.", package=TASKS)
    shell("input", "keyevent", "BACK")
    press(ROW, remove)
    ui.wait_for(package=SETTINGS)
    check(original == settings_task(shell("dumpsys", "activity", "activities")),
          "A new Settings task replaced the original")


if __name__ == "__main__":
    if len(sys.argv) != 2 or not sys.argv[1] or sys.argv[1].startswith("-"):
        sys.exit("Use verify-recents with an explicit ADB serial.")
    os.environ["ANDROID_SERIAL"] = sys.argv[1]
    try:
        exercise(lambda *cmd: smoke.adb("shell", *cmd).decode().strip(), smoke)
        print("WutTasks caller rejection, lock, unlock, removal cancellation and same-task resume passed.")
    except (OSError, RuntimeError, subprocess.SubprocessError):
        sys.exit("Guest Recents test failed. Check the unlocked English test image and Home setup.")
