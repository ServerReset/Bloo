#!/usr/bin/env bash
# Release smoke test, on an emulator: build the R8-minified release APK, sign it with the debug key
# (the release build is unsigned here), install it, launch it and check it stays up - then that a
# deep link routes into the running app. The debug battery never runs a release artifact, so an
# R8-only breakage (a stripped Glance or reflection class) would only ever show up here.
#
# Needs an UNLOCKED emulator/device, chosen with ANDROID_SERIAL when several are attached. Set
# WEAR_SERIAL too to smoke the watch companion on that (unlocked) wear device:
#   ANDROID_SERIAL=emulator-5558 WEAR_SERIAL=emulator-5564 .github/release-smoke.sh
set -u
APP=com.bloo.bluelink
APK=app/build/outputs/apk/sideload/release/Bloo.apk
OUT=/tmp/bloo-release-smoke.apk
ADB="adb ${ANDROID_SERIAL:+-s $ANDROID_SERIAL}"

fail() { echo "RESULT: FAIL - $1"; exit 1; }

echo "Building the release APK"
./gradlew :app:assembleSideloadRelease --console=plain -q || fail "release build"
[ -f "$APK" ] || fail "no release APK at $APK"

BT=$(ls "$HOME/Android/Sdk/build-tools" | sort -V | tail -1)
export PATH="$HOME/Android/Sdk/platform-tools:$HOME/Android/Sdk/build-tools/$BT:$PATH"
KS=$HOME/.android/debug.keystore
[ -f "$KS" ] || fail "no debug keystore to sign the release with"
rm -f /tmp/bloo-release-aligned.apk "$OUT"
zipalign -p 4 "$APK" /tmp/bloo-release-aligned.apk || fail "zipalign"
apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out "$OUT" /tmp/bloo-release-aligned.apk || fail "sign"

$ADB install -r "$OUT" >/dev/null 2>&1 || fail "install"
$ADB shell am force-stop "$APP"
$ADB logcat -c
$ADB shell am start -n "$APP/$APP.MainActivity" >/dev/null 2>&1 || fail "launch"
sleep 10

# The record block runs ~35 lines; the FIRST nowVisible in it belongs to the top activity.
top=$($ADB shell dumpsys activity activities | grep -A40 topResumedActivity | head -41)
echo "$top" | grep -q "$APP/.*MainActivity" || fail "not on top after launch"
# On top is not the same as drawn: a forever splash would also be on top.
vis=$(echo "$top" | grep -m1 nowVisible)
echo "$vis" | grep -q "nowVisible=true" || fail "the app never drew its first frame: $vis"

# A deep link must route into the running app, not open a second activity.
$ADB shell am start -a android.intent.action.VIEW -d "bloo://settings" "$APP" >/dev/null 2>&1
sleep 4
top=$($ADB shell dumpsys activity activities | grep topResumedActivity | head -1)
echo "$top" | grep -q "$APP/.*MainActivity" || fail "the deep link left the app: $top"

crash=$($ADB logcat -d | grep -A2 "FATAL EXCEPTION" | grep -c "Process: $APP")
[ "$crash" = "0" ] || fail "a crash in the release run"

# The widget is the most reflective surface (Glance builds its views by composition): pin it and
# check the launcher really holds a NEW instance afterwards.
count_widgets() {
  $ADB shell dumpsys appwidget | grep -c "provider=ProviderId{.*$APP/com.bloo.bluelink.widget.BlooWidgetReceiver"
}
before=$(count_widgets)
$ADB shell am start -n "$APP/$APP.MainActivity" --es bloo_pin widget >/dev/null 2>&1
sleep 5
$ADB shell uiautomator dump /sdcard/bloo-pin.xml >/dev/null 2>&1
BOUNDS=$($ADB shell cat /sdcard/bloo-pin.xml | tr ">" "\n" | grep "Add to home screen" | grep -o "bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" | grep -o "[0-9]*" | tr "\n" " ")
[ -n "$BOUNDS" ] || fail "no widget pin dialog (is the device unlocked?)"
set -- $BOUNDS
$ADB shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
sleep 5
after=$(count_widgets)
[ "$after" -gt "$before" ] || fail "the widget was not placed ($before -> $after)"

# The watch companion, when a wear device is given.
if [ -n "${WEAR_SERIAL:-}" ]; then
  WADB="adb -s $WEAR_SERIAL"
  echo "Building the wear release APK"
  ./gradlew :wear:assembleSideloadRelease --console=plain -q || fail "wear release build"
  WAPK=$(ls wear/build/outputs/apk/sideload/release/*.apk | head -1)
  [ -f "$WAPK" ] || fail "no wear release APK"
  rm -f /tmp/bloo-wear-aligned.apk /tmp/bloo-wear-signed.apk
  zipalign -p 4 "$WAPK" /tmp/bloo-wear-aligned.apk || fail "wear zipalign"
  apksigner sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out /tmp/bloo-wear-signed.apk /tmp/bloo-wear-aligned.apk || fail "wear sign"
  $WADB uninstall $APP >/dev/null 2>&1
  $WADB install /tmp/bloo-wear-signed.apk >/dev/null 2>&1 || fail "wear install"
  # The first-launch dialog would sit on top of the app and hide it.
  $WADB shell pm grant $APP android.permission.POST_NOTIFICATIONS >/dev/null 2>&1
  $WADB logcat -c
  $WADB shell am start -n "$APP/$APP.wear.WearMainActivity" >/dev/null 2>&1 || fail "wear launch"
  sleep 10
  wtop=$($WADB shell dumpsys activity activities | grep -A40 topResumedActivity | head -41)
  echo "$wtop" | grep -q "$APP/.*WearMainActivity" || fail "the watch did not show the app"
  wvis=$(echo "$wtop" | grep -m1 nowVisible)
  echo "$wvis" | grep -q "nowVisible=true" || fail "the watch app never drew its first frame: $wvis"
  wcrash=$($WADB logcat -d | grep -A2 "FATAL EXCEPTION" | grep -c "Process: $APP")
  [ "$wcrash" = "0" ] || fail "a crash in the wear release run"
fi

echo "RESULT: PASS - the release build launches, stays up, routes a deep link and places its widget${WEAR_SERIAL:+; the wear release launches too}."
