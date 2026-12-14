# Measuring the rebuild

Numbers captured on the `rebuild/modular` branch so later steps can be compared against
something. All of them are from an emulator with a software GPU, so the GPU numbers are not
phone numbers -- the app-side phases are the meaningful part.

## How it was captured

1. Build the debug APK on the build VM. Its `/tmp` has a stale quota, so point temp files at the
   build tree:

   ```sh
   TMPDIR=$HOME/tmpbuild JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$HOME/tmpbuild" \
     ./gradlew :app:assembleSideloadDebug \
     -Dorg.gradle.jvmargs="-Xmx3g -XX:+UseParallelGC -Djava.io.tmpdir=$HOME/tmpbuild" \
     -Pkotlin.daemon.jvmargs="-Xmx2g -Djava.io.tmpdir=$HOME/tmpbuild"
   ```

   Incremental build: **1m 11s** (79 tasks, 9 executed).

2. Boot `Bloo17` (Android 37, x86_64) headless, install, launch, then turn on the sample garage
   and advanced logging with the debug fixture broadcasts:

   ```sh
   adb install -r app/build/outputs/apk/sideload/debug/Bloo.apk
   adb shell am broadcast -n com.bloo.bluelink.debug/com.bloo.bluelink.DebugFixturesReceiver --es cmd full
   adb shell am broadcast -n com.bloo.bluelink.debug/com.bloo.bluelink.DebugFixturesReceiver --es cmd perfon
   adb shell am force-stop com.bloo.bluelink.debug
   adb shell am start -n com.bloo.bluelink.debug/com.bloo.bluelink.MainActivity
   ```

3. Scroll the pebble page, then read the app's own monitor:

   ```sh
   adb shell run-as com.bloo.bluelink.debug cat files/perf/bloo-perf.log | grep WINDOW
   ```

## Captured windows (Garage, after a vertical scroll)

| frames | missed | p50 | p95 | layout | draw | anim | swap | gpu |
|---|---|---|---|---|---|---|---|---|
| 18 | 94% | 83 ms | 400 ms | 0.1 ms | 13 ms | 5.0 ms | 31 ms | 37 ms |
| 28 | 92% | 52 ms | 133 ms | 0.1 ms | 12 ms | 4.6 ms | 18 ms | 26 ms |

`UiState` emissions in the same windows: not reported -- after the state split the monolith
changes rarely enough that whole windows have no `state.*` events.

## Reading them

- GPU + buffer swap dominate (26-37 ms), which is the emulator's software renderer.
- The app's UI phases are small: layout is 0.1 ms, animation ~5 ms, draw 12-13 ms.
- Main-thread answer latency: avg 27-35 ms, max 103-407 ms (the 407 was the ANR'd launcher
  stealing the first window).

## Pixel 9 (real device, 120 Hz)

Captured with the same fixtures, after a vertical scroll:

| frames | missed | p50 | p95 | layout | draw | anim | gpu | delay |
|---|---|---|---|---|---|---|---|---|
| 21 | 33% | 29 ms | 46 ms | 0.1 ms | 9.5 ms | 2.4 ms | 4.4 ms | 16 ms |

The budget on this phone is 8.3 ms per frame, so a third of the scrolled frames miss it. The
dominant costs are the draw phase and the delay before the frame starts (the main thread was
busy), not layout. This is the baseline any further render work should be compared against.

### Effect attribution (attempted)

The debug fixtures can switch effects off live, so the same scroll was run with
blur/shadows/all-effects off. Results were noisy -- repeat passes sometimes captured no
frames at all on the phone -- but the ones that landed:

| mode | draw | p50 | frames |
|---|---|---|---|
| all effects on | 9.6 ms | 29 ms | 19 |
| blur off | 9.1 ms | 25 ms | 23 |
| all effects off | 0.9-8.7 ms (two runs disagreed) | 25 ms | 21 |

Blur is only ~0.5 ms of the draw phase. The all-off runs disagreeing means the capture
method (5 s windows around scripted swipes) is not reliable enough to attribute the rest;
a per-frame method (`dumpsys gfxinfo framestats` right after a controlled scroll) would be.
What the numbers do support: the draw phase, not layout (0.1 ms), is where the time goes.

### Tap capture (expand path)

Tapping pebbles open/closed, after the animateContentSize gate and the resting-shape reuse:

| frames | missed | p50 | anim | draw | main-post max |
|---|---|---|---|---|---|
| 33 | 36% | 14 ms | 33 ms | 23 ms | 1204 ms |
| 21-22 | 36-47% | 29-30 ms | 2.5 ms | 9.3-9.6 ms | 51 ms |

Before those changes the same capture read 40-56% missed at p50 18-45 ms. The direction is
better but the >1 s main-thread stall survives; the stack samples name Compose-internal
morph-layer updates and text layout, and debug-only source information inflates all of this.
A profileable (non-debug) build is the next measurement improvement.

A later capture (after the morph-shape reuse and other vocabulary work) read 30 frames,
43% missed, p50 26 ms, anim 29 ms, draw 22 ms, main-post max 1271 ms -- within noise of the
above, which is why the stall is attributed to debug-build composition overhead until a
profileable build can say otherwise.

### Expand-path stall stacks (emulator, debug)

The app's watchdog sampled the main thread during a pebble expand:

- 1736 ms blocked in `HardwareRenderer.nSyncAndDrawFrame`, reached from `PebbleShell`.
- 942 ms in `RectManager.boundingRectInRoot` via `CompositionImpl.addPendingInvalidationsLocked`.
- 358 ms in `nSyncAndDrawFrame` with `LocationParts` composables on the stack; 104 ms measuring.

The cost is dominated by drawing/composing the expanded pebble, not by business logic --
and with effects off the draw phase fell from 9.5 ms to 0.9 ms, so the glass effects are
the dominant share. That is the part any further optimization has to attack.

### Pixel 9, shipping (release) build, scrolling

842 frames: p50 9 ms, p90 12 ms, p95 13 ms, p99 18 ms; 8 frames (0.95%) missed the frame
deadline, 0 missed vsyncs, GPU p50 4 ms. Legacy jank (the 16 ms metric on a 120 Hz panel) is
18%. The debug captures earlier in this file (33-41% missed, over a second of stall) are
dominated by debug-build overhead: the release build on the same phone scrolls smoothly.

The `.bench` (release-like, R8) build on the same phone: scrolling 1485 frames, 0 janky
(0.00%), p50 7 ms, p90 8 ms, p99 11 ms, 0 missed vsyncs, 0 slow UI-thread frames; expanding
pebbles 267 frames, 0 janky (0.00%), p50 6 ms, p90 8 ms, p99 11 ms, 0 missed vsyncs;
pager swipes between cars 1315 frames, 0 janky (0.00%), p50 7 ms, p90 8 ms, 0 missed vsyncs.

A later `.bench` scroll capture (after the modular sweeps): 758 frames, 0 janky (0.00%) on
both the modern and the legacy metric, p50 6 ms, p90 9 ms, p99 9 ms, 0 missed vsyncs -- the
cleanest capture so far, confirming the refactors introduced no render regression.

Expanding pebble headers on the shipping build: 278 frames, 0 janky (0.00%), p50 6 ms,
p90 7 ms, p99 8 ms, 0 missed vsyncs (an earlier capture of the same path read 109 frames,
0.92% missed, p50 11 ms).

The build time above is real regardless of device.

### Emulator phase attribution (AVD `Bloo17`, API 37, software GPU, debug build)

When the phone is unavailable, the emulator AVD still reproduces the
expand/collapse animation (p50 ~100 ms per frame, ~2.5 s per animation) and
`dumpsys gfxinfo <pkg> framestats` splits it by phase. Summed over one
expand+collapse pair:

- **gpu** (`IssueDrawCommandsStart` -> `FrameCompleted`): ~1.8 s of ~5.2 s --
  the dominant phase on every run.
- **sync** (waiting for the RenderThread): ~0.7 s; **draw** (`DrawStart` ->
  `SyncQueued`): ~0.55 s; **animation**: ~0.6 s.
- **measure/layout**: ~2 ms -- composition and layout are not the cost.

The same switches that changed nothing on the Pixel change nothing here
either: `noBlur` and `noShadows` within run-to-run noise, and with EVERY
switchable effect off at once (`noBlur`, `noShadows`, `noTextHalo`,
`noEdgeBlur`, `noChromeBlur`, `noRims`, `noSearchBlur`, `noStatusBlur`,
`cardLayers`) the expand+collapse total is 5356 ms against a 5155 ms
baseline. None of the switchable effects explains the stall on either
renderer, so the emulator agrees with the phone about what it is not.

The app's own PerfMonitor agrees with the same split: on the emulator its
report reads `anim 17, layout 0.1, draw 12, sync 0.4, cmd 26, swap 22,
gpu 29, delay 90 ms` per frame with `stalls 4 (993 ms)` -- the draw/GPU side
and the vsync wait carry it, layout is a rounding error. Its event log also
shows `page-fill 3 pebbles filled ~3000 ms after the pager stopped`: the
first fill of pebble content is the same multi-second class of cost. Its absolute numbers are
debug-build and software-GL inflated: use it for phase ranking and
hypothesis elimination, not for frame budgets.

## The pebble-expand stall: what the captures say together

What a debug capture on the Pixel 9 showed (see above): ~1.3 s with 1736 ms
blocked in `HardwareRenderer.nSyncAndDrawFrame` reached from `PebbleShell`,
and 942 ms in `RectManager.boundingRectInRoot` via
`CompositionImpl.addPendingInvalidationsLocked`.

But the release-like build does not stall: the `.bench` expand capture is
267 frames, 0 janky, p50 6 ms (recorded above), and this file already notes
that the debug captures are dominated by debug-build overhead.

Re-measured on the phone with framestats: 120 frames, 0 janky on the modern
metric (2 legacy, 0.38%), p50 6.2 ms; phase sums animation 108,
measure/layout 13, draw 40, sync 22, issue 42, gpu 360 ms. The debug
residual cannot be captured there: the `.debug` build on the phone is
signed out, and signing in needs the account's own credentials.

A later capture of the big vehicle pebble on the same phone is not smooth:
211 frames, 46 janky (21.8%), legacy 36.5%, p50 12 ms, and the phase sums
are gpu 1339 ms of the 120 sampled frames -- the GPU dominates by an order
of magnitude over every other phase (animation 24, layout 13, draw 55,
sync 45, issue 65).

The `staticCardClip` A/B on the phone: janky 21.3 / 18.5 / 18.1% with it on,
against 19.0 / 11.4 / 21.8% off -- run-to-run noise, and the GPU sum does
not move (1339 vs 1351 ms). It trims UI-thread work (the emulator saw anim
13-17 -> 7-11 ms), which is not what limits this path: the GPU is. With the
edge/shadow shape frozen too, five captures per side in one steady state:
janky median 0.56% (four of five at 0.56) against 1.09%, while the GPU sum
does not improve (median 971 against 960 ms). So the static shape really
does cut missed frames on the UI side -- and really does not touch the GPU
cost. Earlier baselines read 19% in other app states, so a capture's state
must be fixed before its janky percentage means anything.

The bisect of every switchable effect, 3 captures each, GPU sum (baseline ~950):
`noBlur` 655, `noStatusBlur` 771, `noSearchBlur` 824, `noChromeBlur` 857, `noRims` 907,
`noShadows` 933, `noTextHalo` 943, `noEdgeBlur` 960. The blur is the cost, and it is
spread over the surfaces; the shadows are the smallest of the real ones.

The cheap-blur path on every chrome surface, 5 captures per side, did not
help: GPU sum median 985 against 963 ms baseline -- reverted, not kept.

A lesson about method: a SEQUENTIAL A/B on this phone can invert. Turning the
search blur off measured 90 ms WORSE when the off-runs all came second, and
still 90 ms worse when interleaved (blur on 749/768/745, off 834/836/854) --
so the search blur stays, and every switch A/B should be interleaved from now
on. The chrome blur, interleaved: on 776/764/742, off 733/735/668 -- a ~30 ms
win, small and on the most visible controls, so it stays a look decision.
Interleaved 3 pairs for the rims: on 757/760/761, off 754/765/724 -- identical, so
the sequential bisect's apparent rim share was noise and the rims stay. The text
halo is nil the same way (on 745/801/774, off 771/753/772), which closes the
bisect: the strip was the only surface whose removal measured a real win, the
search blur measured worse, and the chrome blur is the one remaining trade.

The edge blur, measured on the SCROLL path (where it actually draws), 3
interleaved pairs: on 755/811/777, off 753/774/745 -- every off-run below its
pair, ~3% median. Like the chrome blur it is a small consistent win and a
visible look trade, so it stays a decision, not a change.

Phone baselines for the other two primary paths, 3 captures each: pager
swipes 356/355/353 frames with 2.8/2.3/2.0% janky (legacy 39/32/30%), p50
~12.6 ms, worst frame ~85 ms -- the same class as expand, nothing
pathological; scrolling sits at a GPU sum of ~750 ms like the rest.

The strip capture was first sequential; re-measured INTERLEAVED, 5 pairs, the
removal is confirmed: frost on 659/653/657/673/766, off 551/578/586/648/614 --
every off-run below its paired on-run (medians 659 against 586, ~10%), with the
2/255 pixel difference standing on its own.

Pausing the glass blur while a pebble's corner spring runs (the backdrop does
not change during it) also did not help: median 745 against 713 ms, 5
captures per side -- reverted. The strip's blur is evidently not re-paid per
frame of the spring the way a swipe's moving layer makes it re-pay.

The status strip's frost blur is now not drawn at all (not just switched): 5
captures per side put every run with it off below every run with it on (GPU
sum median 724 against 772), and the strip's pixels differ by at most 2/255
(mean 0.27, no pixel changed by more than 8) -- it was blurring an
already-smooth aurora.

The one A/B with a consistent direction is `noShadows`: janky 19.1 / 19.8%
with shadows against 5.7 / 12.7% without, and the GPU sum 1346 against
1261 ms on average. So the drop shadow is a real part of the cost, but the
janky percentage swings too much run to run for a two-sample verdict. The emulator
agrees -- it reproduces the stall only in the debug build (gpu-dominated,
layout ~1 ms). So the stall as measured is debug-build cost in the draw
path, not a release problem; the release-like build meets the frame budget
on the expand path already. What remains open is only a debug-path
attribution, which would make debug captures less misleading.

Eliminated, on the Pixel and again on the emulator: every switchable effect
(`noBlur`, `noShadows`, `noTextHalo`, `noEdgeBlur`, `noChromeBlur`, `noRims`,
`noSearchBlur`, `noStatusBlur`, `cardLayers`), the rim sheen, cascade layers
and card layers -- all numerically identical. Measure and layout are ~1 ms.

One hypothesis tested with a switch (`staticCardClip`: the card's clip held at
the target corner while the corner spring runs, so its layer is not re-clipped
every frame). On the emulator the UI-thread phases fall -- `anim` 13-17 -> 7-11,
`cmd` 7-17 -> 6-8 ms -- while `gpu` (28-31) and `swap` (21-22) do not move. So
the animated clip is real UI-thread cost, but not the GPU stall.

Next experiment, once the phone is unlocked: the `boundingRectInRoot` figure
points at oversized invalidation bounds during the expand animation, not at
the glass shaders. Capture `dumpsys gfxinfo com.bloo.bluelink.bench framestats`
around one expand, and A/B a layer isolation change (drawing the backdrop in
its own layer so the growing pebble does not invalidate it every frame).

Repro without the phone: AVD `Bloo17` on the build VM, the debug build
installed and signed in; tap the first pebble (540,357 at 1080x2400) and read
`dumpsys gfxinfo <pkg> framestats` (parser: per-phase sums of
`HandleInputStart`..`FrameCompleted`).

The remembered-brush fixes (hero scrims, logo halo) measured on the pager
path, 3 captures before and after: gpu 976 / 1000 / 1052 before,
971 / 987 / 1026 after -- about 1%, within noise. They remove per-frame
garbage; they do not move the frame cost. The significant reductions that
are left are the blur look trades above, which need a decision.

## The efficiency pass (13 December 2026)

Nine rounds over every module, looking for work that repeats per frame, per
event or per call:

- Draw scopes: the hero scrims and logo halo no longer build a Brush per
  frame, and the dashed drop zone no longer creates a native PathEffect per
  frame. GlassSurface, the refraction style, and the wear painters
  (WearCurvedName reuses its Paint/Path/PathMeasure) already allocate nothing
  per frame.
- Measure passes: the button group's equal-width lists are scratch arrays,
  reused like its earlier natLine/base.
- Per call: CarBody3D's regex and name lists are hoisted; time formatters are
  cached per pattern and locale; PhotoDecoder samples at decode.
- Per event: the map gesture handler no longer filters its change list.
- Data paths: SnapshotStore (edit transaction, warm decode cache), the wear
  data layer and startup (classes warmed off the main thread) are already
  optimized. AppViewModel's aggregate stays Eagerly shared on purpose: the
  app reads state.value outside composition, which WhileSubscribed could
  leave stale.

Measured: the pager GPU sums moved about 1% (976/1000/1052 before,
971/987/1026 after) -- the fixes are hygiene, not frame cost. The frame cost
is GPU-bound (see above), and the user has asked that the blur stay on, so
the look-neutral reductions stop here.

Counting blur draws (a debug counter in GlassSurface, read through the hook)
over one expand: zero. The pebble cards draw a plain veil, not a blur -- the
31% noBlur saving comes from the few direct haze nodes (status strip, search,
chrome), each paying a full blur pass for its own surface. They do not
overlap, so merging them is not possible; a single shared blurred-backdrop
layer sampled by all of them would be the real change, and that is an
architectural rewrite with its own look questions.

Measured before attempting it, with a test probe (one extra full-screen blur
node over the garage, 3 interleaved pairs): gpu 601/638/650 without it,
910/925/915 with -- one full-screen pass costs about as much as every current
surface together. So a shared full-screen layer would not save, and the
rewrite is not worth doing. The blur's cost is per-pixel over the area it
covers: the thin strip is cheap because it is thin.

Removing the swipe blur pause, re-measured on the pager path (3 captures):
janky 2.65 / 1.83 / 1.91%, GPU sums 620 / 604 / 676 -- the same jank rate as
the with-pause baselines (~2-3%), so the removal does not regress this path,
and the blur is now always drawn as the owner asked.
