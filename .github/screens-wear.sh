#!/usr/bin/env bash
# Captures the watch app's debug build on a Wear OS emulator, with sample cars (see WearDebugFixturesReceiver), for checking its look.
# Pictures go into the job log as base64 JPEGs between "=====SHOT <name> BEGIN" and "=====SHOT <name> END", as in screens.sh.
set -u

PKG=com.bloo.bluelink
APK=$(ls wear/build/outputs/apk/sideload/debug/*.apk | head -1)
command -v convert >/dev/null || sudo apt-get install -y -qq imagemagick >/dev/null

shot() {
  local name=$1
  adb shell log -t BlooWear "SHOT $name" >/dev/null 2>&1
  adb exec-out screencap -p > "/tmp/$name.png"
  convert "/tmp/$name.png" -resize 360x -quality 85 "/tmp/$name.jpg"
  echo "=====SHOT $name BEGIN"
  base64 -w 0 "/tmp/$name.jpg"
  echo
  echo "=====SHOT $name END"
}

adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done
sleep 45
adb install -r -g "$APK"
read -r W H <<<"$(adb shell wm size | sed -E 's/.*: ([0-9]+)x([0-9]+).*/\1 \2/')"
echo "screen $W x $H"
cx=$((W / 2)); cy=$((H / 2))

adb shell am broadcast -n $PKG/$PKG.wear.WearDebugFixturesReceiver >/dev/null
sleep 3
adb shell am start -n $PKG/$PKG.wear.WearMainActivity >/dev/null
sleep 25
shot w01-car
# The car page scrolls down to its controls. Quick swipes: a slow one stalls on the emulator and reads as a hold, which opens the face editor.
# A flick, as a finger gives it: the pager needs a fast or long swipe to turn the page (a slow half swipe springs back).
adb shell input swipe $cx $((H * 9 / 10)) $cx $((H / 10)) 150; sleep 5
shot w02-car-scrolled
adb shell input swipe $cx $((H / 4)) $cx $((H * 3 / 4)) 400; sleep 5
# The next car.
adb shell input swipe $((W * 7 / 8)) $cy $((W / 8)) $cy 400; sleep 6
shot w03-second-car
adb shell input swipe $cx $((H * 9 / 10)) $cx $((H / 10)) 150; sleep 5
shot w04-second-car-scrolled
# The rest of the car's pages: care, then the watch's settings.
adb shell input swipe $cx $((H * 9 / 10)) $cx $((H / 10)) 150; sleep 5
shot w05-care
adb shell input swipe $cx $((H * 9 / 10)) $cx $((H / 10)) 150; sleep 5
shot w06-settings
# Large text on the watch (its own setting reaches 1.24), back on the face and one section: where a round screen runs out of room.
adb shell settings put system font_scale 1.24
adb shell am start -n $PKG/$PKG.wear.WearMainActivity >/dev/null; sleep 12
shot w10-bigtext-face
adb shell input swipe $cx $((H * 9 / 10)) $cx $((H / 10)) 150; sleep 5
shot w11-bigtext-section
adb shell settings put system font_scale 1.0; sleep 3
# The Tile, added through the system's debug surface (Wear OS 4+), then reached as a wearer does: from the watch face, a swipe left.
# Climate first: each add goes in at the front, so the car's Tile ends up first and Climate second.
adb shell am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation add-tile --ecn component $PKG/$PKG.wear.BlooClimateTileService 2>&1 | tail -1
adb shell am broadcast -a com.google.android.wearable.app.DEBUG_SURFACE --es operation add-tile --ecn component $PKG/$PKG.wear.BlooTileService 2>&1 | tail -1
adb shell input keyevent KEYCODE_HOME; sleep 6
shot w07-watch-face
adb shell input swipe $((W - 10)) $cy 10 $cy 250; sleep 10
shot w08-tile
adb shell input swipe $((W - 10)) $cy 10 $cy 250; sleep 10
shot w09-climate-tile

echo "=====CRASHES"
adb logcat -d -b crash | tail -40
echo "=====WATCH LOG"
adb logcat -d -s BlooWear:I | tail -60
adb emu kill >/dev/null 2>&1
exit 0
