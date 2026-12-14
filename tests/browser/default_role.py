"""Check Wut Settings on the disposable API 35 image after browser-smoke.py returns Home."""
from smoke import EDIT, adb, events, screenshot, tap, wait_for
from update_smoke import BROWSER, SETTINGS, check_ci


def resolve(scheme, *package):
    component = adb("shell", "cmd", "package", "resolve-activity", "--components",
                    "-a", "android.intent.action.VIEW", "-c", "android.intent.category.BROWSABLE",
                    "-c", "android.intent.category.DEFAULT",
                    "-d", scheme + "://wut-test.invalid/", *package).decode().strip()
    if component != "No activity found" and "/" not in component:
        raise RuntimeError("Unexpected Android URL resolver response")
    return component


def defaults():
    return [resolve(scheme) for scheme in ("http", "https")]


def check():
    check_ci()
    before = defaults()
    handlers = [resolve(scheme, "-p", BROWSER) for scheme in ("http", "https")]
    eligible = all(component.startswith(BROWSER + "/") for component in handlers)
    tap(wait_for("Wut Settings"))
    tap(wait_for(EDIT))
    adb("shell", "input", "text", "Browser")
    tap(wait_for("Choose default browser", query="Browser"))
    if eligible:
        wait_for(package=SETTINGS)
    else:
        wait_for("Cancel", "CANCEL", required="Web links need a Wut Browser release that supports "
                 "the Android browser role. Check the Update Center for new versions.")
    screenshot("update-browser-role")
    if defaults() != before or events():
        raise RuntimeError("Browser defaults changed or WutOS crashed during the role check")
    print("Wut Settings opened Android defaults." if eligible else "Wut Settings explained missing web support.")


if __name__ == "__main__":
    check()
