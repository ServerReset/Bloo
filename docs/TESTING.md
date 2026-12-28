# Testing

Everything runs on the build VM (see `AGENTS.md` at the hub for how work is offloaded there). The one entry point is the battery:

```sh
JAVA_HOME=/home/admins/jdk21 PATH=/home/admins/jdk21/bin:$PATH ~/bloo-battery.sh   # prints battery-exit=0 when everything passed
```

It runs the unit tests of every module, lint, and the guard scripts. A change is done when the battery is green - not when one test is.


The battery needs JDK 21 (a Robolectric test targets Android SDK 36, which refuses JDK 17); `/home/admins/jdk21` is the one on the build VM. With the default JDK 17 the `WidgetUpdatesTest` fails with "Android SDK 36 requires Java 21".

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

## Watch face matrix

`wear/src/test/java/com/bloo/bluelink/wear/WatchFaceMatrixTest.kt` checks the watch face at every round display the watch sells (192, 198, 204, 213, 225 and 240 dp), at font scales 1.0, 1.3 and 2.0, left to right and right to left, in seven states: first run, no car, one car, charging, stale, pending and failed. It runs in about 20 seconds:

```sh
./gradlew :wear:testSideloadDebugUnitTest --tests "*WatchFaceMatrixTest*"
```

It checks, without looking at the design:

- **Round edge.** No pixel past the display's edge is drawn (the root's black shows through). Nothing is allowed past the edge: the ring's band sits a hair inside it and its limit mark stops on the band.
- **Touch targets.** Every quarter's band is at least 48 dp thick at every size, and every quarter's control is at least 48 dp square (the control is `defaultMinSize(48.dp)`; the press itself is read from the quarter, see `quarterAt`).
- **Text.** Two Compose texts never overlap by more than a line box's rounding (1.5 dp), two quarter controls never overlap, and every text sits inside the round face.
- **Labels.** Every quarter with an action exposes exactly its name, and no name is blank.

The quarter names drawn along the rim are canvas text, not semantics, so they are not in this test: their spacing is fixed in `WearFacePainting.kt` (the detail line keeps a gap clear of the name), and the goldens in `wear/src/test/resources/wear-golden` cover how they look.

The geometry (band thickness, hub and gaps never a quarter, quarters stop inside the edge) is also tested without rendering, in the same file.

## Release smoke

The battery only runs debug builds, so an R8-only breakage (a stripped Glance or reflection class) would be invisible. `.github/release-smoke.sh` builds, signs (debug key), installs and runs the **release** APK on an unlocked emulator: it must come up, draw its first frame, route a deep link, and place its widget. With `WEAR_SERIAL` it also runs the watch release.

```sh
ANDROID_SERIAL=emulator-5558 WEAR_SERIAL=emulator-5564 .github/release-smoke.sh
```

## Real-account test

`.github/realtest.sh` signs in with the `BLOO_TEST_*` secrets, locks a car, restarts the emulator and counts the prompts of the restart sign-in. It needs those secrets; without them it says so and does nothing.
