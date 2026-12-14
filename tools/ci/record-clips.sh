#!/usr/bin/env bash
# Records the app running on the emulator, one clip per screen.
#
# This is a file rather than inline YAML because the emulator action runs each line
# of an inline script in its own shell: a variable set on one line is gone on the
# next, which is exactly how the first attempts lost the APK path.
set -x

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT" || exit 1
APK="$ROOT/SakinaAndroid/app/build/outputs/apk/release/app-release.apk"
mkdir -p clips shots

if [ ! -f "$APK" ]; then
  echo "no release APK at $APK"
  find "$ROOT" -name '*.apk' -print
  exit 1
fi
ls -l "$APK"

# The device exists before the system is up: wait for boot rather than sleeping.
adb wait-for-device
for _ in $(seq 1 60); do
  BOOTED="$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')"
  [ "$BOOTED" = "1" ] && break
  sleep 3
done
adb devices
adb shell getprop sys.boot_completed

adb install -r "$APK" || exit 1
adb shell settings put global window_animation_scale 1
adb shell settings put global transition_animation_scale 1
adb shell settings put global animator_duration_scale 1
adb shell am start -n com.sakina.app/.MainActivity
sleep 8
adb exec-out screencap -p > shots/00-launch.png

# A fresh install opens the language picker first, and behind it the onboarding.
# The promo needs the app's own screens, so walk through the first-run flow.
python3 tools/ci/tap_text.py "تأكيد" || true
sleep 3
adb exec-out screencap -p > shots/01-after-language.png
python3 tools/ci/tap_text.py "استخدم موقعي" || true
sleep 3
adb exec-out screencap -p > shots/02-after-location.png

record() { # name, then the commands to run while recording
  local name="$1"; shift
  adb shell rm -f "/sdcard/$name.mp4"
  adb shell screenrecord --size 1080x1920 --bit-rate 12M --time-limit 14 "/sdcard/$name.mp4" &
  local recorder=$!
  sleep 2
  "$@"
  sleep 2
  wait $recorder || true
  adb pull "/sdcard/$name.mp4" "clips/$name.mp4" || true
  adb exec-out screencap -p > "shots/$name.png" || true
}

home_scroll() { adb shell input swipe 540 1500 540 900 400; sleep 2; adb shell input swipe 540 900 540 1500 400; sleep 1; }
azkar_taps() { for _ in 1 2 3 4; do adb shell input tap 540 1500; sleep 1; done; }
list_scroll() { adb shell input swipe 540 1400 540 700 400; sleep 2; }
idle() { sleep 8; }

record clip1-home home_scroll

python3 tools/ci/tap_text.py "الأذكار" || true
sleep 3
record clip2-azkar azkar_taps

adb shell am start -n com.sakina.app/.MainActivity
sleep 3
python3 tools/ci/tap_text.py "القرآن الكريم" || true
sleep 3
record clip3-quran list_scroll

adb shell am start -n com.sakina.app/.MainActivity
sleep 3
python3 tools/ci/tap_text.py "القبلة" || true
sleep 3
record clip4-qibla idle

echo "== what was recorded =="
ls -l clips shots || true
adb logcat -d > shots/logcat.txt || true
