#!/usr/bin/env python3
"""Launch the verified upstream stable Browser through Home on a fresh CI AVD."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import time

from smoke import adb, home, initial_home, labels, screenshot, tap, wait_for


def require(ok, reason):
    if not ok:
        raise RuntimeError(reason)


def foreground():
    tasks = adb("shell", "dumpsys", "activity", "activities").decode()
    return any("dev.wut.browser/" in line and "ResumedActivity" in line
               for line in tasks.splitlines())


def launch(update_center=False, upgrade=False):
    update_center = update_center or upgrade
    if update_center:
        from update_smoke import check_ci, install_from_home, upgrade_from_home, verify_retained_language
        check_ci()
    require(adb("shell", "getprop", "ro.kernel.qemu").strip() == b"1", "Select a fresh emulator")
    installed = adb("shell", "pm", "list", "packages").splitlines()
    for package in (b"dev.wut.os", b"dev.wut.browser"):
        require(b"package:" + package not in installed, "Use an empty test device")
    directory = Path("build")
    manifest = json.loads((directory / "browser.json").read_text(encoding="utf-8"))
    browser = directory / "WutBrowser.apk"
    require(manifest["package"] == "dev.wut.browser" and
            hashlib.sha256(browser.read_bytes()).hexdigest() == manifest["sha256"],
            "Build-time verification and device input differ")
    home_apk = directory / "WutOS.apk"
    for apk in ((home_apk,) if update_center else (browser, home_apk)):
        require(b"Success" in adb("install", str(apk), timeout=180), "Installation failed")
    if update_center:
        # Let Android finish package and input-method registration before touching Home.
        adb("shell", "am", "wait-for-broadcast-idle")
        welcome = initial_home()
        if "Explore Wut Home" in labels(welcome):
            tap(welcome)
        wait_for("Open all apps", required="Browser")
        if upgrade:
            upgrade_from_home(manifest)
        else:
            install_from_home(manifest)
    package = adb("shell", "dumpsys", "package", "dev.wut.browser").decode()
    code = re.search(r'\bversionCode=(\d+)\b', package)
    require(code and code[1] == str(manifest["code"]) and
            any(row.strip() == f'versionName={manifest["version"]}' for row in package.splitlines()),
            "Installed version mismatch")
    welcome = initial_home()
    if "Explore Wut Home" in labels(welcome):
        tap(welcome)
    tap(wait_for("Browser"))
    deadline = time.monotonic() + 90
    while not foreground():
        require(time.monotonic() < deadline, "The Browser never resumed")
        time.sleep(1)
    # Startup failure can come after Android resumes the activity.
    time.sleep(8)
    require(foreground(), "The Browser exited during startup")
    screenshot("browser-from-home")
    if upgrade:
        verify_retained_language(manifest)
    events = adb("logcat", "-d", "-b", "events", "-s", "am_crash:I", "am_anr:I")
    require(b"dev.wut.browser" not in events and b"dev.wut.os" not in events,
            "Browser or Home crash or ANR")
    home()
    wait_for("Lock preview")
    print(f'Wut Home opened signed Wut Browser {manifest["version"]} ({manifest["code"]})')


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--update-center", action="store_true",
                      help="Use the live Update Center and Android installer on the hosted CI emulator")
    mode.add_argument("--upgrade", action="store_true",
                      help="Use Update all and check retained language on a second hosted CI emulator")
    launch(**vars(parser.parse_args()))
