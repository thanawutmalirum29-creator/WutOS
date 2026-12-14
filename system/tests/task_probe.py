"""Compare APK history removal with confirmed removal on a disposable WutOS image."""
import os
import re
import subprocess
import sys
import time

from recents_guest import check, require_guest, smoke, TASKS

PROBE = 'dev.wut.taskprobe'
LABEL = 'WutProbe'
ROW = LABEL + ' ' + PROBE
PROMPT = 'Remove the task for ' + PROBE + ' from Android Recents? Unsaved work may be lost.'


def guard(shell, system):
    if system:
        require_guest(shell)
    else:
        check(shell('getprop', 'sys.boot_completed') == '1' and
              shell('getprop', 'ro.build.version.sdk') == '37' and
              shell('am', 'get-current-user') == '0' and shell('getenforce') == 'Enforcing',
              'Expected booted Android 17 with user 0 and SELinux enforcing')
        check(shell('getprop', 'ro.kernel.qemu') == '1' and
              shell('getprop', 'ro.product.name') != 'wutos_cf_x86_64_phone',
              'Expected an Android emulator')
    packages = shell('pm', 'list', 'packages', '-u').splitlines()
    check('package:' + PROBE not in packages and 'package:' + smoke.PACKAGE in packages,
          'Use a clean guest with Wut Home installed')


def resumed(dump):
    ids = re.findall(r'(?m)^\s*topResumedActivity=ActivityRecord\{[0-9a-f]+ u0 '
                     + re.escape(PROBE) + r'/\.Probe t(\d+)\}\s*$', dump)
    check(len(ids) == 1, 'Expected one foreground probe')
    return ids[0]


def probe_ids(dump):
    # Android 17 RecentTasks.dump and Task.toString. Keep unrelated task data in memory only.
    check('ACTIVITY MANAGER RECENT TASKS (dumpsys activity recents)' in dump,
          'Missing Android Recents dump')
    lines = [line.strip() for line in dump.splitlines() if line.strip().startswith('* Recent #')]
    found = []
    for line in lines:
        item = re.fullmatch(r'\* Recent #\d+: Task\{[0-9a-f]+ #(\d+) [^}]*\}', line)
        check(item, 'Unrecognized task entry')
        if re.search(r' A=(?:\d+:)?' + re.escape(PROBE) + r'(?=[ }])', line):
            found.append(item[1])
    check(lines, 'Cannot confirm removal from an empty dump')
    return found


def exercise(shell, ui, system):
    def press(text, package=smoke.PACKAGE, **opts):
        ui.tap(ui.wait_for(text, package=package, **opts))

    def active():
        return resumed(shell('dumpsys', 'activity', 'activities'))

    def recent():
        return probe_ids(shell('dumpsys', 'activity', 'recents'))

    def open_recents():
        ui.home()
        press('Wut Recents', required='Open all apps')

    ui.home()
    press('Open all apps')
    press(smoke.EDIT)
    shell('input', 'text', LABEL)
    press(LABEL, query=LABEL)
    press('Set marker', PROBE)
    ui.wait_for('Marker retained', package=PROBE)
    original = active()
    open_recents()
    check(recent() == [original], 'Unexpected probe identity')
    if system:
        press(ROW, TASKS, required='Remove task · ' + ROW)
    else:
        press(LABEL, required='Remove WutProbe from Recents')
    ui.wait_for('Marker retained', package=PROBE)
    check(active() == original, 'Activity relaunched in a different task')
    open_recents()
    check(recent() == [original], 'Task changed before removal')
    if system:
        press('Remove task · ' + ROW, TASKS, required=ROW)
        # A single fixture row and package-specific dialog are mandatory. Never clear all.
        positive = ui.wait_for('android:id/button1', required=PROMPT, package=TASKS)
        check(recent() == [original], 'Task changed during confirmation')
        ui.tap(positive)
        ui.wait_for('Wut Recents', package=TASKS)
        for _ in range(20):
            if not recent():
                return
            time.sleep(0.25)
        raise RuntimeError('Confirmed fixture still present in Android Recents')
    press('Remove WutProbe from Recents', required=LABEL)
    ui.wait_for('No recent apps', required='Go to Wut Home')
    check(recent() == [original], 'Local removal changed the Android task')


def run(mode, apk):
    check(mode in ('--apk', '--system') and os.getenv('ANDROID_SERIAL'), 'Select a guest')
    system = mode == '--system'

    def shell(*args):
        return smoke.adb('shell', *args).decode().strip()

    guard(shell, system)
    # A fresh, random test certificate isolates this install. Clean up only after success.
    check(b'Success' in smoke.adb('install', '-t', apk, timeout=180), 'Probe install failed')
    try:
        exercise(shell, smoke, system)
    finally:
        check(b'Success' in smoke.adb('uninstall', PROBE, timeout=180), 'Probe cleanup failed')
    print('Same task and live marker verified.',
          'WutTasks removed the confirmed fixture.' if system else 'Android retained the task after history removal.')


if __name__ == '__main__':
    try:
        run(*sys.argv[1:])
    except (OSError, RuntimeError, subprocess.SubprocessError) as exc:
        sys.exit(str(exc) if isinstance(exc, RuntimeError) else 'Check the disposable guest and ADB connection.')
