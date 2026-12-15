# uicommon -- the shared UI layer

This module is the app's design substrate: everything the phone and the watch draw with, with no
dependency on `:app`.

## Layers

1. **Values** -- `BlooValues.kt` and `GlassStops.kt`. Every tunable lives here, reached through
   one object per domain: `BlooGlass` (phone glass, `Watch`, `Refraction`, rim sheen, status tint,
   `Shadow`), `BlooShape`, `BlooSize`, `IconSize`, `BlooAlpha`, `BlooPalette`, `GlassStops`.
   A component reads a value; it does not invent a literal.
2. **Primitives** -- text (`TextHelpers.kt`, `TextRoles.kt`), rows and toggles (`Rows.kt`),
   fields (`BlooTextField.kt`), settings panels (`SettingsPrimitives.kt`), dividers, sliders,
   the morph button core, the pebble title, chevrons, motion (`UiMotion.kt`, `PopMotion.kt`),
   the glass rim, readable content (`ReadableContent.kt`: WCAG luminance/contrast, backdrop
   bands, `readableOn`/`legible`), scroll effects, map geometry and chrome, docks, anchors,
   clipboard, tilt.
3. **Decoration** -- `Modifier` extensions (`cascadeItem`, `glassEdgeFocus`, `popIn`, ...).

## The boundary with :app

`:app` adds what needs the application itself: the `AppViewModel`, the settings DataStore
wiring, the pebble registry and screens, and the design vocabulary (`design/Ds.kt`) that names
the standard components for screens to declare.

The shells are here too (`PebbleShell`, `PebbleHeaderRow`, the header action cluster). They
were decoupled the same way as `AccessibilitySuite` and `AiText`: plain values and callbacks
instead of `AppViewModel` (`onToggle`, `glassBackdrop`, `traceExpand`). What stays in `:app`
is the composition around them -- the `Pebble()` wrapper that supplies those hooks, the
screens, and the view model.

## Rules this module keeps

- No dependency on `:app` (the build enforces it).
- A new value goes in the values object of its domain, never inline in a component.
- A component that both phone and watch use belongs here, not copied into each.

## Where the Compose stability configuration lives

Only `:app` sets `composeCompiler { stabilityConfigurationFiles }`
(see the note in its build file). `:wear` and `:uicommon` apply the
Compose compiler but no composable there takes a `:shared` type directly,
so the configuration changes nothing for them -- measured: with the
configuration added to `:wear`, its skippable-composable count was the
same (110 of 151).

On `:app` the compiler's classes report shows every unstable class is an
Activity, Service, Receiver or a mutable state holder (the perf counters,
the 3D renderers, the lock state machine) -- none of them is honestly
immutable, so none is marked stable: the skippability that remains comes
from the `:shared` data package list.

## The deliberate exceptions

Everything a screen draws comes from this module's vocabulary, except
these -- each reviewed, and each kept for a stated reason:

- **`ControlsPebble`** (`PebbleControls.kt`): its own card shell, because
  the whole card is one tap target that toggles a recent-actions history.
- **`SettingsHeroCard`** (`SettingsHeader.kt`): the opaque hero with the
  liquid rim, a different visual language from a glass pebble.
- **The custom-painted surfaces**: the maps, the fireworks, the photo crop
  screen, the charge segment bar, the lock overlays, the hero visuals and
  the 3D surround view. Each draws something no standard component can.
- **The two ViewModel-bound adapters** (`DsCard`, the glass-clarity
  slider): they bind a shared component to the persisted collapse state or
  the settings store, which is exactly what `:app` exists to add.
- **The AI and command result cards** (`AiAnswer`, `AiCommandProposal`,
  `AiSettingProposal`, `CommandActionResult`): each reads the ViewModel's
  live state and runs its commands, so it is app logic wearing a shared
  card (`DsResultCard`), not a vocabulary piece.
- **The launcher widgets** (Glance) and the **watch's own face**: the face's
  quadrants, ring, hub and editor are custom-painted watch surfaces, kept
  in `:wear` because they build on Wear Compose (`ScreenScaffold`,
  `ScalingLazyColumn`, curved text), which `:uicommon` must not depend on --
  the phone shares it too. The watch's ordinary screens are NOT an
  exception: they are Wear Compose Material3's own Button, SwitchButton,
  RadioButton, ListHeader, Text and Card. The only shared watch control
  left is the editor's round glass key (`WearRoundButton`).

A new exception belongs on this list with its reason -- otherwise the
thing it draws belongs in the vocabulary.

## Motion: what uses the scheme and what does not

The theme sets `MotionScheme.expressive()` and the standard components read
it. Five hand-rolled specs stay hand-rolled, on purpose: the glass blur fade
(160 ms in, 70 ms out -- deliberately asymmetric), the reduce-motion wiggle
no-op, the ambient fade, the reveal duration, and the lock countdown clock
(linear by definition: an easing curve on a clock would be wrong). They are
feel constants with reasons, not defaults waiting to be adopted.

The owner reviewed this exception list and accepted it on 14 December 2026.
