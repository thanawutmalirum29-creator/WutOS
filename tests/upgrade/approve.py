"""Confirm a synthetic, same-signer WutOS replacement on a disposable hosted API 35 emulator."""
import hashlib
from pathlib import Path
import subprocess
import sys
import time

from smoke import PACKAGE, adb, screenshot, tap, wait_for
from update_smoke import INSTALLERS, SETTINGS, SOURCE, check_ci

check_ci()
if len(sys.argv) != 2:
    sys.exit("Expected the local signed candidate")
candidate = hashlib.sha256(Path(sys.argv[1]).read_bytes()).hexdigest()
adb("shell", "am", "start", "-W", "-a", "android.settings.MANAGE_UNKNOWN_APP_SOURCES",
    "-d", "package:" + PACKAGE)
tap(wait_for(SOURCE, package=SETTINGS, required="Wut Home"))
adb("shell", "input", "keyevent", "BACK")
process = subprocess.Popen(["adb", "shell", "am", "instrument", "-w", "-r", "-e", "phase",
                            "stage", "dev.wut.os.upgrade.test/dev.wut.os.SelfUpdate"])
try:
    approve = wait_for("Update", "UPDATE", package=INSTALLERS, required="Wut Home")
    screenshot("self-update-approval")
    tap(approve)
    deadline = time.monotonic() + 80
    while time.monotonic() < deadline:
        path = adb("shell", "pm", "path", PACKAGE).decode().strip().removeprefix("package:")
        if path.startswith("/data/app/") and path.endswith("/base.apk"):
            installed = adb("shell", "sha256sum", path).decode().split()[0]
            if installed == candidate:
                break
        time.sleep(1)
    else:
        raise RuntimeError("Wut Home did not install the signed candidate byte-for-byte")
    process.wait(timeout=20)
    adb("shell", "am", "wait-for-broadcast-idle")
    print("Android approved Wut Home self-update and installed the expected SHA-256", candidate)
finally:
    if process.poll() is None:
        process.terminate()
        process.wait(timeout=10)
