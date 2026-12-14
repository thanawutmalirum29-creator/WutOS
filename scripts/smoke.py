#!/usr/bin/env python3
"""Exercise an APK on a clean, unlocked, English AOSP emulator. See docs/qa.md."""

import os
from pathlib import Path
import re
import subprocess
import sys
import time
from xml.etree import ElementTree as ET

PACKAGE = "dev.wut.os"
EDIT = "android.widget.EditText"
TIMEOUT = int(os.getenv("WUT_SMOKE_TIMEOUT", "45"))
OUTPUT = Path("build")


def adb(*args, timeout=TIMEOUT):
    return subprocess.check_output(["adb", *args], timeout=timeout)


def events():
    log = adb("logcat", "-d", "-b", "events", "-v", "epoch", "-s", "am_crash:I", "am_anr:I")
    return {line for line in log.splitlines() if PACKAGE.encode() in line}


def labels(node):
    return {" ".join(node.get(key, "").split()) for key in ("text", "content-desc")}


def pixel_launcher_wait(tree):
    # A stock-launcher ANR can surface over a healthy Wut Home during emulator boot.
    # Accept only the Android dialog for that exact other package and its Wait action.
    dialog = [n for n in tree.iter("node") if n.get("package") == "android"]
    if not any(n.get("text", "").replace("’", "'") == "Pixel Launcher isn't responding"
               for n in dialog):
        return None
    return next((n for n in dialog if n.get("resource-id") == "android:id/aerr_wait"
                 and n.get("text") == "Wait" and n.get("enabled") == "true"), None)


def wait_for(*targets, package=PACKAGE, query=None, required=None, initial=False):
    """Return one visible target. An EditText containing the query is never the result."""
    packages = (package,) if isinstance(package, str) else package
    print("Waiting for", " or ".join(targets) or package, flush=True)
    deadline = time.monotonic() + TIMEOUT
    # Dump to a unique file so a failed dump cannot return an earlier view.
    command = ('file=$(mktemp /data/local/tmp/wut.XXXXXX) || exit 1; '
               'trap \'rm -f "$file"\' EXIT; uiautomator dump "$file" >/dev/null && cat "$file"')
    last = "no UI hierarchy"
    error = None
    while time.monotonic() < deadline:
        try:
            tree = ET.fromstring(adb("shell", command, timeout=max(1, deadline - time.monotonic())))
            if initial and os.getenv("GITHUB_ACTIONS") == "true":
                stock_wait = pixel_launcher_wait(tree)
                if stock_wait is not None and adb("shell", "getprop", "ro.kernel.qemu").strip() == b"1":
                    initial = False
                    print("Stock Pixel Launcher stalled during boot. Selecting Wait once.", flush=True)
                    screenshot("pixel-launcher-wait")
                    tap(stock_wait)
                    continue
            nodes = [n for n in tree.iter("node") if n.get("package") in packages
                     and n.get("enabled") == "true" and n.get("bounds") != "[0,0][0,0]"]
            last = "visible packages " + repr({n.get("package") for n in tree.iter("node")})
            typed = not query or any(n.get("class") == EDIT and query.casefold() ==
                                     n.get("text", "").casefold() for n in nodes)
            if typed and (not required or any(required in labels(n) for n in nodes)):
                for node in nodes:
                    if not targets or (node.get("class") == EDIT and EDIT in targets):
                        return node
                    if node.get("class") != EDIT and (labels(node).intersection(targets)
                                                      or node.get("resource-id") in targets):
                        return node
        except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired) as exc:
            error = type(exc).__name__
        time.sleep(0.25)
    if os.getenv("GITHUB_ACTIONS") == "true":
        screenshot("missing-target")
    raise RuntimeError(f"Missing {targets} in {package} with query={query}, required={required}. "
                       f"{last}, last dump error={error}")


def tap(node):
    left, top, right, bottom = map(int, re.findall(r"-?\d+", node.attrib["bounds"]))
    if right <= left or bottom <= top:
        raise RuntimeError("Empty touch bounds")
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))


def screenshot(name):
    png = adb("exec-out", "screencap", "-p")
    if not png.startswith(b"\x89PNG\r\n\x1a\n") or b"IEND" not in png[-12:]:
        raise RuntimeError(f"Invalid screenshot {name}")
    (OUTPUT / f"{name}.png").write_bytes(png)


def home():
    result = adb("shell", "am", "start", "-W", "-a", "android.intent.action.MAIN",
                 "-c", "android.intent.category.HOME", "-n", PACKAGE + "/.HomeActivity")
    if b"Status: ok" not in result:
        raise RuntimeError("Android did not finish starting Home")


def initial_home():
    # On a fresh emulator the stock Home can take focus as the boot broadcast completes.
    # Retry only the initial launch, only if the foreground has moved to a stock launcher.
    home()
    try:
        return wait_for("Explore Wut Home", "Open all apps", initial=True)
    except RuntimeError:
        tasks = adb("shell", "dumpsys", "activity", "activities").decode()
        resumed = [line for line in tasks.splitlines() if "ResumedActivity" in line]
        if not any("com.android.launcher3/" in line or "com.google.android.apps.nexuslauncher/" in line
                   for line in resumed):
            raise
        print("Stock launcher resumed during boot, opening Wut Home again", flush=True)
        home()
        return wait_for("Explore Wut Home", "Open all apps")


def check_controls():
    # The visible percentage and accessible label vary with the emulator battery.
    control = PACKAGE + ":id/control_toggle"
    handle = wait_for(control)
    if not handle.get("content-desc", "").startswith("Open Wut Control Center"):
        raise RuntimeError("Missing accessible control handle label")
    left, top, right, bottom = map(int, re.findall(r"-?\d+", handle.get("bounds")))
    # Pull from the clock next to the handle. A simple tap there cannot open the panel.
    x = str(left - (right - left) // 2)
    y = (top + bottom) // 2
    adb("shell", "input", "swipe", x, str(y), x, str(y + 2 * (bottom - top)), "260")
    wait_for("Wi-Fi", required="Wut Control Center")
    screenshot("control-center")
    adb("shell", "input", "keyevent", "BACK")
    tap(wait_for(control))
    tap(wait_for("Brightness", required="Bluetooth"))
    wait_for(package="com.android.settings")
    adb("shell", "input", "keyevent", "BACK")
    wait_for(control)
    print("Control Center pull, Back, tap and Android display shortcut passed.")


def check_recents():
    tap(wait_for("Wut Recents"))
    tap(wait_for("Lock Settings in Recents", required="Settings"))
    wait_for("Unlock Settings in Recents")
    # Recents uses FLAG_SECURE. Android 8 returns no screenshot bytes for this window.
    adb("shell", "input", "keyevent", "BACK")
    tap(wait_for(PACKAGE + ":id/control_toggle"))
    tap(wait_for("Wut Recents", required="Wut Control Center"))
    tap(wait_for("Unlock Settings in Recents"))
    tap(wait_for("Settings", required="Remove Settings from Recents"))
    wait_for(package="com.android.settings")
    home()
    tap(wait_for("Wut Settings"))
    tap(wait_for("Wut Recents"))
    tap(wait_for("Clear unlocked entries", required="Settings"))
    wait_for("No recent apps")
    tap(wait_for("Go to Wut Home"))
    wait_for("Open all apps")
    print("Recents launch, lock, Back, panel, reopen, clear and Home navigation passed.")


def check_sleep_aod():
    # Only alter battery simulation on the disposable emulator used by this suite.
    if adb("shell", "getprop", "ro.kernel.qemu").strip() != b"1":
        print("Skipping simulated battery level outside the emulator")
        return
    bounds = wait_for().get("bounds")
    left, top, right, bottom = map(int, re.findall(r"-?\d+", bounds))
    x = str(left + (right - left) // 3)
    margin = (bottom - top) // 6

    def scroll(down):
        start, end = str(bottom - margin), str(top + margin)
        if not down:
            start, end = end, start
        for _ in range(3):
            adb("shell", "input", "swipe", x, start, x, end, "240")

    def toggle(checked):
        title = "Show AOD after Sleep in the preview"
        switch = wait_for(title, title + " ON", title + " OFF")
        if switch.get("checked") != str(checked).lower():
            raise RuntimeError("Unexpected Sleep to AOD setting")
        return switch

    scroll(True)
    tap(toggle(False))
    toggle(True)
    screenshot("aod-settings")
    scroll(False)
    tap(wait_for("Open lock preview"))
    tap(wait_for("Sleep", required="Wut Lock · Preview"))
    wait_for("Wake", required="AOD · Preview")
    screenshot("sleep-aod")
    try:
        adb("shell", "dumpsys", "battery", "set", "level", "15")
        wait_for("Wake", required="Display still on · Preview only")
        screenshot("aod-cutoff")
    finally:
        adb("shell", "dumpsys", "battery", "reset")
    tap(wait_for("Wake", required="Display still on · Preview only"))
    tap(wait_for("Close", required="Preview unlock"))
    wait_for("Open lock preview")
    scroll(True)
    tap(toggle(True))
    toggle(False)
    scroll(False)
    wait_for("Open lock preview")
    print("Opt-in Sleep to AOD, 15% cutoff, wake and reset passed.")


def exercise(apk):
    OUTPUT.mkdir(exist_ok=True)
    if b"Success" not in adb("install", "-r", apk, timeout=max(120, TIMEOUT)):
        raise RuntimeError("APK installation failed")
    # The input method service refreshes asynchronously after the package broadcast.
    deadline = time.monotonic() + TIMEOUT
    while b"dev.wut.os/.WutKeyboard" not in adb("shell", "ime", "list", "-a", "-s").splitlines():
        if time.monotonic() >= deadline:
            raise RuntimeError("Wut Keyboard was not registered by Android")
        time.sleep(0.5)
    drawer = initial_home()
    if "Explore Wut Home" in labels(drawer):
        tap(drawer)
        drawer = wait_for("Open all apps")
    screenshot("home")
    check_controls()
    tap(wait_for("Open all apps"))
    tap(wait_for(EDIT))
    adb("shell", "input", "text", "Settings")
    result = wait_for("Settings", query="Settings")
    screenshot("search")
    tap(result)
    wait_for(package="com.android.settings")

    home()
    check_recents()
    tap(wait_for("Lock preview"))
    sleep = wait_for("Sleep", required="Wut Lock · Preview")
    screenshot("lock")
    tap(sleep)
    wake = wait_for("Wake", required="Display still on · Preview only")
    screenshot("sleep")
    tap(wake)
    tap(wait_for("Always On Display preview", required="Preview unlock"))
    wake = wait_for("Wake", required="AOD · Preview")
    screenshot("aod")
    tap(wake)
    tap(wait_for("Preview unlock"))
    tap(wait_for("Wut Settings"))
    tap(wait_for(EDIT))
    adb("shell", "input", "text", "Lock")
    tap(wait_for("Lock & display", query="Lock"))
    wait_for("Open lock preview", required="Clock & wallpaper")
    screenshot("lock-settings")
    check_sleep_aod()


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Usage: python3 scripts/smoke.py build/WutOS.apk")
    before = events()
    try:
        exercise(sys.argv[1])
    finally:
        if events() - before:
            raise RuntimeError("Android logged a WutOS crash or ANR during this run")
    print("Wut Home, external Settings launch, lock previews and settings search passed.")
