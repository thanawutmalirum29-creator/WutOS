"""End-to-end first install through Wut Update Center on a disposable CI emulator."""
import os

from smoke import adb, screenshot, tap, wait_for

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


def install_from_home(manifest):
    check_ci()
    absent()
    tap(wait_for("Browser"))
    tap(wait_for("Get Wut Browser from GitHub", required="Not installed"))
    version = manifest["version"]
    explanation = (f"The file for Wut Browser {version} passed verification. To continue, allow "
                   "Wut Home to install apps from this source in Android settings. Android will "
                   "ask you to confirm. You can revoke access afterward.")
    cancel = wait_for("Cancel", "CANCEL", required=explanation)
    screenshot("update-verified")
    tap(cancel)
    retry = wait_for(RETRY, required="Installation canceled")
    absent()
    print(f"Verified the downloaded Wut Browser {version} and canceled before Settings.", flush=True)

    tap(retry)
    tap(wait_for("Open Android settings", "OPEN ANDROID SETTINGS", required=explanation))
    switch = wait_for(SOURCE, package=SETTINGS, required="Wut Home")
    screenshot("update-source")
    tap(switch)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    installer("Cancel")
    retry = wait_for(RETRY, required="Could not confirm the new version. Check the app before retrying.")
    absent()
    screenshot("update-canceled")
    print("Android cancellation kept the Browser absent and the verified download available.", flush=True)

    tap(retry)
    installer("Install")
    wait_for("Verified the installed version of Wut Browser",
             required=f'Installed {version} · build {manifest["code"]}')
    screenshot("update-installed")
    paths = adb("shell", "pm", "path", BROWSER).decode().splitlines()
    if len(paths) != 1 or not paths[0].startswith("package:/data/app/") or not paths[0].endswith("/base.apk"):
        raise RuntimeError("Expected a single installed Browser APK")
    installed = adb("shell", "sha256sum", paths[0].removeprefix("package:")).decode().split()[0]
    if installed != manifest["sha256"]:
        raise RuntimeError("Installed bytes differ from the independently verified stable APK")
    print(f'Update Center installed Wut Browser {version} via the Android UI. SHA-256 {installed}')
