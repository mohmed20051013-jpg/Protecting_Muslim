#!/usr/bin/env python3
"""Walk the first-run flow until the home screen is up.

A fresh install opens the language picker, then the notifications step, then the
onboarding (device admin, city, secret key). The promo needs the app's own screens,
so this presses the obvious way forward and types a throwaway key when it is asked
for one, then stops as soon as the home screen's own text is on screen.

Exit code 0 means home was reached; 1 means it gave up, and it prints the last UI it
saw so the log says where it stopped instead of failing silently.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

HOME_MARKER = "مواقيت اليوم"

# In the order they should be pressed. Labels, not coordinates.
FORWARD = [
    "تأكيد",                        # language screen
    "ليس الآن",                     # notifications step, skip
    "أثناء استخدام التطبيق",        # location permission, in the app's language
    "While using the app",          # the same dialog in the system's language
    "Allow", "السماح", "أسمح",
    "استخدم موقعي",                 # city step
    "تفعيل", "تنشيط", "Activate",   # device admin card and its system dialog
    "احفظ المفتاح وابدأ",
    "متابعة", "التالي", "ابدأ", "موافق", "OK",
]

KEY_FIELDS = ["المفتاح", "أعد كتابة المفتاح"]


def dump():
    subprocess.run(["adb", "shell", "uiautomator", "dump", "/sdcard/ui.xml"],
                   check=False, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    out = subprocess.run(["adb", "shell", "cat", "/sdcard/ui.xml"], check=True,
                         capture_output=True).stdout.decode("utf-8", "replace")
    return out


def nodes(xml):
    try:
        root = ET.fromstring(xml)
    except ET.ParseError:
        return []
    found = []
    for node in root.iter("node"):
        text = (node.get("text") or "") + " " + (node.get("content-desc") or "")
        bounds = re.findall(r"\d+", node.get("bounds") or "")
        if text.strip() and len(bounds) == 4:
            x1, y1, x2, y2 = map(int, bounds)
            found.append((text, (x1 + x2) // 2, (y1 + y2) // 2))
    return found


def display_size():
    """The display adb is driving, so swipes land on the screen whatever its size."""
    out = subprocess.run(["adb", "shell", "wm", "size"], capture_output=True).stdout.decode("utf-8", "replace")
    found = re.findall(r"(\d+)x(\d+)", out)
    if not found:
        return 1080, 1920
    return int(found[-1][0]), int(found[-1][1])


def swipe_up(deep=False):
    width, height = display_size()
    x = width // 2
    start = int(height * (0.85 if deep else 0.75))
    end = int(height * 0.25)
    subprocess.run(["adb", "shell", "input", "swipe", str(x), str(start), str(x), str(end), "300"], check=False)


def tap(x, y):
    subprocess.run(["adb", "shell", "input", "tap", str(x), str(y)], check=False)


def type_text(value):
    subprocess.run(["adb", "shell", "input", "text", value], check=False)


def main():
    for attempt in range(24):
        xml = dump()
        visible = nodes(xml)
        joined = " ".join(t for t, _, _ in visible)
        if HOME_MARKER in joined:
            print("home reached after", attempt, "steps")
            return 0

        # a key field takes typing before anything else
        typed = False
        for label in KEY_FIELDS:
            for text, x, y in visible:
                if label in text:
                    tap(x, y)
                    time.sleep(0.6)
                    type_text("1234")
                    time.sleep(0.4)
                    typed = True
                    break
            if typed:
                break
        if typed:
            time.sleep(1)
            continue

        pressed = False
        for label in FORWARD:
            for text, x, y in visible:
                if label in text:
                    print("tap:", label)
                    tap(x, y)
                    pressed = True
                    break
            if pressed:
                break
        if not pressed:
            # The welcome screen scrolls: the key fields and the save button are
            # below the fold, so a screen with nothing to press gets a swipe.
            if attempt % 3 == 2:
                print("scrolling down to look for the rest")
                swipe_up(deep=True)
            else:
                print("nothing to press; scrolling")
                swipe_up()
            time.sleep(2)
            continue
        time.sleep(2)

    print("gave up after 24 steps; last screen:", " ".join(t for t, _, _ in nodes(dump()))[:400])
    return 1


if __name__ == "__main__":
    sys.exit(main())
