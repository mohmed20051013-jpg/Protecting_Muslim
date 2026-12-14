#!/usr/bin/env python3
"""Walk the first-run flow until the home screen is up.

A fresh install opens the language picker, then the notifications step, then the
onboarding: the welcome cards, the city step, the device-admin card and the secret
key. The promo needs the app's own screens, so this presses the obvious way forward
and types a throwaway key when it is asked for one, then stops as soon as the home
screen's own text is on screen.

Order matters: system dialogs sit on top of the app, so their buttons are tried
before any button that belongs to the app itself. Otherwise the driver taps the app
button underneath a dialog forever, which is what happened on the city step.

Exit code 0 means home was reached; 1 means it gave up, and it prints the last UI it
saw so the log says where it stopped instead of failing silently.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

HOME_MARKER = "مواقيت اليوم"

# System dialogs first: permission prompts and the device-admin activation.
FORWARD = [
    "أثناء استخدام التطبيق",        # location permission, app's language
    "While using the app",          # the same dialog in the system's language
    "السماح", "أسمح", "Allow",       # allow
    "تنشيط", "تفعيل", "Activate",   # device admin dialog and the card button
    "استخدم موقعي",                 # city step, needs the fix set by the CI script
    "احفظ المفتاح وابدأ",
    "متابعة", "التالي", "ابدأ", "موافق", "OK", "تأكيد", "ليس الآن",
]

KEY_FIELDS = ["أعد كتابة المفتاح", "المفتاح"]
KEY_VALUE = "1234"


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
    filled = set()
    last_label = None
    repeats = 0
    for attempt in range(30):
        xml = dump()
        visible = nodes(xml)
        joined = " ".join(t for t, _, _ in visible)
        if HOME_MARKER in joined:
            print("home reached after", attempt, "steps")
            return 0

        # A key field takes typing before anything else. Each field is filled once:
        # the two labels overlap ("المفتاح" sits inside "أعد كتابة المفتاح"), so a
        # second pass would type into the same box again and break the match.
        typed = False
        for label in KEY_FIELDS:
            for text, x, y in visible:
                if label in text and y not in filled:
                    if KEY_VALUE in text:
                        filled.add(y)
                        continue
                    tap(x, y)
                    time.sleep(0.6)
                    type_text(KEY_VALUE)
                    filled.add(y)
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
                    if label == last_label:
                        repeats += 1
                    else:
                        repeats = 0
                    last_label = label
                    if repeats >= 2:
                        # the same button is not moving the screen: try the next label
                        break
                    print("tap:", label)
                    tap(x, y)
                    pressed = True
                    break
            if pressed:
                break
        if not pressed:
            print("nothing to press; scrolling")
            swipe_up(deep=attempt % 3 == 2)
            time.sleep(2)
            continue
        time.sleep(2)

    print("gave up after 30 steps; last screen:", " ".join(t for t, _, _ in nodes(dump()))[:400])
    return 1


if __name__ == "__main__":
    sys.exit(main())
