# UI components: one home, plopped down everywhere

Every reusable piece of UI lives in **`:uicommon`** (Compose components, modifier
extensions, shape/color helpers) or **`:shared`** (non-Compose data: semantic
color ints, formatters). Screens in `:app` and `:wear` compose those pieces;
they do not re-implement them. If a component is used by a second screen, it
belongs in uicommon.

## Where things live

| Class | Home |
| --- | --- |
| Pebbles & shells | `PebbleShell`, `PebbleSection`, `PebbleHeaderRow`, `SettingsCardShell`, `DsCard` |
| Buttons & clusters | `MorphButtons`/`ExpressiveButtons`, `ButtonCluster`, `ActionRow`, `ListButton`, `DialogButtons` |
| Icon buttons | `MorphIconButton` (+ `MorphControls`) — always pass a localized `description` |
| Chips & tags | `MetaChip`, `StatusChip` |
| Segmented / choice | `MorphSegmented` (+ `SegmentTrack`), `ChoicePicker`, `DsSegmented` |
| Sliders & toggles | `BlooSlider`, `MorphToggleTrack`, `SwitchTrack` |
| Text fields | `BlooTextField`, `LabeledField`, `PinField`, `RevealToggle` |
| Dialogs | `GlassAlertDialog` (glass shell over the dialog layer), `DsDialogCard`, `FullScreenDialog` |
| Search | `SearchGlassPill`, `SearchDock`, `SearchList` (+ phone orchestration in app `SearchLayer`/`SearchPill`) |
| Toasts | `ToastViews`/`ToastModel` (+ app host) |
| Pull-to-refresh | `PullRefreshDisc` (each app supplies its disc material via `surface`) |
| Rows/sections | `Rows`, `SettingRow`, `LabelValueRow`, `SectionHeading`, `GroupHeading` |
| Effects & chrome | `AppBackdrop`, `GlassSurface`/`GlassChrome`, `StatusCard`, `PhotoTile`, `RangeBar`, `FireworksOverlay`+`Fireworks` (sound), `SecretRow`, `SettingsSegmentedRow` |
| Color math | `ColorHue` (`rotateHue`/`extractHue`/`saturate`), `TempColor`, `Color.hexCode()`, `BlooColors.buttonContainer` |
| Modifier helpers | `cappedAspect`, `themedDropShadow`, `consumeAllTouches`, `settingsCardSlot`, `innerGlassPanel` |

## Tokens (one definition each)

- **Sizes/alphas:** `BlooSize`, `BlooAlpha`, `BlooShape` (radius steps) — all
  in uicommon `BlooValues.kt`. No raw dp/sp/alpha
  literals in screens.
- **Shapes:** `ExpressiveShapes` (the M3 slots) + `TinyShape`, both in
  `BlooShapes.kt`; percent pills go through `PillCornerPercent`.
- **Colors:** schemes in `BlooPalette` (uicommon `BlooValues.kt`); semantic
  ARGB ints in shared `BlooColors` (charge/heat/cool/confirm/deny/weather),
  aliased so variants share one hex (`cool = chargeBlue`, `tempMid =
  chargeGreen`, `tempHot = heat`, …). Dark primary *is* `brandAccent`.
- **Strings:** per-language records (`Strings*.kt` / `WearStrings*.kt`) behind
  `LocalBlooStrings`/`LocalWearStrings` — never a hardcoded user-visible
  literal, including TalkBack labels (pass localized templates in).

## Motion: say what is happening

`BlooMotion` (uicommon `BlooMotion.kt`) is the app's one motion language. A
caller names the role; the role picks the spring, and the form that suits the
device and the person.

| Role | When | Full form (damping / stiffness) |
| --- | --- | --- |
| `arrive` | something takes its place: pop-up, toast, search pill | 0.6 / 200 |
| `leave` | it goes, quickly, no bounce | 1 / 1500 |
| `morph` | one surface changes shape where it is | 0.82 / 200 |
| `settle` | a value lands after a touch | 0.75 / 400 |
| `follow` | keeps up with a change elsewhere: colour, glow, room | 1 / 400 |
| `makeRoom` | `follow` for a block's size: opening, closing, swapping | 1 / 400 |
| `emphasise` | a small bounce that answers a press | 0.6 / 400 |
| `appear` / `vanish` | the fades beside arriving and leaving | 180 ms / 140 ms |

```kotlin
val motion = BlooMotion.current          // in a composable
animateFloatAsState(target, motion.settle(), label = "thumb")
```

- **Pace:** a role takes a `MotionPace` (`Slow`, `Normal`, `Fast`) when a thing
  is much larger or smaller than usual. Animating pixels? Pass a `threshold`,
  or the spring keeps running long after the eye sees it stop.
- **Origin rule:** things grow from where they came from and go back there:
  `growIn(origin)` with `shrinkOut(origin)`, `expandIn(edge)` with
  `expandOut(edge)`, always with the same origin in both.
- **Stagger rule:** rows of one surface share its clock (`reveal`, through
  `StaggeredRevealColumn` and `cascadeItem`), so they leave before it closes.
  Separate items wait `staggerDelay(index)`, which stops growing after six.
- **Forms** (`MotionForm`): `Plain` (battery saver, a hot phone) makes the same
  change on one 140 ms tween. `Still` (less motion asked for) moves nothing;
  only colour and opacity ease. It outranks `Plain`. Callers do not check
  `LocalReduceMotion` themselves unless a loop has to stop.
- **Ready-made first:** `ExpandVisibility`, `PopVisible`, `AnimatedSwap`,
  `EnterOnce`, `rememberPop` + `popGraphics`, `rememberPopClock` + `popIn`.
- **Aliases** for callers not moved yet; do not use them in new code:
  `bounceSpring`/`lowPowerBounce` (arrive), `calmSpring`/`lowPowerCalm`
  (follow), `softSpring`/`lowPowerSoft` (morph), `lowPowerAwareSpring` (own
  spring), `expandEnterSized`/`expandExitSized` (`expandIn`/`expandOut`). The
  three `*Spring` names without a `lowPower` prefix always use the full form.
- One-off effects (fireworks, the logo's breath, the refresh spin) keep their
  own `Motion*` timings in `BlooValues.kt`.

## What deliberately stays local

- **Feature screens/sections** bound to app models (`Vehicle`, `AppViewModel`,
  `SettingsStore`, …): garage pebbles' bodies, climate panels, settings cards
  (the app-side `DsCard` is a documented adapter over the shared one).
- **Wear vocabulary** (`WatchVocabulary`, wear switches/backdrop/face parts):
  round-screen adaptations of the shared pieces, not copies of phone chrome.
- **Glance widgets** (`app/widget`): platform-bound (Glance/AppWidget), using
  the same localized strings and tokens.
- **Private file helpers** composed entirely of shared parts.

## Guards

CI's tests job runs `tools/check-*.py` (comment nesting, control chars,
moved/lost imports, new symbols, visibility leaks) plus the unit suites;
`BlooValuesTest` pins token relationships. New generic chrome found in a
screen should be hoisted to uicommon (public, ploppable) rather than copied.
