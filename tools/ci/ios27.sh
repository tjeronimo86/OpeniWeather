#!/bin/bash
# Prueft die Neuerungen aus 1.17: Highlights, drei Vorhersage-Ansichten, Querformat, XL-Widget.
set -x
PKG=de.tonyapps.wetter
OUT=out/verify
mkdir -p "$OUT"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
page() { adb shell am force-stop $PKG; sleep 3; adb shell am start -n $PKG/.DebugShotActivity --ei scene "$1" --ei scroll "$2" --ei mode "$3"; }

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell settings put global hide_error_dialogs 1
adb logcat -c
adb shell cmd locale set-app-locales $PKG --locales de

adb shell am start -n $PKG/.MainActivity
sleep 35
adb shell input keyevent KEYCODE_BACK; sleep 2
adb shell am force-stop $PKG

page 1 0 0; sleep 14; shot mode-conditions
page 3 0 1; sleep 14; shot mode-precip
page 1 0 2; sleep 14; shot mode-wind

# Querformat
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 3
adb shell am force-stop $PKG; sleep 2
adb shell am start -n $PKG/.MainActivity
sleep 15
adb shell input keyevent KEYCODE_BACK; sleep 2
shot landscape
adb shell input swipe 1600 800 1600 300 400; sleep 3
shot landscape-scrolled
adb shell settings put system user_rotation 0
sleep 3

adb shell am broadcast -n $PKG/.DebugRenderReceiver -a $PKG.DEBUG_RENDER
sleep 16
adb pull /sdcard/Android/data/$PKG/files/widgets "$OUT/widgets"

timeout 60 adb logcat -d -s 'WetterDebug:*' AndroidRuntime:E System.err:W > "$OUT/log.txt"
(cd out && zip -qr verify.zip verify)
exit 0
