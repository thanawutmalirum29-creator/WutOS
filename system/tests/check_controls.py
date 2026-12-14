"""Validate Wut defaults against both Android 17 tile layouts and lock screen slots."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET


def require(valid, message):
    if not valid:
        raise ValueError(message)


def tiles(tree, key):
    return tree.findtext(f"string[@name='{key}']").strip().split(",")


def items(tree, key):
    return [node.text for node in tree.findall(f"string-array[@name='{key}']/item")]


overlay = ET.parse(Path(__file__).resolve().parents[1] /
                   "overlay/frameworks/base/packages/SystemUI/res/values/wut_controls.xml")
unified = tiles(overlay, "quick_settings_tiles_default")
split = tiles(overlay, "quick_settings_tiles_default_split")
large = items(overlay, "quick_settings_large_tiles_default_split")
require(unified[:4] == ["internet", "bt", "dnd", "rotation"], "Unified first tiles")
require(split[:4] == ["wifi", "bt", "cell", "dnd"], "Split first tiles")
require(split[:6] == large, "Split large tiles should come first")
require("ime" in unified and "ime" in split, "Keep system keyboard picker")
require(overlay.findtext("bool[@name='config_autoExpandFirstNotification']") == "false",
        "Manual expansion")
require(items(overlay, "config_keyguardQuickAffordanceDefaults") ==
        ["bottom_start:flashlight", "bottom_end:camera"], "Lock actions")
blocked = items(overlay, "config_collapsed_statusbar_icon_blocklist")
require("@*android:string/status_bar_volume" not in blocked, "Visible ringer")
for layout in (unified, split):
    require(len(set(layout)) == len(layout), "Duplicate tile")
if len(sys.argv) > 1:
    config = ET.parse(sys.argv[1])
    for node in overlay.getroot():
        require(config.find(f"{node.tag}[@name='{node.get('name')}']") is not None,
                f"Unknown SystemUI resource {node.attrib}")
    require(set(unified + split) <= set(tiles(config, "quick_settings_tiles_stock")),
            "Unsupported tile on this platform")
    require(set(blocked) | {"@*android:string/status_bar_volume"} ==
            set(items(config, "config_collapsed_statusbar_icon_blocklist")), "Status bar policy")
    require(items(config, "config_keyguardQuickAffordanceSlots") ==
            ["bottom_start:1", "bottom_end:1"], "Unexpected Keyguard slots")
print("SystemUI status, Quick Settings, notifications and Keyguard defaults passed.")
