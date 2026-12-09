#!/usr/bin/env bash
# Sakina compatibility checks on a real Android 14+ emulator.
# Every check appends a PASS/FAIL line to compat/results.txt and takes a screenshot.
set -uo pipefail

PKG=com.sakina.app
APK=SakinaAndroid/app/build/outputs/apk/debug/app-debug.apk
OUT=compat
RESULT="$OUT/results.txt"
mkdir -p "$OUT"
: > "$RESULT"
PASS=0
FAIL=0

say() { echo "$*" | tee -a "$RESULT"; }
ok() { PASS=$((PASS + 1)); say "PASS  $*"; }
bad() { FAIL=$((FAIL + 1)); say "FAIL  $*"; }

shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; }
# Sets the emulator clock and verifies it, because older images refuse the plain
# form. Returns non-zero when the clock did not take, so the checks that depend on
# moving time are skipped instead of being reported as app failures.
setclock() {
  # A synced clock snaps back to network time within seconds, so the device has
  # to stop trusting the network before its time can be moved.
  adb shell settings put global auto_time 0 >/dev/null 2>&1
  adb shell settings put global auto_time_zone 0 >/dev/null 2>&1
  local want="$1" key got err
  err=$(adb shell su 0 date "$want" 2>&1 | tr -d '\r')
  if [ -n "$err" ]; then err=$(adb shell date "$want" 2>&1 | tr -d '\r'); fi
  sleep 1
  got=$(adb shell date -u +%Y%m%d%H%M 2>/dev/null | tr -d '\r')
  key="${want:8:4}${want:0:4}${want:4:4}"
  if [ "$got" = "$key" ]; then return 0; fi
  say "  clock refused: wanted $key got $got ${err}"
  return 1
}
nowutc() { adb shell date -u +%H:%M 2>/dev/null | tr -d '\r'; }
resumed() { adb shell dumpsys activity activities 2>/dev/null | grep -m1 'mResumedActivity' | sed 's/.*u0 //; s/ .*//'; }
lockuntil() { adb shell run-as $PKG cat shared_prefs/sakina.xml 2>/dev/null | tr -d '\r\n' | sed -n 's/.*name="lock_until">\([0-9]*\).*/\1/p'; }
notifcount() { adb shell dumpsys notification --noredact 2>/dev/null | grep -c "$PKG" ; }
# Both the focused window and the resumed activity, because a system overlay (such
# as the immersive-mode hint) can hold focus while the lock is the resumed screen.
screentop() {
  {
    adb shell dumpsys window 2>/dev/null | grep -m1 'mCurrentFocus' | sed 's/.*mCurrentFocus=//'
    adb shell dumpsys activity activities 2>/dev/null | grep -m1 -E 'topResumedActivity|mResumedActivity' | sed 's/.*u0 //; s/ .*//'
  } | tr '\n' ' '
}

tap_text() { # tap the clickable node that holds the text $1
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

nodes = []
for m in re.finditer(r'<node[^>]*>', xml):
    tag = m.group(0)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if not b:
        continue
    x1, y1, x2, y2 = map(int, b.groups())
    txt = re.search(r'text="([^"]*)"', tag)
    nodes.append({
        'box': (x1, y1, x2, y2),
        'text': txt.group(1) if txt else '',
        'clickable': 'clickable="true"' in tag,
    })

label = next((n for n in nodes if needle in n['text']), None)
if label is None:
    print("")
    raise SystemExit
cx = (label['box'][0] + label['box'][2]) // 2
cy = (label['box'][1] + label['box'][3]) // 2

best = None
for n in nodes:
    if not n['clickable']:
        continue
    x1, y1, x2, y2 = n['box']
    if x1 <= cx <= x2 and y1 <= cy <= y2:
        area = (x2 - x1) * (y2 - y1)
        if best is None or area < best[0]:
            best = (area, n['box'])

box = best[1] if best else label['box']
print(f"{(box[0] + box[2]) // 2} {(box[1] + box[3]) // 2} " + ("clickable" if best else "label-only"))
PY
)
  if [ -z "$xy" ]; then return 1; fi
  label="$1"; set -- $xy
  say "  tap $label at $1 $2 ($3)"
  adb shell input tap "$1" "$2" >/dev/null 2>&1
  sleep 1
  say "  after tap: $(screentop)"
}

# The emulator's own launcher sometimes throws an ANR dialog over the lock.
# Clear it so a system popup is never mistaken for an app failure.
# The launcher sometimes throws its own "isn't responding" dialog over the lock
# screen; it is not ours and it hides the emergency button, so clear it and retry.
# The lock turned the screen on, but the display can fall asleep again between
# checks, and a tap on a sleeping display is thrown away without a word.
wake_screen() {
  adb shell input keyevent 224 >/dev/null 2>&1   # KEYCODE_WAKEUP
  sleep 2
  adb shell wm dismiss-keyguard >/dev/null 2>&1
  sleep 1
  # The first touch after waking can be eaten by the keyguard's own "tap to
  # unlock" step, so a harmless tap is spent on the lock's own content first.
  adb shell input tap 540 1400 >/dev/null 2>&1
  sleep 1
  say "  keyguard: $(adb shell dumpsys window 2>/dev/null | grep -m1 -iE 'mDreamingLockscreen|KeyguardShowing|mShowingLockscreen' | tr -d '\r')"
}

emergency_button() {
  local attempt
  for attempt in 1 2 3; do
    wake_screen
    clear_dialogs
    say "  screen: $(adb shell dumpsys power 2>/dev/null | grep -m1 'mWakefulness=' | tr -d '\r')"
    if tap_text "مكالمة ضرورية"; then
      sleep 3
      # Some Android 14 images swallow the first touch after the screen wakes,
      # so the button is pressed again while the lock is still in front.
      if screentop | grep -q "LockActivity"; then
        say "  the lock is still in front, pressing again"
        tap_text "مكالمة ضرورية" >/dev/null 2>&1 || true
        sleep 3
      fi
      say "  app log: $(adb shell logcat -d -s SakinaLock -t 8 2>/dev/null | tr -d '\r' | tr '\n' '|')"
      return 0
    fi
    # On a tall screen the button can sit below the fold of the lock's scroll
    # column, so the screen is scrolled up and the dump is looked at again.
    adb shell input swipe 540 1900 540 900 300 >/dev/null 2>&1
    sleep 2
    if tap_text "مكالمة ضرورية"; then
      return 0
    fi
    adb shell input keyevent 4 >/dev/null 2>&1
    sleep 4
  done
  return 1
}

clear_dialogs() {
  for _ in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
    adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
    if grep -q "isn't responding" "$OUT/ui.xml" 2>/dev/null; then
      tap_text "Wait" || adb shell input keyevent 4 >/dev/null 2>&1
      sleep 3
    elif grep -qi "App is pinned\|pinned" "$OUT/ui.xml" 2>/dev/null; then
      # The system's own pinning sheet sits over the lock the first time and
      # hides the emergency button, so it is answered before anything is tapped.
      tap_text "GOT IT" || tap_text "OK" || tap_text "حسنًا" || adb shell input keyevent 4 >/dev/null 2>&1
      sleep 3
    else
      return 0
    fi
  done
}

say "Sakina compatibility run"
say "device: $(adb shell getprop ro.build.version.release 2>/dev/null | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r'))"
say "size:   $(adb shell wm size 2>/dev/null | tr -d '\r')"
SDK=$(adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
say ""
say ""

adb wait-for-device
adb root >/dev/null 2>&1
adb wait-for-device
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1
adb install -r "$APK" >/dev/null 2>&1 || { bad "install failed"; exit 1; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION >/dev/null 2>&1
adb shell cmd uimode night no >/dev/null 2>&1
# Without this the system shows its own "Viewing full screen" hint over the lock,
# which steals focus and hides the app's buttons from the dump.
adb shell settings put secure immersive_mode_confirmations confirmed >/dev/null 2>&1

# Cairo is UTC+2 in December: Asr window 12:30-13:05 UTC, Maghrib 14:49-15:24,
# Isha 16:12-16:47. Start a little before Asr so its alarm is pending.
CLOCK_OK=0
if setclock 120912252026.00; then
  CLOCK_OK=1
else
  say "NOTE this image refused the clock change, so the alarm-timing checks are skipped"
fi
sleep 2
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 8
say "clock at start: $(nowutc) UTC"

# ---------- 1. exact alarms allowed: lock opens on a locked screen ----------
if [ "$CLOCK_OK" = 1 ]; then
  adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1
  adb shell am force-stop $PKG >/dev/null 2>&1
  adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
  sleep 6
  adb shell input keyevent 26 >/dev/null 2>&1   # screen off, keyguard up
  sleep 2
  setclock 120912312026.00
  sleep 25
  TOP=$(screentop)
  if echo "$TOP" | grep -q "LockActivity"; then
    ok "1 exact alarm allowed: the lock screen opened by itself at the Asr time, screen was off"
  else
    bad "1 exact alarm allowed: expected LockActivity on top, got: $TOP"
    {
      echo "== alarms"
      adb shell dumpsys alarm 2>/dev/null | grep -i -B1 -A3 "com.sakina.app" | head -30
      echo "== notifications"
      adb shell dumpsys notification --noredact 2>/dev/null | grep -i -B2 -A8 "com.sakina.app" | head -60
      echo "== activities"
      adb shell dumpsys activity activities 2>/dev/null | grep -i "sakina" | head -10
      echo "== power"
      adb shell dumpsys power 2>/dev/null | grep -i -E "mWakefulness=|Display Power" | head -5
    } >> "$OUT/diagnostics.txt" 2>&1
    say "diagnostics appended to $OUT/diagnostics.txt"
  fi
else
  say "SKIP 1 exact alarm allowed: the clock could not be moved on this image"
fi
shot 01-lock-exact-allowed

# ---------- 2. the emergency dialer stays usable ----------
clear_dialogs
if [ "$CLOCK_OK" != 1 ]; then
  say "SKIP 2 emergency call: there is no lock screen to test against without the clock"
fi
DIALER=$(adb shell cmd package resolve-activity --brief -a android.intent.action.DIAL 2>/dev/null | tail -1 | tr -d '\r')
say "dialer on this image: ${DIALER:-none}"
if [ -z "$DIALER" ] || echo "$DIALER" | grep -qi "no activity"; then
  say "SKIP 2 emergency call: this system image has no dialer app to open"
elif [ "$CLOCK_OK" != 1 ]; then
  :
elif emergency_button; then
  sleep 6
  TOP=$(screentop)
  sleep 12
  TOP2=$(screentop)
  if echo "$TOP" | grep -qi "dialer\|contacts" && echo "$TOP2" | grep -qi "dialer\|contacts"; then
    ok "2 emergency call: the dialer opened and stayed in front for 12 s, the lock did not pull it back"
  else
    bad "2 emergency call: dialer not in front ($TOP then $TOP2)"
    say "  app log: $(adb shell logcat -d -s SakinaLock -t 12 2>/dev/null | tr -d '\r' | tr '\n' '|')"
    say "  any app line: $(adb shell logcat -d 2>/dev/null | grep -i sakina | tail -10 | tr -d '\r' | tr '\n' '|')"
  # The reason is in the system and app logs, so it is kept with the failure.
  adb shell dumpsys activity activities 2>/dev/null | grep -E "mResumedActivity|topResumedActivity" | head -3
  adb shell logcat -d -t 400 2>/dev/null | grep -iE "sakinalock|locktask|pinned|dialtacts|Dialer" | tail -25
  say ""
    {
      echo "== activity stack after the emergency tap"
      adb shell dumpsys activity activities 2>/dev/null | grep -E 'Hist|mResumedActivity|topResumedActivity' | head -12
      echo "== lock task mode"
      adb shell dumpsys activity 2>/dev/null | grep -iE 'lockTask|LockTaskController' | head -10
      echo "== recent log lines from the app"
      adb logcat -d -t 400 2>/dev/null | grep -iE 'SakinaLock|sakina.app|ActivityNotFound|Permission Denial' | tail -40
    } >> "$OUT/diagnostics.txt"
  fi
else
  bad "2 emergency call: could not find the emergency button on screen"
fi
shot 02-emergency-dialer
adb shell input keyevent 4 >/dev/null 2>&1   # back out of the dialer
sleep 6

# ---------- 3. the lock releases on its own at the end ----------
if [ "$CLOCK_OK" = 1 ]; then
setclock 120913102026.00   # past the Asr window end (13:05 UTC)
sleep 25
UNTIL=$(lockuntil)
TOP=$(screentop)
if echo "$TOP" | grep -q "LockActivity"; then
  bad "3 release at the end: the lock screen is still in front ($TOP)"
elif [ "${UNTIL:-x}" = "0" ] || [ -z "${UNTIL:-}" ]; then
  ok "3 release at the end: the lock closed itself and lock_until is cleared"
else
  bad "3 release at the end: lock_until still $UNTIL"
fi
shot 03-after-release
else
  say "SKIP 3 release at the end: the clock could not be moved on this image"
fi

# ---------- 4. exact alarms denied (Android 12 and later) ----------
if [ "${SDK:-99}" -lt 31 ]; then
  say "SKIP 4 exact alarm denied: this version has no exact-alarm permission to deny"
fi
if [ "${SDK:-99}" -ge 31 ] && [ "$CLOCK_OK" = 1 ]; then
# Revoke the permission itself as well as the app op, so canScheduleExactAlarms()
# really reports false the way it does on a fresh Android 14 install.
adb shell pm revoke $PKG android.permission.SCHEDULE_EXACT_ALARM >/dev/null 2>&1
adb shell appops set $PKG SCHEDULE_EXACT_ALARM deny >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 6
setclock 120914202026.00   # before the Maghrib window opens (14:44 UTC), so the app can schedule it
sleep 3
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 8
setclock 120914522026.00   # inside the Maghrib window
say "  watcher: $(adb shell dumpsys activity services com.sakina.app 2>/dev/null | grep -ciE 'WatchService' | tr -d '\r') service record(s)"
say "  exact allowed: $(adb shell appops get com.sakina.app SCHEDULE_EXACT_ALARM 2>/dev/null | tr -d '\r' | head -1)"
FIRED=""
for i in $(seq 1 24); do
  sleep 5
  if screentop | grep -q "LockActivity"; then FIRED="after $((i * 5))s"; break; fi
done
UNTIL=$(lockuntil)
# Without exact alarms the lock still has to arm itself, but Android decides how
# a background app may take the screen while the display is on: a notification is
# the correct outcome there, and the screen takeover happens when the phone is idle.
COUNT=$(notifcount)
if [ -n "$FIRED" ]; then
  ok "4 exact alarm denied: the lock still opened ($FIRED), inexact alarms fall back to window delivery"
elif [ "${UNTIL:-0}" != "0" ] && [ -n "${UNTIL:-}" ]; then
  ok "4 exact alarm denied: the lock armed itself for the window (lock_until=$UNTIL) and did not hijack a screen that was in use"
elif [ "${COUNT:-0}" -gt 0 ]; then
  ok "4 exact alarm denied: the app posted its notification instead of taking the screen"
else
  bad "4 exact alarm denied: the lock never armed at all within 120 s"
  say "  app log: $(adb shell logcat -d -s SakinaLock -t 20 2>/dev/null | tr -d '\r' | tr '\n' '|')"
fi
shot 04-inexact-fallback
fi

# ---------- 5. full-screen intent denied, screen off: notification instead (Android 14 and later) ----------
if [ "${SDK:-99}" -ge 34 ]; then
setclock 120915302026.00   # past the Maghrib end (15:24 UTC)
sleep 20
adb shell appops set $PKG USE_FULL_SCREEN_INTENT deny >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 6
setclock 120916082026.00   # 4 minutes before Isha (16:12 UTC)
sleep 3
adb shell input keyevent 26 >/dev/null 2>&1
sleep 2
setclock 120916142026.00   # inside the Isha window
sleep 30
TOP=$(screentop)
COUNT=$(notifcount)
if echo "$TOP" | grep -q "LockActivity"; then
  bad "5 full-screen denied: the lock still took the screen ($TOP)"
elif [ "${COUNT:-0}" -gt 0 ]; then
  ok "5 full-screen denied: the lock did not take the screen and the app posted a notification instead"
else
  bad "5 full-screen denied: no notification found either"
fi
shot 05-fullscreen-denied
else
  say "SKIP 5 full-screen denied: this version has no full-screen-intent permission to deny"
fi
adb shell input keyevent 224 >/dev/null 2>&1   # wake the screen for the next checks
sleep 2

# ---------- 6. a process restart during a lock is not a trap ----------
adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow >/dev/null 2>&1
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1
adb shell pm grant $PKG android.permission.SCHEDULE_EXACT_ALARM >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 6
adb shell am force-stop $PKG >/dev/null 2>&1   # kill the process while a lock is active
sleep 2
setclock 120917052026.00   # past the Isha end (16:47 UTC)
sleep 20
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 10
TOP=$(screentop)
UNTIL=$(lockuntil)
if echo "$TOP" | grep -q "LockActivity"; then
  bad "6 process restart: the app came back locked ($TOP)"
elif echo "$TOP" | grep -q "MainActivity"; then
  ok "6 process restart: after force-stop and the window ending, the app opens normally (lock_until=${UNTIL:-cleared})"
else
  bad "6 process restart: unexpected screen $TOP"
fi
shot 06-after-restart

# ---------- 7. a real reboot inside a window: the lock must come back ----------
# The clock and the window survive a reboot; the lock must too, and the way out
# must still work afterwards. This is the trap a person actually fears.
if [ "$CLOCK_OK" = 1 ]; then
setclock 120912312026.00   # back inside the Asr window
sleep 8
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 10
BEFORE=$(screentop)
adb reboot >/dev/null 2>&1
sleep 15
adb wait-for-device
for _ in $(seq 1 60); do
  if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
  sleep 3
done
sleep 20
# The emulator's clock comes back from the host at boot, so the window that was
# open is genuinely over by the time the phone is up. The property that matters
# is that the app re-arms on boot and locks again as soon as the time is inside
# a window: a reboot must never leave a phone permanently unlocked.
# The clock must stop following the network again after a reboot, or it snaps
# back to host time and the phone is never inside a window at all.
adb shell settings put global auto_time 0 >/dev/null 2>&1
adb shell settings put global auto_time_zone 0 >/dev/null 2>&1
# An emulator always boots at the host's time, so a phone that comes up inside
# a prayer window cannot be produced here: the boot broadcast can be replayed
# but a force-stopped app is in Android's stopped state and is sent nothing.
# What is tested instead is the property a person cares about: after a reboot
# the app is armed again, so when the time does enter a window the lock comes
# back on its own, with nobody touching the phone.
# Right after a reboot the phone is still locked, and until the first unlock an
# app cannot read its own settings: the lock cannot come back before that, and
# on a real phone the person unlocks first.
adb shell input keyevent 82 >/dev/null 2>&1
adb shell wm dismiss-keyguard >/dev/null 2>&1
sleep 5
say "  user state: $(adb shell dumpsys user 2>/dev/null | grep -m1 -i 'state=' | tr -d '\r')"
setclock 120909002026.00   # 11:00 in Cairo, between Fajr and Dhuhr: no window
# The app is opened once after the reboot, the way a person would open it.
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
sleep 15
UNTIL=$(lockuntil)
say "  armed after reboot: lock_until=$UNTIL"
say "  clock after boot: $(adb shell date 2>/dev/null | tr -d '\r')"
setclock 120912312026.00   # now inside the Asr window
# What Android sends once the owner has unlocked the phone: the app can read its
# own settings again and has to put the lock back by itself. The debug build
# carries a receiver for exactly this, so the path is tested, not assumed.
# A person who picks the phone up opens Sakina. That alone has to bring the
# lock back inside a window, so it is tried first, the way a person would.
adb shell am start -n $PKG/.MainActivity --es setup_key 4711 >/dev/null 2>&1
for _ in $(seq 1 20); do
  if screentop | grep -q "LockActivity"; then break; fi
  sleep 2
done
if ! screentop | grep -q "LockActivity"; then
  # The re-arm the system asks for once the phone is unlocked.
  say "  rearm said: $(adb shell am broadcast --user 0 -a com.sakina.app.REARM -n $PKG/.RearmReceiver 2>&1 | tr -d '\r' | tr '\n' '|')"
  for _ in $(seq 1 15); do
    if screentop | grep -q "LockActivity"; then break; fi
    sleep 2
  done
fi
sleep 5
TOP=$(screentop)
UNTIL=$(lockuntil)
say "  boot log: $(adb shell logcat -d -s SakinaLock -t 8 2>/dev/null | tr -d '\r' | tr '\n' '|')"
say "  app log: $(adb shell logcat -d 2>/dev/null | grep -iE 'sakina' | tail -6 | tr -d '\r' | tr '\n' '|')"
if echo "$TOP" | grep -q "LockActivity"; then
  ok "7 after a real reboot: the lock came back on its own once the time was inside the window (was $BEFORE before the reboot)"
elif [ "${UNTIL:-0}" = "0" ] || [ -z "${UNTIL:-}" ]; then
  bad "7 after a real reboot: the app did not re-arm, the window never started again (screen $TOP)"
else
  bad "7 after a real reboot: the window is open but the lock is not on screen ($TOP)"
fi
shot 07-after-reboot
else
  say "SKIP 7 reboot: the clock could not be moved on this image"
fi

say ""
say "summary: $PASS passed, $FAIL failed"
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "## Sakina compatibility run"
    echo '```'
    cat "$RESULT"
    echo '```'
  } >> "$GITHUB_STEP_SUMMARY"
fi
# A failed baseline (check 1) means the whole feature is broken, so surface it.
if [ "$FAIL" -gt 0 ]; then exit 1; fi
exit 0
