#!/usr/bin/env bash
# Screenshots of every Sakina screen from a real emulator run.
# Each screen opens directly through the app's own launch extras, so no screen
# depends on a tap landing in the right place.
set -uo pipefail

PKG=com.sakina.app
APK=SakinaAndroid/app/build/outputs/apk/debug/app-debug.apk
OUT=shots
mkdir -p "$OUT"

# Heads-up notifications would sit over the top of every capture, so they are
# closed before the screen is grabbed.
# The system's "App is pinned" sheet covers the lock the first time it pins
# itself, and pressing its own button is the only safe way past it: Back would
# leave the lock entirely. Every press is reported so a wrong tap is visible.
dismiss_pinned() {
  local attempt centre
  for attempt in 1 2 3 4; do
    if ! adb shell uiautomator dump /sdcard/pin.xml >/dev/null 2>&1; then sleep 2; continue; fi
    adb pull /sdcard/pin.xml /tmp/pin.xml >/dev/null 2>&1
    if ! grep -qi "pinned" /tmp/pin.xml 2>/dev/null; then return 0; fi
    centre=$(tr '>' '\n' < /tmp/pin.xml \
      | grep 'text="GOT IT"' \
      | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p' \
      | head -1 | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
    if [ -n "$centre" ]; then
      echo "  pinning sheet: pressing GOT IT at $centre"
      adb shell input tap $centre >/dev/null 2>&1
    else
      echo "  pinning sheet: GOT IT not found, pressing the known place"
      adb shell input tap 857 1996 >/dev/null 2>&1
    fi
    sleep 3
    echo "  after pressing: $(adb shell dumpsys activity activities 2>/dev/null | grep -m1 'mResumedActivity' | tr -d '\r')"
  done
  grep -qi "pinned" /tmp/pin.xml 2>/dev/null && echo "WARNING: the pinning sheet is still up for $1"
  return 0
}

shot() {
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
  sleep 1
  # The system's "App is pinned" sheet covers the lock the first time it pins
  # itself. Its dump often fails while the sheet animates, so it is retried.
  dismiss_pinned "$1"
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null
  echo "shot $1"
}
# Waits until the app is resumed and its window has focus, so a capture can
# never be the splash screen.
settle() {
  local i
  for i in $(seq 1 20); do
    if adb shell dumpsys activity activities 2>/dev/null | grep -q "mResumedActivity.*$PKG"; then
      if adb shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus.*$PKG"; then
        sleep 3
        return 0
      fi
    fi
    sleep 2
  done
  sleep 3
}

open_screen() { # $1 name, $2 screen, $3 theme, extra flags...
  local name="$1" screen="$2" theme="$3"; shift 3
  adb shell am start -S -n "$PKG/.MainActivity" --es screen "$screen" --es theme "$theme" --ez onboarded true --es setup_key 4711 "$@" >/dev/null 2>&1
  settle
  shot "$name"
}

adb wait-for-device
adb root >/dev/null 2>&1
adb wait-for-device
adb shell date 120912252026.00 >/dev/null 2>&1
adb install -r "$APK" >/dev/null 2>&1 || { echo "install failed"; exit 1; }
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1
adb shell appops set "$PKG" SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1
# Android 14 refuses the full-screen lock by default on a fresh install, so the
# capture allows it the way a person would after the app asks.
adb shell appops set "$PKG" USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1
# A heads-up banner would hang over the top of every capture; they are
# switched off for the run instead of being chased away per screen.
adb shell settings put global heads_up_notifications_enabled 0 >/dev/null 2>&1

# First run: the intro, then the readiness screen, untouched prefs.
adb shell cmd uimode night yes >/dev/null 2>&1
adb shell am force-stop "$PKG" >/dev/null 2>&1
adb shell am start -n "$PKG/.MainActivity" --es setup_key 4711 >/dev/null 2>&1
settle
shot 00-onboarding
adb shell am start -S -n "$PKG/.MainActivity" --ez skip_intro true --es setup_key 4711 >/dev/null 2>&1
settle
shot 00b-readiness

# Dark is the default look: every screen on its own.
open_screen 01-home-dark home dark
open_screen 02-prayer-dark prayer dark
open_screen 03-qibla-dark qibla dark
open_screen 04-adhkar-dark adhkar dark
open_screen 04b-duas-dark duas dark
open_screen 05-commit-dark commit dark
open_screen 06-settings-dark settings dark
open_screen 09-quran quran dark
# The reader opens on Al-Fatiha, so the ayah markers, the Amiri font and the
# tafsir panel are all in one picture.
adb shell am start -S -n "$PKG/.MainActivity" --es screen quran --ez onboarded true \
  --es setup_key 4711 --ei quran_surah 1 >/dev/null 2>&1
settle
shot 09b-quran-fatiha

# The light option, for comparison only.
open_screen 07-home-light home light
open_screen 08-prayer-light prayer light

# The lock opens the way a real phone opens it: the app's own prayer alarm.
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1
adb shell am force-stop "$PKG" >/dev/null 2>&1
adb shell am start -n "$PKG/.MainActivity" --ez onboarded true --es setup_key 4711 >/dev/null 2>&1
settle
adb shell input keyevent 26 >/dev/null 2>&1
sleep 2
# A synced clock snaps back to network time within seconds, so the device stops
# trusting the network before its time is moved.
adb shell settings put global auto_time 0 >/dev/null 2>&1
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1
adb shell date 120912312026.00 >/dev/null 2>&1
# The alarm path is what real phones use, but a runner can drop the full-screen
# launch, so the lock is also opened directly for the picture.
adb shell am start -n "$PKG/.MainActivity" --ez show_lock true --es setup_key 4711 >/dev/null 2>&1
# The alarm is what opens the lock; the capture waits for it rather than for a
# fixed number of seconds, so a slow runner cannot photograph a black screen.
lock_up() {
  adb shell dumpsys activity activities 2>/dev/null | grep -q "mResumedActivity.*LockActivity"
}
for _ in $(seq 1 30); do
  if lock_up; then break; fi
  sleep 2
done
adb shell input keyevent 224 >/dev/null 2>&1
sleep 3
# As device owner the app pins itself with no system confirmation at all, which
# is also the way it is meant to run on the owner's own phone. Without this the
# "App is pinned" sheet covers the lock on every first pin.
adb shell dpm set-device-owner "$PKG/.SakinaAdminReceiver" >/dev/null 2>&1
sleep 2
adb shell am start -n "$PKG/.MainActivity" --ez show_lock true --es setup_key 4711 >/dev/null 2>&1
sleep 8
# If the pinning sheet has to be answered, the lock is checked afterwards and
# opened again when that press took it away, so the picture is always the lock.
for attempt in 1 2 3; do
  dismiss_pinned 10-lock-prayer
  if lock_up; then break; fi
  echo "  the lock left the screen, opening it again"
  adb shell am start -n "$PKG/.MainActivity" --ez show_lock true --es setup_key 4711 >/dev/null 2>&1
  sleep 6
done
if ! lock_up; then echo "WARNING: the lock is not on screen for the picture"; fi
adb exec-out screencap -p > "$OUT/10-lock-prayer.png" 2>/dev/null
echo "shot 10-lock-prayer"

ls -l "$OUT"
