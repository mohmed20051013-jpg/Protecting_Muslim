#!/usr/bin/env bash
# Skips the first-run flow by writing the app's own stored state before launch.
#
# The promo needs the app's real screens, and the first-run tour (language, then the
# notifications step, then the welcome cards, the city, device admin and the secret
# key) is a long walk to drive blind. This writes the same preferences the app would
# have written itself, so the app opens on the home screen it shows a returning user.
# Nothing is faked in the app: same keys, same types, the app reads them normally.
#
# Requires root on the emulator image (the google_apis images allow adb root).
set -x

PKG=com.sakina.app
XML=/tmp/sakina-seed.xml

cat > "$XML" <<'EOF'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="lang">ar-EG</string>
    <boolean name="notif_asked" value="true" />
    <boolean name="notif_step_done" value="true" />
    <boolean name="onboarded" value="true" />
    <string name="place_lat">31.0409</string>
    <string name="place_lon">31.3785</string>
    <string name="place_label">المنصورة · مصر</string>
    <string name="place_source">picked</string>
</map>
EOF

adb root || exit 1
adb wait-for-device
sleep 2
adb shell am force-stop "$PKG"
adb push "$XML" /data/local/tmp/sakina-seed.xml || exit 1
adb shell "mkdir -p /data/data/$PKG/shared_prefs" || exit 1
adb shell "cp /data/local/tmp/sakina-seed.xml /data/data/$PKG/shared_prefs/sakina.xml" || exit 1
adb shell "OWN=\$(stat -c '%u:%g' /data/data/$PKG); chown \$OWN /data/data/$PKG/shared_prefs/sakina.xml; chmod 660 /data/data/$PKG/shared_prefs/sakina.xml; ls -l /data/data/$PKG/shared_prefs/"
adb shell "head -c 400 /data/data/$PKG/shared_prefs/sakina.xml"
adb shell am start -n "$PKG/.MainActivity"
sleep 10
adb exec-out screencap -p > shots/02-seeded.png
