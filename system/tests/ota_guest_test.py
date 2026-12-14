"""Scripted bootctl output. No adb or connected guest required."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "ota"))
import guest


class Transition(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.record = Path(tmp.name) / "source.json"
        prefix = f"WutOS/{guest.PRODUCT}/{guest.DEVICE}:17/CP4A"
        self.target = prefix + "/002:userdebug/test-keys"
        self.metadata = {"post-build": self.target, "post-timestamp": "1800000000",
                         "post-security-patch-level": "2026-12-05", "pre-device": guest.DEVICE,
                         "post-sdk-level": "37", "ota-type": "AB"}
        props = {
            "ro.product.name": guest.PRODUCT, "ro.product.device": guest.DEVICE,
            "ro.hardware": "cutf_cvm", "ro.hardware.virtual_device": "1", "ro.build.version.sdk": "37",
            "ro.build.type": "userdebug", "ro.product.cpu.abi": "x86_64", "sys.boot_completed": "1",
            "ro.virtual_ab.enabled": "true", "ro.boot.verifiedbootstate": "orange",
            "ro.build.fingerprint": prefix + "/001:userdebug/test-keys", "ro.boot.slot_suffix": "_a",
            "ro.build.date.utc": "1790000000", "ro.build.version.security_patch": "2026-11-05",
        }
        self.responses = {"getprop " + k: v for k, v in props.items()}
        self.responses.update({"getenforce": "Enforcing", "bootctl get-number-slots": "2",
                               "bootctl get-current-slot": "0", "bootctl get-active-boot-slot": "0",
                               "bootctl get-snapshot-merge-status": "none",
                               "cat /proc/sys/kernel/random/boot_id": "1" * 36})
        for slot in "01":
            self.responses["bootctl is-slot-marked-successful " + slot] = "1"
            self.responses["bootctl is-slot-bootable " + slot] = "1"
        for i, package in enumerate(("dev.wut.os", "dev.wut.browser")):
            self.responses["dumpsys package " + package] = (
                f"Packages:\n  Package [{package}] (3ba5c):\n    appId={10150 + i}\n"
                f"    User 0: ceDataInode=0 deDataInode={41023 + i} installed=true hidden=false\n"
                "      firstInstallTime=2026-12-12 14:25:31\n"
                "    User 10: ceDataInode=0 deDataInode=50320 installed=true\n"
                "      firstInstallTime=2026-12-13 12:00:00\n"
                "Shared users:\n    appId=1000\n")

    def shell(self, *args):
        return self.responses[" ".join(args)]

    def run_check(self, phase, serial="fixture", evidence="hashes"):
        guest.check_transition(phase, self.record, serial, evidence, self.metadata, self.shell)

    def switched(self):
        self.responses.update({"bootctl get-current-slot": "1", "bootctl get-active-boot-slot": "1",
                               "getprop ro.boot.slot_suffix": "_b", "cat /proc/sys/kernel/random/boot_id": "2" * 36,
                               "getprop ro.build.fingerprint": self.target, "getprop ro.build.date.utc": "1800000000",
                               "getprop ro.build.version.security_patch": "2026-12-05"})

    def test_success_and_record(self):
        self.run_check("before")
        with self.assertRaises(FileExistsError):
            self.run_check("before")
        with self.assertRaisesRegex(ValueError, "other slot"):
            self.run_check("after")
        self.switched()
        self.run_check("after")
        for key in ("serial", "evidence"):
            with self.assertRaisesRegex(ValueError, "changed"):
                self.run_check("after", **{key: "wrong"})

    def test_reject_source(self):
        for key, bad in [("getprop ro.hardware", "phone"), ("getprop ro.virtual_ab.enabled", "false"),
                         ("getenforce", "Permissive"), ("getprop ro.boot.verifiedbootstate", "red"),
                         ("getprop ro.build.date.utc", "1800000000"),
                         ("getprop ro.build.version.security_patch", "2027-01-05"),
                         ("getprop ro.build.fingerprint", self.target)]:
            original = self.responses[key]
            self.responses[key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.run_check("before")
            self.assertFalse(self.record.exists())
            self.responses[key] = original

    def test_reject_target(self):
        self.run_check("before")
        self.switched()
        for key, bad in [("bootctl get-number-slots", "1"), ("getprop ro.boot.slot_suffix", "_a"),
                         ("bootctl get-active-boot-slot", "0"), ("bootctl is-slot-bootable 1", "0"),
                         ("bootctl is-slot-marked-successful 1", "0"), ("bootctl get-snapshot-merge-status", "merging"),
                         ("cat /proc/sys/kernel/random/boot_id", "1" * 36),
                         ("getprop ro.build.fingerprint", self.target.replace("002", "003")),
                         ("getprop ro.boot.verifiedbootstate", "yellow"),
                         ("getprop ro.build.date.utc", "1800000001"),
                         ("getprop ro.build.version.security_patch", "2026-12-06")]:
            original = self.responses[key]
            self.responses[key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.run_check("after")
            self.responses[key] = original

    def test_installation_evidence(self):
        self.run_check("before")
        record = self.record.read_text(encoding="utf-8")
        for value in ("10150", "41023", "14:25:31", "firstInstallTime"):
            self.assertNotIn(value, record)
        self.switched()
        for pkg in ("dev.wut.os", "dev.wut.browser"):
            cmd = "dumpsys package " + pkg
            original = self.responses[cmd]
            for old, new in (("appId=1015", "appId=1016"), ("14:25:31", "15:25:31"),
                             ("deDataInode=4102", "deDataInode=4402"), ("installed=true", "installed=false"),
                             (pkg, "wrong.app"), ("User 0:", "User 15:"), ("Packages:", "Unknown:")):
                self.responses[cmd] = original.replace(old, new)
                with self.subTest(pkg=pkg, change=old), self.assertRaises(ValueError):
                    self.run_check("after")
            self.responses[cmd] = original.replace("50320", "50700").replace("ceDataInode=0", "ceDataInode=33")
        self.run_check("after")


if __name__ == "__main__":
    unittest.main()
