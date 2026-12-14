"""Offline checks of product inputs and decoded boot frames, independent of Soong."""

from pathlib import Path
import struct
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile
import zlib


def check(condition, why):
    if not condition:
        raise ValueError(why)


def brightness(frame):
    check(frame.startswith(b"\x89PNG\r\n\x1a\n"), "PNG signature")
    offset = 8
    data = b""
    while offset < len(frame):
        length, name = struct.unpack_from(">I4s", frame, offset)
        payload = frame[offset + 8:offset + 8 + length]
        crc = struct.unpack_from(">I", frame, offset + 8 + length)[0]
        check(crc == zlib.crc32(name + payload), "PNG checksum")
        if name == b"IHDR":
            check(struct.unpack(">IIBBBBB", payload) == (200, 200, 8, 2, 0, 0, 0), "RGB size")
        if name == b"IDAT":
            data += payload
        offset += length + 12
    raw = zlib.decompress(data)
    check(len(raw) == 200 * 601 and not any(raw[::601]), "RGB scanlines")
    return sum(raw)


def main(directory):
    project = ET.parse("system/wutos.xml").find("project")
    check(project.get("path") == "vendor/wutos", "repo project path")
    product = Path("system/product/wutos_cf_x86_64_phone.mk").read_text()
    modules = {
        "WutHome": "apps/launcher/Android.bp",
        "WutBootAnimation": "system/boot/Android.bp",
        "WutBootAnimationDark": "system/boot/Android.bp",
        "WutBrowser": "system/browser/Android.bp",
    }
    for module, bp in modules.items():
        check(module in product.split() and f'name: "{module}"' in Path(bp).read_text(), module)
    prebuilt = Path(modules["WutBrowser"]).read_text()
    check('package_name: "dev.wut.browser"' in prebuilt and 'preprocessed: true' in prebuilt,
          "prebuilt identity")
    check(all(key not in prebuilt for key in ("certificate:", "privileged:", "skip_preprocessed")),
          "browser signature and privilege boundaries")
    platform = ET.parse("system/overlay/frameworks/base/core/res/res/values/wut_browser.xml")
    check(platform.findtext("string[@name='config_defaultBrowser']") == "dev.wut.browser",
          "browser role")
    home = ET.parse("apps/launcher/AndroidManifest.xml")
    check(home.getroot().get("package") == "dev.wut.os", "smoke target")
    ns = "{http://schemas.android.com/apk/res/android}"
    check(any(a.get(ns + "name") == ".HomeActivity" and
              any(x.get(ns + "name") == "android.intent.category.HOME"
                  for x in a.findall("intent-filter/category"))
              for a in home.findall("application/activity")), "HOME declaration")
    check(any(s.get(ns + "name") == ".WutKeyboard" and
              s.get(ns + "permission") == "android.permission.BIND_INPUT_METHOD"
              for s in home.findall("application/service")), "initial keyboard binding")
    overlay = ET.parse("system/overlay/frameworks/base/packages/SystemUI/res/values/wut_display.xml")
    check(overlay.find("dimen[@name='keyguard_clock_top_margin']") is not None, "clock margin")
    archives = [directory / f"boot-{i}.zip" for i in (1, 2)]
    for path in archives:
        subprocess.run([sys.executable, "system/boot/generate.py", path], check=True)
    check(archives[0].read_bytes() == archives[1].read_bytes(), "deterministic archive")
    with zipfile.ZipFile(archives[0]) as archive:
        check(archive.read("desc.txt") == b"200 200 24\np 1 0 part0\np 0 12 part1\n", "descriptor")
        names = [f"part0/{i:03d}.png" for i in range(13)] + ["part1/000.png"]
        check(archive.namelist() == ["desc.txt"] + names, "frame order")
        check(all(info.compress_type == zipfile.ZIP_STORED for info in archive.infolist()), "mmap")
        light = [brightness(archive.read(name)) for name in names]
        check(0 < light[0] < light[-1] and light == sorted(light), "smooth reveal")
    print("Product contract and 14 boot frames passed.")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
