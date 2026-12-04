#!/usr/bin/env bash
# Captures the debug build's sample garage on an emulator, for checking the app's look and motion without a
# real account (see DebugSampleGarage's "full" mode). Run by .github/workflows/screens.yml.
#
# Each screenshot is printed into the job log as a downscaled JPEG in base64, between
# "=====SHOT <name> BEGIN" and "=====SHOT <name> END", so it can be read back from the log alone. Frame
# timing from `dumpsys gfxinfo` is printed around the garage swipes. The emulator renders in software
# (SwiftShader), so the frame numbers are slower than a phone's: compare runs with each other, not with a device.
set -u

PKG=com.bloo.bluelink.debug
APP=com.bloo.bluelink
APK=$(ls app/build/outputs/apk/sideload/debug/*.apk | head -1)
command -v convert >/dev/null || sudo apt-get install -y -qq imagemagick >/dev/null
command -v ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null

shot() {
  local name=$1
  alive "$name"
  # A marker in the app's log, so its map lines read in order against the shots.
  adb shell log -t BlooApp "SHOT $name" >/dev/null 2>&1
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
  adb exec-out screencap -p > "/tmp/$name.png"
  convert "/tmp/$name.png" -resize 540x -quality 80 "/tmp/$name.jpg"
  echo "=====SHOT $name BEGIN"
  base64 -w 0 "/tmp/$name.jpg"
  echo
  echo "=====SHOT $name END"
}

# Taps the centre of the first on-screen node whose text or content description matches the regex [$1], or the point [$2 $3]
# when the screen cannot be read: uiautomator gives up waiting for an idle screen while the ambient background is still moving.
# The centre of the first node whose text or description matches $1, as "x y"; nothing if none is on screen.
find_node() {
  rm -f /tmp/ui.xml; adb shell rm -f /sdcard/ui.xml
  # "null root node" comes and goes while the window settles: a few tries.
  for _ in 1 2; do
    adb shell uiautomator dump /sdcard/ui.xml 2>&1 | grep -v "dumped to" >&2
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    grep -q "<node" /tmp/ui.xml 2>/dev/null && break
    sleep 2
  done
  python3 - "$1" <<'PY'
import re, sys
pat = re.compile(sys.argv[1], re.I)
try:
    xml = open("/tmp/ui.xml", encoding="utf-8", errors="ignore").read()
except OSError:
    sys.exit()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r' content-desc="([^"]*)"', n)
    if any(pat.search(x.group(1).strip()) for x in (t, d) if x):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x0, y0, x1, y1 = map(int, b.groups())
            print((x0 + x1) // 2, (y0 + y1) // 2)
            break
PY
}

tap_node() {
  local xy
  xy=$(find_node "$1")
  if [ -n "$xy" ]; then
    echo "tap '$1' at $xy"
    adb shell input tap $xy
  elif [ -n "${2:-}" ]; then
    echo "no node matches '$1': tapping $2 $3"
    adb shell input tap "$2" "$3"
  else
    echo "no node matches '$1'"
  fi
}


launch() {
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/$APP.MainActivity >/dev/null
  sleep "${1:-20}"
}

# The main thread's stack from the newest "not responding" trace, if there is one: what the app was stuck on.
anr_stack() {
  local f
  f=$(adb shell 'ls -t /data/anr/ 2>/dev/null | head -1' | tr -d '\r')
  [ -z "$f" ] && return
  echo "=====ANR TRACE $f"
  adb shell "cat /data/anr/$f" | awk '/^"main"/{p=1} p{print} /^$/{if(p) exit}' | head -60
}

# Every text and content description on screen, so a run shows what the taps could have matched.
labels() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || return
  echo "=====LABELS"
  python3 - <<'PY'
import re
xml = open("/tmp/ui.xml", encoding="utf-8", errors="ignore").read()
seen = []
for n in re.findall(r'<node [^>]*>', xml):
    for attr in ("text", "content-desc"):
        m = re.search(' %s="([^"]+)"' % attr, n)
        if m and m.group(1) not in seen: seen.append(m.group(1))
print(" | ".join(seen[:80]))
PY
}

# The same garage swipes with the system Battery Saver on, which runs the app lean (solid fills instead of live
# blur, plain fades instead of springs): the difference between the two timings is what the glass costs.
lean_pass() {
  adb shell cmd power set-mode 1
  launch 20
  alive lean
  adb shell dumpsys gfxinfo $PKG reset >/dev/null
  for i in 1 2 3 4 5 6; do
    adb shell input swipe 950 1200 130 1200 280; sleep 1.5
    adb shell input swipe 130 1200 950 1200 280; sleep 1.5
  done
  frames garage-swipes-lean
  shot 10-garage-lean
  adb shell cmd power set-mode 0
}

fixture() { adb shell am broadcast -n $PKG/$APP.DebugFixturesReceiver --es cmd "$1" >/dev/null; sleep 2; }

frames() {
  echo "=====FRAMES $1"
  adb shell dumpsys gfxinfo $PKG | grep -E "Total frames rendered|Janky frames|percentile|Number (Missed Vsync|High input latency|Slow UI thread|Slow bitmap uploads|Slow issue draw commands|Frame deadline missed)" | sed 's/^ *//'
}

alive() {
  if [ "$(adb get-state 2>/dev/null)" != "device" ]; then
    echo "=====DEVICE LOST before: $1"
    echo "=====LOGCAT TAIL"
    grep -vE "chatty|netd|wifi|Wifi|bluetooth|Bluetooth|audio|Audio" /tmp/logcat.txt | tail -150
    adb emu kill >/dev/null 2>&1
    exit 0
  fi
}

# Let the freshly booted system settle (the launcher was still starting when the first run began), and close any
# "isn't responding" dialog it left behind.
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done
sleep 45
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
# Root first: it restarts adbd, which would cut a logcat stream started before it.
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
adb logcat -c
(adb logcat -v brief > /tmp/logcat.txt 2>&1 &)

adb install -r -g "$APK"
# Do Not Disturb: a heads-up notification (the app's own "update available", for one) lands on top of a shot or catches a swipe.
adb shell cmd notification set_dnd priority >/dev/null 2>&1 || true
adb shell wm size

# Brings the app back to the front if anything (a stray gesture, the system) sent it away.
front() {
  # mCurrentFocus names the window in front on every recent release (mResumedActivity is gone from Android 14's dumpsys).
  if ! adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp" | grep -q "$PKG"; then
    echo "app not in front before $1: relaunching"
    launch 15
  fi
}

# Swipes between cars across the car card at the top, well inside the screen: a swipe from near the edge is the system's back
# gesture, and one lower down can land on a slider, which takes it. Slow (2.5 s): the emulator draws a frame every few seconds, and
# a quick swipe ends before it has seen enough of the drag to move the pager.
next_car() { adb shell input swipe 900 600 180 600 2500; sleep 6; }
prev_car() { adb shell input swipe 180 600 900 600 2500; sleep 6; }
scroll_down() { adb shell input swipe 540 1800 540 700 1800; sleep 4; }
scroll_up() { adb shell input swipe 540 700 540 1800 1800; sleep 4; }

# A commit tagged [screens:map] (or [screens:map,widget]) photographs only those groups, for a quick look at one area; plain [screens]
# photographs everything. Groups: garage, map, settings, light, widget, tablet, landscape, bigtext, signin.
ONLY=$(printf '%s' "${SHOTS_MSG:-}" | grep -o '\[screens:[a-z,]*\]' | head -1 | sed -E 's/\[screens:([a-z,]*)\]/\1/' | tr ',' ' ')
echo "groups: ${ONLY:-all}"
want() { [ -z "$ONLY" ] || [[ " $ONLY " == *" $1 "* ]]; }

fixture full
fixture dark
launch 25
# A newer build on offer, so the update card and its amber dot are always in the shots.
fixture offerupdate; sleep 3
shot 01-garage-dark
# The same garage with every backdrop blur off, to compare: over the aurora's soft gradients a card's blur may change little it can see.
fixture noblur; sleep 4
shot 01z-garage-dark-noblur
fixture blur; sleep 2
# What a phone that cannot keep 60 Hz gets: the frame governor sets blur and ambient motion aside (see AdaptiveFrameRate).
fixture struggle; sleep 4
shot 01x-garage-dark-struggling
fixture nostruggle; sleep 2
fixture blur; sleep 3
# Overdraw: how many times each pixel is painted per frame (none, blue 1x, green 2x, pink 3x, red 4x+ over the first). Fill rate is
# what a cheap phone's GPU runs out of, so large pink or red areas are layers worth removing. The poke makes the app re-read it.
adb shell setprop debug.hwui.overdraw show; adb shell service call activity 1599295570 >/dev/null 2>&1; sleep 3
shot 01y-garage-dark-overdraw
front scrolled; scroll_down; sleep 2
shot 01y-garage-dark-overdraw-scrolled
# The same with blur off, then every effect off: what disappears is what the blur's layers (or the effects) add.
fixture noblur; sleep 3
shot 01y-garage-dark-overdraw-noblur
fixture nofx; sleep 3
shot 01y-garage-dark-overdraw-nofx
fixture allon; sleep 2
scroll_up
adb shell setprop debug.hwui.overdraw false; adb shell service call activity 1599295570 >/dev/null 2>&1; sleep 3
anr_stack
labels

if want garage; then
front scrolled; scroll_down
shot 02-garage-dark-scrolled
scroll_up
# Which views are drawn through an alpha layer (an offscreen pass each) while the page scrolls: the render thread's own markers, by
# size and count, with everything on and then with each suspect switched off, so a layer that disappears names its owner.
savelayers() {
  echo "=====SAVELAYERS $1"
  ( adb shell atrace -t 6 -b 8192 gfx view > "/tmp/atrace-$1.txt" 2>/dev/null ) &
  local tp=$!
  sleep 1
  scroll_down; scroll_up
  wait $tp
  grep -o "alpha caused saveLayer [0-9]*x[0-9]*" "/tmp/atrace-$1.txt" | sort | uniq -c | sort -rn | head -12
  # Every other offscreen kind the render thread names (render effects, layer updates, clip layers), by name with sizes folded.
  grep -o "tracing_mark_write: B|[0-9]*|[A-Za-z ]*\(saveLayer\|Layer\|RenderEffect\|offscreen\)[A-Za-z ]*" "/tmp/atrace-$1.txt" \
    | sed 's/.*|//' | grep -v "alpha caused" | sort | uniq -c | sort -rn | head -10
  echo "frames: $(grep -c 'DrawFrames' "/tmp/atrace-$1.txt")"
}
# The same census over two swipes to the next car and back.
swipelayers() {
  echo "=====SAVELAYERS swipe-$1"
  ( adb shell atrace -t 8 -b 8192 gfx view > "/tmp/atrace-swipe-$1.txt" 2>/dev/null ) &
  local tp=$!
  sleep 1
  next_car; prev_car
  wait $tp
  grep -o "alpha caused saveLayer [0-9]*x[0-9]*" "/tmp/atrace-swipe-$1.txt" | sort | uniq -c | sort -rn | head -10
  grep -o "tracing_mark_write: B|[0-9]*|[A-Za-z ]*\(saveLayer\|Layer\|RenderEffect\|offscreen\)[A-Za-z ]*" "/tmp/atrace-swipe-$1.txt" \
    | sed 's/.*|//' | grep -v "alpha caused" | sort | uniq -c | sort -rn | head -10
  echo "frames: $(grep -c 'DrawFrames' "/tmp/atrace-swipe-$1.txt")"
}
savelayers allon
fixture noblur; sleep 2; savelayers noblur; fixture blur; sleep 2
fixture nofx; sleep 2; savelayers nofx; fixture allon; sleep 2
swipelayers allon
# At rest: how many frames the app draws in five seconds with nothing touched, scrolled to where a tall card sits at the bottom edge.
# Close to none is right; a steady stream means something asks for frames by itself.
idleframes() {
  echo "=====IDLE $1"
  sleep 3
  adb shell atrace -t 5 -b 4096 gfx view > "/tmp/atrace-idle-$1.txt" 2>/dev/null
  echo "frames at rest in 5 s: $(grep -c 'DrawFrames' "/tmp/atrace-idle-$1.txt")"
}
idleframes top
scroll_down; idleframes lower
scroll_up

front second-car; next_car
shot 03-second-car-dark
prev_car

front climate; scroll_down; scroll_down; scroll_down
labels
shot 04-garage-dark-lower
scroll_down
shot 04b-garage-dark-lowest
tap_node '^Climate$'; sleep 4
shot 05-climate-open-dark
adb shell input keyevent KEYCODE_BACK; sleep 2
# The seat sliders, which the captures cannot reach inside the Climate card: before cooling is added (with its button), then after,
# then a cooling seat's slider dragged on screen to the heat end (the button's own tap is shot too).
launch 15
fixture seats; sleep 3
shot 05s-seats-heat-only-dark
adb shell input tap 540 1200; sleep 2
fixture seatscool; sleep 3
shot 05t-seats-cooling-dark
fixture light; sleep 4
shot 05u-seats-cooling-light
fixture dark; sleep 3
fixture noseats; sleep 2

fi

if want map; then
front map; launch 20
# The Location card is under Car info, near the bottom of the garage.
fixture showmap; sleep 8
shot 06b-location-card
labels
labels
shot 06a-garage-dark-bottom
# Back to the Location card, for the map to grow out of.
fixture showmap; sleep 3
shot 06c-before-open
# The map's open and close, recorded and cut into frames: at the emulator's speed each motion takes seconds, so the frames show its
# whole path rather than one moment.
adb shell settings put global animator_duration_scale 10
adb shell "screenrecord --time-limit 40 /sdcard/map.mp4" &
rec=$!
sleep 2
adb shell am broadcast -n $PKG/$APP.DebugFixturesReceiver --es cmd openmap >/dev/null; sleep 4
# Early, while the (10x slowed) opening runs: whether tiles are already drawn, not only once the map has settled.
shot 06e-map-opening
sleep 12
shot 06-map-dark
adb shell input keyevent KEYCODE_BACK; sleep 1
shot 06f-map-closing
sleep 19
wait $rec
adb shell settings put global animator_duration_scale 1
adb pull /sdcard/map.mp4 /tmp/map.mp4 >/dev/null 2>&1
if [ -s /tmp/map.mp4 ]; then
  # Only the frames where the picture changed, so the motion itself is caught rather than the still screen either side of it.
  ffmpeg -loglevel error -i /tmp/map.mp4 -vf "select='gt(scene,0.004)',scale=360:-1" -vsync vfr -frames:v 36 /tmp/mapframe_%02d.jpg
  for f in /tmp/mapframe_*.jpg; do
    n=$(basename "$f" .jpg)
    echo "=====SHOT motion-$n BEGIN"; base64 -w 0 "$f"; echo; echo "=====SHOT motion-$n END"
  done
fi

# The open map under a finger, at normal speed: a pan, a double-tap zoom and a fling, each followed by a shot, so tiles that fail
# to keep up or markers that drift show.
fixture showmap; sleep 3
fixture openmap; sleep 8
adb shell input swipe 540 1500 300 1100 600; sleep 4
shot 06g-map-panned
adb shell input tap 540 1300; adb shell input tap 540 1300; sleep 5
shot 06h-map-zoomed
adb shell input swipe 700 1600 300 900 120; sleep 6
shot 06i-map-flung
# Later: a square still in its loading colour now is a tile that never came, not one on its way.
sleep 12; shot 06i2-map-flung-later
adb shell input keyevent KEYCODE_BACK; sleep 4
shot 06j-map-closed-after
# Another car picked on the open map (a tap on its icon): the map glides to it, and closing lands on that car's page at the same
# place on it as the page the map opened from.
front switch
fixture showmap; sleep 3
shot 06k-before-switch
fixture openmap; sleep 8
adb shell input tap 652 594; sleep 8
shot 06l-map-switched-car
adb shell input keyevent KEYCODE_BACK; sleep 6
shot 06m-closed-on-other-car
# Closed by dragging the bar down, as raw touch events (a plain swipe reads as a tap on the bar on this emulator): the map follows the
# finger and lands back in its card.
fixture openmap; sleep 8
adb shell input motionevent DOWN 540 440
for y in 520 640 780 940 1120 1320 1520 1720 1900; do adb shell input motionevent MOVE 540 $y; done
adb shell input motionevent UP 540 1900; sleep 8
shot 06o-closed-by-drag
# The bar swiped sideways to the other car (raw touch events, as above): the bar and the map move to it together.
fixture openmap; sleep 8
adb shell input motionevent DOWN 900 440
for x in 820 700 560 420 280 160; do adb shell input motionevent MOVE $x 440; done
adb shell input motionevent UP 160 440; sleep 8
shot 06p-bar-swiped
sleep 10; shot 06q-bar-swiped-later
adb shell input keyevent KEYCODE_BACK; sleep 6
# Two switches in quick succession, to the other car and straight back, then closed: the garage must land on the car the bar ended on
# (the one it opened from), not the one in between. The pager settling late on the in-between car used to win.
shot 06r-before-double-switch
fixture openmap; sleep 8
for pass in 1 2; do
  if [ $pass = 1 ]; then xs="820 700 560 420 280 160"; x0=900; else xs="260 380 520 660 800 920"; x0=180; fi
  adb shell input motionevent DOWN $x0 440
  for x in $xs; do adb shell input motionevent MOVE $x 440; done
  adb shell input motionevent UP ${xs##* } 440; sleep 1
done
sleep 6
shot 06s-double-switched
adb shell input keyevent KEYCODE_BACK; sleep 8
shot 06t-closed-after-double-switch
fi

if want settings; then
# Settings is a page of the car pager, after the last car: two swipes on from the first (the pager does not wrap back to it).
front settings; launch 20
next_car; next_car
shot 07-settings-dark
scroll_down
shot 08-settings-dark-scrolled

fi

if want light; then
# The light theme.
fixture light
launch 25
shot 09-garage-light
front light-second; next_car
shot 10-second-car-light
prev_car
# The map in the light theme: its own tile colours and loading colour, never seen in the dark shots.
fixture showmap; sleep 6
shot 10b-location-card-light
fixture openmap; sleep 10
shot 10c-map-light
adb shell input keyevent KEYCODE_BACK; sleep 4

fi

if want widget; then
# The widget, as its settings screen previews it (a made-up widget id: the screen shows the default options for it).
fixture dark
launch 20
adb shell am start -n $PKG/$APP.widget.BlooWidgetConfigActivity --ei appWidgetId 4242 >/dev/null; sleep 12
shot 13-widget-settings
# Every preview size, not only the default: the segmented row's four chips, on the 1080px-wide screen.
adb shell input tap 146 532; sleep 3; shot 13a-widget-small
adb shell input tap 710 532; sleep 3; shot 13b-widget-wide
adb shell input tap 930 532; sleep 3; shot 13c-widget-large
adb shell input tap 428 532; sleep 3
scroll_down
shot 14-widget-settings-scrolled
adb shell input keyevent KEYCODE_BACK; sleep 2
# The strip widget's settings (a debug flag stands in for a strip placed on the home screen).
adb shell am start -n $PKG/$APP.widget.BlooWidgetConfigActivity --ei appWidgetId 4243 --ez debug_strip true >/dev/null; sleep 12
shot 14b-strip-settings
scroll_down
shot 14c-strip-settings-scrolled
adb shell input keyevent KEYCODE_BACK; sleep 2

fi

if want tablet; then
# Two columns on a tablet-sized screen (800dp across): a car opening to full screen and back, recorded and cut into frames, to check it
# grows and shrinks without squashing (its blocks are half the screen at both ends, and should stay so all the way).
adb shell wm size 1600x2560
adb shell wm density 320
# Ten times slower motion (Compose follows the system animator scale), so the emulator's few frames a second land inside the motion.
adb shell settings put global animator_duration_scale 10
fixture dark
launch 25
shot 11-tablet-two-cars
adb shell "screenrecord --time-limit 50 /sdcard/cols.mp4" &
rec=$!
sleep 2
adb shell am broadcast -n $PKG/$APP.DebugFixturesReceiver --es cmd fullscreen >/dev/null; sleep 18
shot 12-tablet-full-screen
adb shell am broadcast -n $PKG/$APP.DebugFixturesReceiver --es cmd fullscreen >/dev/null; sleep 18
wait $rec
adb pull /sdcard/cols.mp4 /tmp/cols.mp4 >/dev/null 2>&1
if [ -s /tmp/cols.mp4 ]; then
  ffmpeg -loglevel error -i /tmp/cols.mp4 -vf "select='gt(scene,0.004)',scale=400:-1" -vsync vfr -frames:v 36 /tmp/colframe_%02d.jpg
  for f in /tmp/colframe_*.jpg; do
    n=$(basename "$f" .jpg)
    echo "=====SHOT motion-$n BEGIN"; base64 -w 0 "$f"; echo; echo "=====SHOT motion-$n END"
  done
fi
adb shell wm size reset; adb shell wm density reset
adb shell settings put global animator_duration_scale 1

fi

# Landscape on the phone: turned sideways, where a phone layout runs short of height.
if want landscape; then
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
fixture dark
launch 25
shot 17-landscape-garage
fixture openmap; sleep 10
shot 17b-landscape-map
adb shell input keyevent KEYCODE_BACK; sleep 4
adb shell settings put system user_rotation 0; sleep 4
# Turned with the map open: the map stays open and fills the new shape, in both directions.
fixture showmap; sleep 4
fixture openmap; sleep 8
adb shell settings put system user_rotation 1; sleep 8
shot 17c-map-turned-sideways
adb shell settings put system user_rotation 0; sleep 8
shot 17d-map-turned-back
adb shell input keyevent KEYCODE_BACK; sleep 4
fi

# Large text (font scale 1.3), as many people set it: where labels get cut off and rows run into each other.
if want bigtext; then
adb shell settings put system font_scale 1.3
fixture dark
launch 25
shot 16-bigtext-garage
scroll_down
shot 16b-bigtext-garage-scrolled
next_car; next_car
shot 16c-bigtext-settings
adb shell settings put system font_scale 1.0
fi

# Signed out: what a new install opens on (onboarding, then sign-in), where every region's sign-in starts. Last, as it leaves the
# sample garage off.
if want signin; then
# Upright again, whatever an earlier group left: the landscape group turns the screen.
adb shell settings put system user_rotation 0; sleep 3
fixture off
launch 20
shot 15-signed-out
# Europe, Kia: the sign-in most of the support questions have been about.
tap_node '^Europe$' 889 752; sleep 3
tap_node '^Kia$' 889 911; sleep 3
shot 15b-signin-europe-kia
fi

echo "=====APP MAP LOG"
grep "BlooApp" /tmp/logcat.txt | grep -E "Map|Debug|SHOT" | tail -80
echo "=====CRASHES"
adb logcat -d -b crash | tail -60
echo "=====PERF LOG"
# The first launch's start-up trace whole (its early marks are the ones that matter), then the frame lines.
grep "BlooStartup" /tmp/logcat.txt | head -160
grep -E "BlooPerf|Choreographer" /tmp/logcat.txt | tail -40
adb emu kill >/dev/null 2>&1
exit 0
