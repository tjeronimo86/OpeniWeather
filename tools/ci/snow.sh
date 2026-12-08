#!/bin/bash
# Nimmt das mittlere Widget bei Schneefall auf: Der Schnee soll fluessig fallen,
# nicht im Takt einzelner Bilder springen.
set -x
PKG=de.tonyapps.wetter
OUT=out/verify
mkdir -p "$OUT"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell settings put global hide_error_dialogs 1
adb shell am start -n $PKG/.MainActivity
sleep 35
adb shell am broadcast -n $PKG/.DebugRenderReceiver -a $PKG.DEBUG_PIN --es style MEDIUM
# Der Dialog braucht manchmal laenger, und uiautomator scheitert gern beim ersten Versuch
for try in 1 2 3 4 5 6; do
  sleep 5
  shot "pin-$try"
  adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml "$OUT/ui-$try.xml" || continue
  xy=$(python3 tools/ci/tap_add.py "$OUT/ui-$try.xml")
  if [ -n "$xy" ]; then adb shell input tap $xy; break; fi
done
sleep 8
shot nach-pin
adb shell input keyevent KEYCODE_HOME
# Szene direkt vor der Aufnahme setzen, sonst ueberschreibt echtes Wetter sie
for k in 1 2; do
  adb shell am broadcast -n $PKG/.DebugRenderReceiver -a $PKG.DEBUG_SCENE --ei scene 5
  sleep 40
done
shot schnee-1
sleep 1
shot schnee-2
adb shell screenrecord --time-limit 12 --size 540x1200 --bit-rate 8000000 /sdcard/snow.mp4
sleep 2
adb pull /sdcard/snow.mp4 "$OUT/snow.mp4"
adb shell dumpsys gfxinfo com.google.android.apps.nexuslauncher > "$OUT/gfx.txt"
timeout 60 adb logcat -d -s AndroidRuntime:E Widgets:W > "$OUT/log.txt"
(cd out && zip -qr verify.zip verify)
exit 0
