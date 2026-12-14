"""End-to-end installation and upgrade through Wut Update Center on disposable CI emulators."""
import hashlib
import json
import os
from pathlib import Path
import re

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
    adb("shell", "am", "wait-for-broadcast-idle")
    home()
    identity = installation_identity()
    tap(wait_for("Browser"))
    # Both official builds default to Thai, regardless of the system locale.
    tap(wait_for("เมนู", package=BROWSER))
    tap(wait_for("ตั้งค่าและอัปเดต", package=BROWSER))
    tap(wait_for("English", package=BROWSER, required="Wut Browser 0.1.9 (10)"))
    wait_for("Language", package=BROWSER, required="Wut Browser 0.1.9 (10)")
    screenshot("update-english-before")
    print("Changed the signed 0.1.9 Browser from its Thai default to English.", flush=True)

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
    tap(wait_for("Menu", package=BROWSER))
    tap(wait_for("Settings & updates", package=BROWSER))
    wait_for("Language", package=BROWSER,
             required=f'Wut Browser {manifest["version"]} ({manifest["code"]})')
    screenshot("update-english-after")
    print("The upgraded Browser reopened with its non-default English preference.")
