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

# The stock AVD framebuffer is 320x640, so screenrecord's 1080x1920 was an upscale of a
# tiny surface and the footage came out soft. Set a real phone size first so the frames
# are native. Reversible: wm size reset on the next clean boot.
adb shell wm size 1080x1920
adb shell wm density 420
sleep 3
adb shell wm size

adb install -r "$APK" || exit 1
adb shell settings put global window_animation_scale 1
adb shell settings put global transition_animation_scale 1
# The city step's "use my location" reads LocationManager's last known fix, which is
# null on a fresh emulator, so the driver could only tap a button that did nothing.
# Grant the runtime permissions and hand the emulator a real fix at Mansoura.
adb shell pm grant com.sakina.app android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant com.sakina.app android.permission.ACCESS_COARSE_LOCATION || true
adb shell pm grant com.sakina.app android.permission.POST_NOTIFICATIONS || true
adb emu geo fix 31.0409 31.3785
adb shell dumpsys location | grep -m2 -i "last location" || true

adb shell settings put global animator_duration_scale 1
adb shell am start -n com.sakina.app/.MainActivity
sleep 8
adb exec-out screencap -p > shots/00-launch.png

# A fresh install opens the language picker, then notifications, then onboarding.
# The promo needs the app's own screens, so walk that flow to the home screen.
# First try walking the tour like a person would. If that does not reach the home
# screen, seed the app's own stored state and relaunch, so the capture still gets the
# real screens instead of the first-run flow.
if ! python3 tools/ci/drive_home.py; then
  echo "driver did not reach home; seeding the app state instead"
  bash tools/ci/seed_state.sh || true
fi
sleep 2
adb exec-out screencap -p > shots/01-home-or-stuck.png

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
