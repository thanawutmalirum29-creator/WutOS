"""Read-only checks around a separate update_engine experiment on a disposable virtual phone."""
import argparse
from datetime import date
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys

from verify import check, DEVICE, PRODUCT


def digest(value):
    return hashlib.sha256(value.encode()).hexdigest()


def installation(package, dump):
    # Only the active package for user 0. Exclude shared UID and hidden system package sections.
    sections = re.findall(r"(?ms)^Packages:\n(.*?)(?=^\S|\Z)", dump)
    check(len(sections) == 1, "Missing active packages")
    blocks = re.findall(r"(?ms)^  Package \[" + re.escape(package)
                        + r"\] \([0-9a-f]+\):\n(.*?)(?=^  Package \[|\Z)", sections[0])
    check(len(blocks) == 1, "Missing or duplicate Wut package")
    ids = re.findall(r"(?m)^    appId=([1-9]\d*)$", blocks[0])
    users = re.findall(r"(?ms)^    User 0: ([^\n]+)\n((?:      [^\n]*\n?)*)", blocks[0])
    check(len(ids) == 1 and len(users) == 1, "Missing Wut installation")
    state, details = users[0]
    inodes = re.findall(r"\bdeDataInode=([1-9]\d*)\b", state)
    times = re.findall(r"(?m)^      firstInstallTime=(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d)$", details)
    check("installed=true" in state.split() and len(inodes) == 1 and len(times) == 1,
          "Incomplete Wut installation evidence")
    return digest("\n".join((package, ids[0], inodes[0], times[0])))


def read_guest(shell):
    def prop(name):
        return shell("getprop", name)

    expected = {
        "ro.product.name": PRODUCT, "ro.product.device": DEVICE, "ro.hardware": "cutf_cvm",
        "ro.hardware.virtual_device": "1", "ro.build.version.sdk": "37", "ro.build.type": "userdebug",
        "ro.product.cpu.abi": "x86_64", "sys.boot_completed": "1", "ro.virtual_ab.enabled": "true",
    }
    for name, value in expected.items():
        check(prop(name) == value, f"Unexpected guest property {name}")
    check(shell("getenforce") == "Enforcing", "SELinux must be enforcing")
    check(prop("ro.boot.verifiedbootstate") in {"green", "yellow", "orange"}, "Unknown boot state")
    check(shell("bootctl", "get-number-slots") == "2", "Expected two slots")
    slot = shell("bootctl", "get-current-slot")
    check(slot in ("0", "1") and prop("ro.boot.slot_suffix") == ("_a", "_b")[int(slot)]
          and shell("bootctl", "get-active-boot-slot") == slot, "Unstable active slot")
    check(shell("bootctl", "is-slot-bootable", slot) == "1"
          and shell("bootctl", "is-slot-marked-successful", slot) == "1",
          "Android has not confirmed a bootable, successful slot")
    check(shell("bootctl", "get-snapshot-merge-status") == "none", "Snapshot merge incomplete")
    fingerprint = prop("ro.build.fingerprint")
    check(fingerprint.startswith(f"WutOS/{PRODUCT}/{DEVICE}:17/")
          and fingerprint.endswith(":userdebug/test-keys"), "Unexpected guest fingerprint")
    boot = shell("cat", "/proc/sys/kernel/random/boot_id")
    check(re.fullmatch(r"[a-f0-9-]{36}", boot), "Missing boot identity")
    apps = {pkg: installation(pkg, shell("dumpsys", "package", pkg))
            for pkg in ("dev.wut.os", "dev.wut.browser")}
    return dict(slot=slot, boot=digest(boot), fingerprint=fingerprint, avb=prop("ro.boot.verifiedbootstate"),
                timestamp=int(prop("ro.build.date.utc")), patch=prop("ro.build.version.security_patch"),
                apps=apps)


def evaluate(source, current, metadata):
    target = metadata["post-build"]
    check(metadata["pre-device"] == DEVICE and metadata["ota-type"] == "AB"
          and metadata["post-sdk-level"] == "37", "Unexpected target")
    check(target.startswith(f"WutOS/{PRODUCT}/{DEVICE}:17/") and target.endswith(":userdebug/test-keys"),
          "Wrong target product")
    check(source["fingerprint"] != target and 0 < source["timestamp"] < int(metadata["post-timestamp"]),
          "Source must be an earlier build")
    check(date.fromisoformat(source["patch"]) <= date.fromisoformat(metadata["post-security-patch-level"]),
          "Security patch downgrade")
    if current is not None:
        check(current["slot"] != source["slot"] and current["boot"] != source["boot"],
              "No reboot into the other slot")
        check(current["avb"] == source["avb"], "Verified boot state changed")
        check(current["apps"] == source["apps"], "Wut installation or data directory changed")
        check(current["fingerprint"] == target and current["timestamp"] == int(metadata["post-timestamp"])
              and current["patch"] == metadata["post-security-patch-level"], "Wrong running target")


def check_transition(phase, record, serial, evidence, metadata, shell):
    binding = digest(serial + "\n" + evidence)
    if phase == "before":
        source = read_guest(shell)
        evaluate(source, None, metadata)
        with record.open("x", encoding="utf-8") as output:
            json.dump(dict(binding=binding, source=source), output, sort_keys=True)
        print("Recorded a healthy earlier Cuttlefish build. No update was applied.")
    else:
        saved = json.loads(record.read_text(encoding="utf-8"))
        check(saved["binding"] == binding, "Serial or verified OTA record changed")
        evaluate(saved["source"], read_guest(shell), metadata)
        print("Verified target, reboot, alternate successful slot, merge and Wut installation identities.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=("before", "after"))
    parser.add_argument("serial")
    parser.add_argument("record", type=Path)
    parser.add_argument("ota_record", type=Path)
    parser.add_argument("metadata", type=Path)
    args = parser.parse_args()
    check(args.serial and not args.serial.startswith("-"), "Expected a specific serial")

    def shell(*command):
        return subprocess.check_output(["adb", "-s", args.serial, "shell", *command],
                                       timeout=20, text=True).strip()

    # The driver checks the complete build and OTA evidence against the local files before entry.
    fields = args.metadata.read_text(encoding="utf-8").splitlines()
    metadata = dict(line.split("=", 1) for line in fields if line)
    check(len(metadata) == len(fields), "Duplicate or empty OTA metadata entry")
    check_transition(args.phase, args.record, args.serial, args.ota_record.read_text(encoding="utf-8"),
                     metadata, shell)


if __name__ == "__main__":
    try:
        main()
    except (OSError, KeyError, TypeError, ValueError, subprocess.SubprocessError) as failure:
        sys.exit(f"Guest OTA verification failed: {failure}")
