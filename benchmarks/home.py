#!/usr/bin/env python3
"""Record force-stopped starts on a disposable AVD. Write JSON, never screen contents."""
import json
import math
import os
import re
import statistics
import subprocess
import sys
import time


def shell(*args):
    return subprocess.check_output(["adb", "-s", os.environ["ANDROID_SERIAL"], "shell", *args],
                                   timeout=150, text=True).strip()


if not os.getenv("ANDROID_SERIAL") or shell("getprop", "ro.kernel.qemu") != "1":
    sys.exit("Set ANDROID_SERIAL to a disposable Android emulator")
count = int(sys.argv[1]) if len(sys.argv) > 1 else 5
if not 3 <= count <= 100:
    sys.exit("Choose 3–100 runs")
app = "dev.wut.os"
if app in shell("settings", "get", "secure", "default_input_method"):
    sys.exit("Choose another IME before force-stopping WutOS")
runs = []
for _ in range(count):
    launch = shell("am", "start", "-W", "-S", "-n", app + "/.HomeActivity")
    elapsed = re.search(r"TotalTime:\s*(\d+)", launch)
    if not elapsed or "Status: ok" not in launch or "Warning:" in launch:
        sys.exit("Expected a new successful Home launch")
    time.sleep(3)
    memory = shell("dumpsys", "meminfo", app)
    pss = re.search(r"^\s*TOTAL(?: PSS:)?\s+(\d+)", memory, re.M)
    runs.append({"total_ms": int(elapsed[1]), "pss_kib": int(pss[1]) if pss else None})
times = sorted(row["total_ms"] for row in runs)
print(json.dumps({"api": shell("getprop", "ro.build.version.sdk"), "display": shell("wm", "size"),
                  "samples": runs, "median_ms": statistics.median(times),
                  "p95_ms": times[math.ceil(.95 * count) - 1]}, indent=2))
