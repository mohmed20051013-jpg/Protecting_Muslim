#!/usr/bin/env python3
"""Tap the first visible node whose text or content-desc contains a string.

Written for the emulator workflow: it reads the live UI tree instead of guessing
pixel coordinates, so a row that moves does not break the run.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"], check=False,
                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    out = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], check=True,
                         capture_output=True).stdout.decode("utf-8", "replace")
    return out


def find(xml, needle):
    root = ET.fromstring(xml)
    for node in root.iter("node"):
        text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        if needle in text:
            bounds = re.findall(r"\d+", node.get("bounds") or "")
            if len(bounds) == 4:
                x1, y1, x2, y2 = map(int, bounds)
                return (x1 + x2) // 2, (y1 + y2) // 2
    return None


def main():
    needle = sys.argv[1]
    tries = int(sys.argv[2]) if len(sys.argv) > 2 else 12
    for _ in range(tries):
        spot = find(dump(), needle)
        if spot:
            subprocess.run(["adb", "shell", "input", "tap", str(spot[0]), str(spot[1])], check=False)
            print("tapped", needle, "at", spot)
            return 0
        time.sleep(2)
    print("not found:", needle)
    return 1


if __name__ == "__main__":
    sys.exit(main())
