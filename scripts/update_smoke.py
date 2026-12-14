"""End-to-end installation and upgrade through Wut Update Center on disposable CI emulators."""
import hashlib
import json
import os
from pathlib import Path
import re
import struct
import time

from smoke import EDIT, adb, home, screenshot, tap, wait_for

BROWSER = "dev.wut.browser"
SETTINGS = "com.android.settings"
INSTALLERS = ("com.android.packageinstaller", "com.google.android.packageinstaller")
RETRY = "Verify and install"
SOURCE = "Allow from this source"


def check_ci():
    if (os.getenv("GITHUB_ACTIONS") != "true" or os.getenv("RUNNER_ENVIRONMENT") != "github-hosted"
            or adb("shell", "getprop", "ro.kernel.qemu").strip() != b"1"
            or adb("shell", "getprop", "ro.build.version.sdk").strip() != b"35"):
        raise RuntimeError("Update installation test requires the disposable GitHub-hosted API 35 AVD")


def absent():
    if b"package:" + BROWSER.encode() in adb("shell", "pm", "list", "packages").splitlines():
        raise RuntimeError("Unexpected installation before confirmation")


def installer(action):
    # Only accept the Android installer for the expected app on the empty CI image.
    button = wait_for(action, action.upper(), package=INSTALLERS, required="Wut Browser")
    screenshot("update-android-" + action.lower())
    tap(button)


def approval_message(manifest):
    version = manifest["version"]
    explanation = (f"The file for Wut Browser {version} passed verification. To continue, allow "
                   "Wut Home to install apps from this source in Android settings. Android will "
                   "ask you to confirm. You can revoke access afterward.")
    return explanation


def allow_source(explanation):
    tap(wait_for("Open Android settings", "OPEN ANDROID SETTINGS", required=explanation))
    switch = wait_for(SOURCE, package=SETTINGS, required="Wut Home")
    screenshot("update-source")
    tap(switch)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")


def installed_digest(manifest):
    paths = adb("shell", "pm", "path", BROWSER).decode().splitlines()
    if len(paths) != 1 or not paths[0].startswith("package:/data/app/") or not paths[0].endswith("/base.apk"):
        raise RuntimeError("Expected a single installed Browser APK")
    installed = adb("shell", "sha256sum", paths[0].removeprefix("package:")).decode().split()[0]
    if installed != manifest["sha256"]:
        raise RuntimeError("Installed bytes differ from the independently verified stable APK")
    return installed


def install_from_home(manifest):
    check_ci()
    absent()
    tap(wait_for("Browser"))
    tap(wait_for("Get Wut Browser from GitHub", required="Not installed"))
    explanation = approval_message(manifest)
    cancel = wait_for("Cancel", "CANCEL", required=explanation)
    screenshot("update-verified")
    tap(cancel)
    retry = wait_for(RETRY, required="Installation canceled")
    absent()
    print(f"Verified the downloaded Wut Browser {manifest['version']} and canceled before Settings.", flush=True)

    tap(retry)
    allow_source(explanation)
    installer("Cancel")
    retry = wait_for(RETRY, required="Could not confirm the new version. Check the app before retrying.")
    absent()
    screenshot("update-canceled")
    print("Android cancellation kept the Browser absent and the verified download available.", flush=True)

    tap(retry)
    installer("Install")
    wait_for("Verified the installed version of Wut Browser",
             required=f'Installed {manifest["version"]} · build {manifest["code"]}')
    screenshot("update-installed")
    installed = installed_digest(manifest)
    print(f'Update Center installed Wut Browser {manifest["version"]} via the Android UI. SHA-256 {installed}')


def installation_identity():
    data = adb("shell", "dumpsys", "package", BROWSER).decode()
    first = re.search(r"^\s*firstInstallTime=(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)", data, re.M)
    uid = re.search(r"^\s*(?:userId|appId)=(\d+)", data, re.M)
    if not first or not uid:
        raise RuntimeError("Missing Android installation identity")
    return first[1], uid[1]


def menu_center(raw):
    # Both published releases use a 21 dp, three-line Menu glyph. Only match the
    # isolated toolbar slot on the locked Pixel 2 CI profile, never a web label.
    if len(raw) != 16 + 1080 * 1920 * 4:
        return None
    width, height, pixel_format = struct.unpack_from("<III", raw)
    if (width, height) != (1080, 1920) or pixel_format not in (1, 2):
        return None
    bands = []
    for y in range(1740, 1850):
        row = 16 + y * 1080 * 4
        lit = [x for x in range(918, 1011) if min(raw[row + 4*x:row + 4*x + 3]) > 145]
        if not lit:
            continue
        if not (36 <= len(lit) <= 45 and lit[-1] - lit[0] + 1 == len(lit)):
            return None
        if not bands or bands[-1][-1][1] != y - 1:
            bands.append([])
        bands[-1].append(((lit[0] + lit[-1]) // 2, y))
    if len(bands) != 3 or any(not 3 <= len(b) <= 6 for b in bands):
        return None
    top, middle, bottom = [b[len(b) // 2] for b in bands]
    if (top[0] == middle[0] == bottom[0] and 9 <= middle[1] - top[1] <= 14
            and 9 <= bottom[1] - middle[1] <= 14):
        return middle
    return None


def open_browser_menu(settings_title):
    # The release WebView can prevent UI Automator from exposing the toolbar.
    # Check the foreground and the actual icon, then require the translated menu.
    deadline = time.monotonic() + 45
    while time.monotonic() < deadline:
        tasks = adb("shell", "dumpsys", "activity", "activities").decode()
        if any("ResumedActivity" in line and "dev.wut.browser/.MainActivity" in line
               for line in tasks.splitlines()):
            center = menu_center(adb("exec-out", "screencap"))
            if center:
                adb("shell", "input", "tap", *map(str, center))
                tap(wait_for(settings_title, package=BROWSER))
                return
        time.sleep(0.5)
    screenshot("update-missing-menu")
    raise RuntimeError("No Browser toolbar on the Pixel 2 test emulator")


def upgrade_from_home(manifest):
    check_ci()
    absent()
    base = json.loads(Path("build/baseline.json").read_text(encoding="utf-8"))
    apk = Path("build/baseline.apk")
    if (base["package"] != BROWSER or base["version"] != "0.1.9" or base["code"] != 10
            or base["signer"] != manifest["signer"] or base["code"] >= manifest["code"]
            or hashlib.sha256(apk.read_bytes()).hexdigest() != base["sha256"]):
        raise RuntimeError("Invalid signed Browser upgrade baseline")
    if b"Success" not in adb("install", str(apk), timeout=180):
        raise RuntimeError("Cannot install the verified baseline")
    installed_digest(base)
    identity = installation_identity()
    tap(wait_for("Browser"))
    open_browser_menu("Settings & updates")
    tap(wait_for("ไทย", package=BROWSER, required="Wut Browser 0.1.9 (10)"))
    wait_for("ภาษา", package=BROWSER, required="Wut Browser 0.1.9 (10)")
    screenshot("update-thai-before")
    print("Changed the signed 0.1.9 Browser from English to Thai on the English AVD.", flush=True)

    home()
    tap(wait_for("Wut Settings"))
    tap(wait_for(EDIT))
    adb("shell", "input", "text", "Update")
    tap(wait_for("Wut Update Center", query="Update"))
    tap(wait_for("Check for updates"))
    tap(wait_for("Update all installed apps", required="Check complete"))
    allow_source(approval_message(manifest))
    installer("Update")
    wait_for("Verified the installed version of Wut Browser")
    screenshot("update-upgraded")
    installed = installed_digest(manifest)
    if installation_identity() != identity:
        raise RuntimeError("Android installation identity changed across the upgrade")
    print(f'Update all preserved firstInstallTime and app ID. Installed SHA-256 {installed}', flush=True)


def verify_retained_language(manifest):
    open_browser_menu("ตั้งค่าและอัปเดต")
    wait_for("ภาษา", package=BROWSER,
             required=f'Wut Browser {manifest["version"]} ({manifest["code"]})')
    screenshot("update-thai-after")
    print("The upgraded Browser reopened with its Thai language preference on the English AVD.")
