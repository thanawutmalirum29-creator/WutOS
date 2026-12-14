"""Synthetic Cuttlefish target files and OTA payload tests. No private keys, guest or network."""
import base64
from contextlib import redirect_stdout
import hashlib
import io
from pathlib import Path
import struct
import sys
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "ota"))
import verify


def encoded(data):
    return base64.b64encode(hashlib.sha256(data).digest()).decode()


def write_zip(path, entries, compression=zipfile.ZIP_STORED):
    with zipfile.ZipFile(path, "w", compression=compression) as archive:
        for name, value in entries.items():
            archive.writestr(name, value)


class OtaChecks(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.out = Path(self.temp.name)
        self.fingerprint = "WutOS/wutos_cf_x86_64_phone/vsoc_x86_64:17/CP4A.261205.010/42:userdebug/test-keys"
        self.partitions = sorted(verify.PARTITIONS)
        self.targets = {
            "SYSTEM/etc/build.prop": ("ro.build.version.incremental=42\nro.build.version.sdk=37\n"
                                      "ro.build.date.utc=1797206400\nro.build.version.security_patch=2026-12-05\n"),
            "META/ab_partitions.txt": "\n".join(self.partitions),
            "META/misc_info.txt": "ab_update=true\navb_enable=true\nbuild_type=userdebug\n",
            "META/dynamic_partitions_info.txt": "virtual_ab=true\n",
            "META/care_map.pb": b"care map",
        }
        for guest in verify.GUEST_FILES:
            partition, relative = guest.split("/", 1)
            self.targets[f"{partition.upper()}/{relative}"] = guest
            (self.out / guest).parent.mkdir(parents=True, exist_ok=True)
            (self.out / guest).write_text(guest)
        # Make the metadata cross the hash loop's chunk boundary.
        manifest = bytes(1024 * 1024 + 17)
        signed = struct.pack(">4sQQI", b"CrAU", 2, len(manifest), 3) + manifest
        payload = signed + b"sig" + b"payload"
        self.ota = {
            "payload.bin": payload,
            "payload_properties.txt": (
                f"FILE_SIZE={len(payload)}\nFILE_HASH={encoded(payload)}\n"
                f"METADATA_SIZE={len(signed)}\nMETADATA_HASH={encoded(signed)}\n"
            ),
            verify.METADATA: (
                f"ota-type=AB\npre-device=vsoc_x86_64\npost-sdk-level=37\n"
                "post-security-patch-level=2026-12-05\npost-timestamp=1797206400\n"
                f"post-build-incremental=42\npost-build={self.fingerprint}\n"
            ),
            verify.METADATA + ".pb": b"build metadata",
            "care_map.pb": b"care map",
        }

    def verify(self, compression=zipfile.ZIP_STORED):
        (self.out / f"build_fingerprint-{verify.PRODUCT}.txt").write_text(self.fingerprint)
        for suffix in "", ".pb":
            data = self.ota[verify.METADATA + suffix]
            (self.out / ("ota_metadata" + suffix)).write_bytes(data if isinstance(data, bytes)
                                                              else data.encode())
        folder = self.out / "obj/PACKAGING/target_files_intermediates"
        folder.mkdir(parents=True, exist_ok=True)
        targets = folder / f"{verify.PRODUCT}-target_files.zip"
        ota = self.out / f"{verify.PRODUCT}-ota.zip"
        write_zip(targets, self.targets)
        write_zip(ota, self.ota, compression)
        return verify.check_archives(ota, targets, self.out)

    def test_full_update_and_dynamic_build_id(self):
        self.assertEqual(self.verify(), self.partitions)
        self.targets["META/vbmeta_digest.txt"] = "bead" * 16
        self.ota[verify.METADATA] = self.ota[verify.METADATA].replace("/42:", ".beadbead/42:")
        self.assertEqual(self.verify(), self.partitions)
        self.targets["META/vbmeta_digest.txt"] = "badc" * 16
        with self.assertRaisesRegex(ValueError, "fingerprint"):
            self.verify()

    def test_identity_and_destructive_updates(self):
        original = self.ota[verify.METADATA]
        for new in (original.replace("vsoc_x86_64", "other"), original.replace("37", "36"),
                    original.replace("AB", "BLOCK"), original.replace("CP4A", "stale"),
                    original.replace("2026-12-05", "2025-12-05"), original.replace("1797206400", "123"),
                    original + "ota-wipe=yes", original + "ota-downgrade=yes",
                    original + "spl-downgrade=yes", original + "pre-build=old",
                    original + "ota-type=AB"):
            self.ota[verify.METADATA] = new
            with self.subTest(new=new), self.assertRaises(ValueError):
                self.verify()

    def test_target_files(self):
        for key, bad in (("META/ab_partitions.txt", "boot"), ("META/care_map.pb", b"other"),
                         ("PRODUCT/app/WutBrowser/WutBrowser.apk", b"modified browser"),
                         ("META/misc_info.txt", "build_type=userdebug\nab_update=true\navb_enable=false"),
                         ("META/dynamic_partitions_info.txt", "virtual_ab=false")):
            old = self.targets[key]
            self.targets[key] = bad
            with self.subTest(key=key), self.assertRaises(ValueError):
                self.verify()
            self.targets[key] = old

    def test_payload(self):
        with self.assertRaisesRegex(ValueError, "streamable"):
            self.verify(zipfile.ZIP_DEFLATED)
        original = self.ota["payload_properties.txt"]
        for value in (original + "POWERWASH=1", original.replace("METADATA_HASH=", "METADATA_HASH=A"),
                      original.replace("FILE_SIZE=", "FILE_SIZE=9")):
            self.ota["payload_properties.txt"] = value
            with self.assertRaisesRegex(ValueError, "payload properties"):
                self.verify()
        self.ota["payload_properties.txt"] = original
        self.ota["payload.bin"] = self.ota["payload.bin"][:-1] + b"X"
        with self.assertRaisesRegex(ValueError, "payload properties"):
            self.verify()
        self.ota["payload.bin"] = b"nope" + self.ota["payload.bin"][4:]
        with self.assertRaisesRegex(ValueError, "header"):
            self.verify()

    def test_tool_failures_are_fatal(self):
        self.verify()
        cert = self.out / "fixture"
        cert.write_bytes(b"not a real certificate")
        digest = hashlib.sha256(cert.read_bytes()).hexdigest()
        signer = self.out / "check_ota_package_signature"
        simulator = self.out / "simulate_ota"
        signer.write_text("#!/bin/sh\nexit 1\n")
        simulator.write_text("#!/bin/sh\necho 'Partition `boot` is INVALID'\n")
        for tool in (signer, simulator):
            tool.chmod(0o700)
        with redirect_stdout(io.StringIO()), \
                patch.object(sys, "argv", ["verify.py", str(self.out), str(self.out)]), \
                patch.object(verify, "TEST_CERT", cert), patch.object(verify, "TEST_CERT_HASH", digest):
            with self.assertRaises(subprocess.CalledProcessError):
                verify.main()
            signer.write_text(f'#!/bin/sh\ntest "$1" = "{cert}" && '
                              f'test "$2" = "{self.out}/{verify.PRODUCT}-ota.zip"\n')
            with self.assertRaisesRegex(ValueError, "simulation"):
                verify.main()
            simulator.write_text('#!/bin/sh\ntest "$1" = "--target" && test -s "$2" && '
                                 'test -s "$3" || exit 1\n' +
                                 "".join(f"echo 'Partition `{name}` is valid'\n" for name in self.partitions))
            verify.main()

    def test_replay_must_validate_every_partition_exactly_once(self):
        valid = [f"Partition `{part}` is valid" for part in self.partitions]
        verify.check_simulation("\n".join(valid), self.partitions)
        for lines in ([], valid[1:], valid * 2, valid[1:] + ["Partition `boot` is INVALID"]):
            with self.assertRaisesRegex(ValueError, "simulation"):
                verify.check_simulation("\n".join(lines), self.partitions)


if __name__ == "__main__":
    unittest.main()
