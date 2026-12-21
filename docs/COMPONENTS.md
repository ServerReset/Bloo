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

- **Sizes/alphas/motion:** `BlooSize`, `BlooAlpha`, `BlooShape` (radius steps),
  motion constants — all in uicommon `BlooValues.kt`. No raw dp/sp/alpha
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
