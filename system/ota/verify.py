"""Verify a local Android 17 full OTA for WutOS Cuttlefish. Never stage or publish it."""
import argparse
import base64
from datetime import date
import hashlib
import os
from pathlib import Path
import re
import struct
import subprocess
import sys
import zipfile

# Public *test* certificate from build/make/target/product/security in android-17.0.0_r2.
# This is an identity check on build inputs, not a distribution trust anchor.
TEST_CERT = Path("build/make/target/product/security/testkey.x509.pem")
TEST_CERT_HASH = "a4384ba815b9499a5ce349b4e33c1755278873fe2eac150a068823f526e6dbde"
PRODUCT = "wutos_cf_x86_64_phone"
DEVICE = "vsoc_x86_64"
GUEST_FILES = (Path(__file__).resolve().parents[1] / "product/guest-files.txt").read_text().splitlines()
HEADER = struct.Struct(">4sQQI")
METADATA = "META-INF/com/android/metadata"
PARTITIONS = {"boot", "init_boot", "vendor_boot", "product", "system", "system_ext",
              "vendor", "vbmeta", "vbmeta_system"}


def check(condition, reason):
    if not condition:
        raise ValueError(reason)


def small(archive, name):
    entry = archive.getinfo(name)
    check(0 < entry.file_size <= 1024 * 1024, f"Invalid size for {name}")
    return archive.read(entry)


def properties(archive, name, selected=None):
    result = {}
    for line in small(archive, name).decode().splitlines():
        if not line or line.startswith("#"):
            continue
        key, sep, value = line.partition("=")
        if selected is not None and key not in selected:
            continue  # Build dictionaries can repeat unrelated entries for multiple images.
        check(key and sep and key not in result, f"Invalid or repeated field in {name}")
        result[key] = value
    return result


def check_payload(ota):
    info = ota.getinfo("payload.bin")
    check(info.compress_type == zipfile.ZIP_STORED, "Expected a streamable payload")
    with ota.open(info) as payload:
        header = payload.read(HEADER.size)
        magic, version, manifest_size, signature_size = HEADER.unpack(header)
        metadata_size = HEADER.size + manifest_size
        check(magic == b"CrAU" and version == 2 and manifest_size > 0 and signature_size > 0
              and metadata_size + signature_size < info.file_size, "Invalid A/B payload header")
        # update_engine's METADATA_HASH covers the header and manifest up to the signature.
        metadata_hash = hashlib.sha256(header)
        file_hash = hashlib.sha256(header)
        remaining = manifest_size
        while chunk := payload.read(1024 * 1024):
            file_hash.update(chunk)
            if remaining:
                metadata_hash.update(chunk[:remaining])
                remaining -= min(remaining, len(chunk))
    check(properties(ota, "payload_properties.txt") == {
        "FILE_SIZE": str(info.file_size),
        "FILE_HASH": base64.b64encode(file_hash.digest()).decode(),
        "METADATA_SIZE": str(metadata_size),
        "METADATA_HASH": base64.b64encode(metadata_hash.digest()).decode(),
    }, "Unexpected, unsafe or corrupt payload properties")


def check_target(targets, output, info):
    # Android's releasetools read the partition's etc/build.prop first.
    path = "SYSTEM/etc/build.prop" if "SYSTEM/etc/build.prop" in targets.namelist() else "SYSTEM/build.prop"
    fields = {
        "post-build-incremental": "ro.build.version.incremental",
        "post-security-patch-level": "ro.build.version.security_patch",
        "post-timestamp": "ro.build.date.utc",
        "post-sdk-level": "ro.build.version.sdk",
    }
    build = properties(targets, path, fields.values())
    check(all(info[key] == build[prop] for key, prop in fields.items()),
          "Target build properties differ from OTA metadata")
    check(int(info["post-timestamp"]) > 0, "Invalid build time")
    date.fromisoformat(info["post-security-patch-level"])
    for guest in GUEST_FILES:
        partition, relative = guest.split("/", 1)
        archive_name = f"{partition.upper()}/{relative}"
        with (output / guest).open("rb") as actual, targets.open(archive_name) as packed:
            while chunk := actual.read(1024 * 1024):
                check(chunk == packed.read(len(chunk)), f"Target files differ for {guest}")
            check(actual.tell() > 0 and not packed.read(1), f"Target files size mismatch for {guest}")


def check_archives(ota_path, targets_path, output):
    with zipfile.ZipFile(ota_path) as ota, zipfile.ZipFile(targets_path) as targets:
        for archive in ota, targets:
            check(len(archive.namelist()) == len(set(archive.namelist())), "Duplicate archive entry")
        misc = properties(targets, "META/misc_info.txt", {"build_type", "ab_update", "avb_enable"})
        check(misc["build_type"] == "userdebug" and misc["ab_update"] == misc["avb_enable"] == "true",
              "Expected userdebug, A/B updates and AVB")
        dynamic = properties(targets, "META/dynamic_partitions_info.txt", {"virtual_ab"})
        check(dynamic["virtual_ab"] == "true", "Expected Virtual A/B")
        partitions = small(targets, "META/ab_partitions.txt").decode().splitlines()
        check(PARTITIONS.issubset(partitions) and len(partitions) == len(set(partitions))
              and all(re.fullmatch("[a-z0-9_]+", name) for name in partitions),
              "Unexpected A/B partition set")
        check(small(ota, "care_map.pb") == small(targets, "META/care_map.pb"), "Wrong care map")
        info = properties(ota, METADATA)
        check(info["ota-type"] == "AB" and info["pre-device"] == DEVICE
              and info["post-sdk-level"] == "37", "Wrong OTA type, device or API")
        check(not {"pre-build", "pre-build-incremental", "ota-wipe", "ota-downgrade",
                   "spl-downgrade"}.intersection(info), "Refusing incremental, wipe or downgrade")
        fingerprint = (output / f"build_fingerprint-{PRODUCT}.txt").read_text().strip()
        expected = {fingerprint}
        # Android may append the first 8 vbmeta digest characters to the legacy build ID.
        if "META/vbmeta_digest.txt" in targets.namelist():
            digest = small(targets, "META/vbmeta_digest.txt").decode().strip()
            check(re.fullmatch("[a-f0-9]{64}", digest), "Invalid vbmeta digest")
            prefix, _, suffix = fingerprint.rpartition("/")
            before, _, incremental = prefix.rpartition("/")
            expected.add(f"{before}.{digest[:8]}/{incremental}/{suffix}")
        check(fingerprint.startswith(f"WutOS/{PRODUCT}/{DEVICE}:17/")
              and fingerprint.endswith(f"/{info['post-build-incremental']}:userdebug/test-keys")
              and info["post-build"] in expected, "Wrong target build fingerprint")
        check(small(ota, METADATA) == (output / "ota_metadata").read_bytes()
              and small(ota, METADATA + ".pb") == (output / "ota_metadata.pb").read_bytes(),
              "Mismatched build metadata")
        check_target(targets, output, info)
        check_payload(ota)
        return partitions


def check_simulation(log, partitions):
    # This release's simulate_ota can report an INVALID image and still return zero.
    results = [line for line in log.splitlines() if line.startswith("Partition ")]
    expected = [f"Partition `{name}` is valid" for name in partitions]
    check(sorted(results) == sorted(expected), "OTA simulation failed or skipped a partition")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("product_out", type=Path)
    parser.add_argument("host_bin", type=Path)
    args = parser.parse_args()
    out = args.product_out
    ota = out / f"{PRODUCT}-ota.zip"
    targets = out / "obj/PACKAGING/target_files_intermediates" / f"{PRODUCT}-target_files.zip"
    check(hashlib.sha256(TEST_CERT.read_bytes()).hexdigest() == TEST_CERT_HASH,
          "Expected the pinned Android 17 Cuttlefish test certificate")
    print("Cuttlefish userdebug only. This package uses public AOSP test keys.", flush=True)
    partitions = check_archives(ota, targets, out)
    env = dict(os.environ, PATH=f"{args.host_bin}:{os.environ['PATH']}")
    env.pop("PYTHONOPTIMIZE", None)
    env.setdefault("TMPDIR", str(out))
    subprocess.run([args.host_bin / "check_ota_package_signature", TEST_CERT, ota],
                   env=env, check=True)
    simulation = subprocess.run([args.host_bin / "simulate_ota", "--target", targets, ota],
                                env=env, stdout=subprocess.PIPE, text=True)
    print(simulation.stdout, end="")
    simulation.check_returncode()
    check_simulation(simulation.stdout, partitions)
    print(f"Full OTA passed host replay against {len(partitions)} target partitions.")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError, struct.error, zipfile.BadZipFile,
            subprocess.CalledProcessError) as error:
        sys.exit(f"OTA verification failed: {error}")
