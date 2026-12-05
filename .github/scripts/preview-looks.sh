#!/bin/bash
# Temporary (removed before the pull request): pictures of every style with a layout of its own,
# in its day and night look, with the demo car running, for George to see before the build goes in.
set -u
OUT=reports/looks; mkdir -p "$OUT"
PKG=com.obdreader.app
adb wait-for-device
adb shell settings put global hide_error_dialogs 1
sleep 20
adb shell input keyevent KEYCODE_HOME
for i in $(seq 1 60); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && adb shell pm path android > /dev/null 2>&1 && break
  sleep 5
done
adb install OBD2Reader.apk > "$OUT/install.txt" 2>&1 || { echo "install failed"; cat "$OUT/install.txt"; exit 1; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null || true
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
tap_text() {
  adb shell rm -f /sdcard/ui.xml
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb shell cat /sdcard/ui.xml > "$OUT/ui.xml"
  local b=$(python3 - "$1" "$OUT/ui.xml" <<'PY'
import re, sys
want, path = sys.argv[1].lower(), sys.argv[2]
xml = open(path, encoding='utf-8', errors='ignore').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = (re.search(r' text="([^"]*)"', n) or [None, ''])[1].lower()
    d = (re.search(r'content-desc="([^"]*)"', n) or [None, ''])[1].lower()
    if t == want or d == want:
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  if [ -n "$b" ]; then adb shell input tap $b; sleep 1; return 0; fi
  return 1
}
open_style() {   # $1 style id
  adb shell am force-stop $PKG; sleep 1
  timeout 60 adb shell am start -W -n $PKG/.MainActivity --es demo_style "$1" --es demo_car Ford,2010,Focus --ei demo_speed 94 > /dev/null
  sleep 5
  for i in 1 2 3 4; do tap_text "Not listed" > /dev/null || tap_text "Allow" > /dev/null || tap_text "Not now" > /dev/null || tap_text "Cancel" > /dev/null || break; sleep 1; done
}
FIRST=1
for ID in telemetry telemetry_day cockpit cockpit_day cyberpunk cyberpunk_day retro retro_day rally rally_night hairline hairline_day asphalt pitlane; do
  open_style "$ID"
  if ! tap_text "Demo car"; then adb shell input swipe 540 1500 540 900 300; sleep 1; tap_text "Demo car" || echo "$ID: no Demo car button" | tee -a "$OUT/result.txt"; fi
  sleep 10
  [ $FIRST = 1 ] && { for i in 1 2; do tap_text "Allow" > /dev/null || true; done; FIRST=0; }
  shot "$ID-1-dashboard"
  adb shell input swipe 540 1700 540 700 400; sleep 2
  shot "$ID-2-scrolled"
  adb shell input swipe 540 700 540 1700 300; adb shell input swipe 540 700 540 1700 300; sleep 1
  tap_text "Graphs" && { sleep 4; shot "$ID-3-graphs"; tap_text "Dashboard" > /dev/null; }
  tap_text "Diagnostics" && { sleep 2; shot "$ID-4-diagnostics"; tap_text "Dashboard" > /dev/null; }
  adb shell pidof $PKG > /dev/null && echo "$ID: OK" | tee -a "$OUT/result.txt" || echo "$ID: app stopped" | tee -a "$OUT/result.txt"
done
# The Style sheet, in a day look, scrolled to the layouts.
open_style telemetry_day
tap_text "Style" || tap_text "Appearance" || adb shell input tap 980 200
sleep 2; shot "sheet-1"
for n in 2 3 4 5; do adb shell input swipe 540 1900 540 900 400; sleep 1; shot "sheet-$n"; done
adb logcat -d -b crash > "$OUT/crash.txt" 2>&1 || true
