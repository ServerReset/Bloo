# Testing

Everything runs on the build VM (see `AGENTS.md` at the hub for how work is offloaded there). The one entry point is the battery:

```sh
~/bloo-battery.sh          # prints battery-exit=0 when everything passed
```

It runs the unit tests of every module, lint, and the guard scripts. A change is done when the battery is green - not when one test is.

## Unit tests

Per module, JVM (Robolectric where Android is needed):

```sh
./gradlew :app:testSideloadDebugUnitTest    # the app's own tests
./gradlew :wear:testSideloadDebugUnitTest   # the watch
./gradlew :uicommon:testDebugUnitTest       # the design system
```

A single test:

```sh
./gradlew :app:testSideloadDebugUnitTest --tests "com.bloo.bluelink.data.BootGateTest"
```

`:wear` and `:app` have `play` and `sideload` flavours, so the task name carries one (`testSideloadDebugUnitTest`).

## Golden images

The widget preview harnesses draw every surface (all sizes, states, palettes, font scale, RTL, light theme, the picker and strip previews) and compare each render with a committed reference under `app/src/test/resources/widget-golden`. A difference beyond antialiasing tolerance fails the test and saves the actual render to `/tmp/golden_actual_<name>.png`.

- To judge a look by eye: the renders are also written to `/tmp/widget_content_*.png` and `/tmp/widget_preview*.png`.
- After an intentional visual change, regenerate and **review the changed PNGs** before committing:

```sh
UPDATE_GOLDENS=1 ./gradlew :app:testSideloadDebugUnitTest --tests "com.bloo.bluelink.widget.WidgetContentRenderTest" --tests "com.bloo.bluelink.widget.WidgetPreviewRenderTest"
```

## Release smoke

The battery only runs debug builds, so an R8-only breakage (a stripped Glance or reflection class) would be invisible. `.github/release-smoke.sh` builds, signs (debug key), installs and runs the **release** APK on an unlocked emulator: it must come up, draw its first frame, route a deep link, and place its widget. With `WEAR_SERIAL` it also runs the watch release.

```sh
ANDROID_SERIAL=emulator-5558 WEAR_SERIAL=emulator-5564 .github/release-smoke.sh
```

## Real-account test

`.github/realtest.sh` signs in with the `BLOO_TEST_*` secrets, locks a car, restarts the emulator and counts the prompts of the restart sign-in. It needs those secrets; without them it says so and does nothing.
