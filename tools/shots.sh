#!/usr/bin/env bash
# Screenshots of every Sakina screen from a real emulator run.
set -uo pipefail

PKG=com.sakina.app
APK=SakinaAndroid/app/build/outputs/apk/debug/app-debug.apk
OUT=shots
mkdir -p "$OUT"

shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; echo "shot $1"; }

# Tap the bottom-bar item whose label contains $1 (lowest node on screen wins,
# so a matching tile further up the page is never picked by mistake).
tap_bar() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
  local xy
  xy=$(python3 - "$OUT/ui.xml" "$1" <<'PY'
import re, sys
path, needle = sys.argv[1], sys.argv[2]
try:
    xml = open(path, encoding='utf-8').read()
except OSError:
    print("")
    raise SystemExit
best = None
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if needle in m.group(1):
        x1, y1, x2, y2 = map(int, m.group(2, 3, 4, 5))
        if best is None or y2 > best[3]:
            best = (x1, y1, x2, y2)
if best:
    print(f"{(best[0] + best[2]) // 2} {(best[1] + best[3]) // 2}")
else:
    print("")
PY
)
  if [ -z "$xy" ]; then echo "not found on screen: $1"; return 1; fi
  adb shell input tap $xy >/dev/null 2>&1
  sleep 3
}

adb wait-for-device
# root lets the run move the emulator clock so the app's own alarm can fire
adb root >/dev/null 2>&1
adb wait-for-device
adb shell date 120912252026.00 >/dev/null 2>&1
adb install -r "$APK" >/dev/null 2>&1 || { echo "install failed"; exit 1; }
# Grant up front: the runtime permission dialog would sit over the first screenshot
# and hide every label the run needs to tap.
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1

adb shell cmd uimode night no >/dev/null 2>&1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 18
shot 00-onboarding
tap_bar "ابدأ" || true
sleep 4
shot 00b-readiness
tap_bar "تم، ابدأ" || true
sleep 3
shot 01-home-light
tap_bar "المواقيت" && shot 02-prayer-light
# The summer-time control and the city picker sit at the bottom of this screen.
for i in 1 2 3 4 5 6 7 8; do adb shell input swipe 540 1800 540 500 200 >/dev/null 2>&1; sleep 1; done
shot 02b-prayer-time-controls
tap_bar "مفعّل" && shot 02c-prayer-dst-on
tap_bar "الأذكار" && shot 03-adhkar-light
tap_bar "الالتزام" && shot 04-commit-light
tap_bar "الإعدادات" && shot 05-settings-light
tap_bar "نيل" && sleep 2 && shot 05b-theme-nile
tap_bar "فاتح" && sleep 2 && shot 05c-light-mode
tap_bar "داكن" && sleep 2

adb shell cmd uimode night yes >/dev/null 2>&1
adb shell am force-stop "$PKG" >/dev/null 2>&1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 9
shot 06-home-dark
tap_bar "المواقيت" && shot 07-prayer-dark
tap_bar "الأذكار" && shot 08-adhkar-dark
tap_bar "الالتزام" && shot 09-commit-dark

# The lock activity is not exported (on purpose), so it opens the way a real
# phone opens it: the app's own prayer alarm. The clock was set to 14:25 Cairo
# before the install, so the Asr alarm is pending.
adb shell cmd uimode night no >/dev/null 2>&1
adb shell am force-stop "$PKG" >/dev/null 2>&1
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 8
adb shell input keyevent 26 >/dev/null 2>&1
sleep 2
adb shell date 120912312026.00 >/dev/null 2>&1
sleep 20
shot 10-lock-prayer

ls -l "$OUT"
