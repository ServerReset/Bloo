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
   the glass rim, scroll effects, map geometry and chrome, docks, anchors, clipboard, tilt.
3. **Decoration** -- `Modifier` extensions (`cascadeItem`, `glassEdgeFocus`, `popIn`, ...).

## The boundary with :app

`:app` adds what needs the application itself: the `AppViewModel`, the settings DataStore
wiring, the pebble registry and screens, and the design vocabulary (`design/Ds.kt`) that names
the standard components for screens to declare.

Some shells (`PebbleShell`, `PebbleHeaderRow`) stay in `:app` on purpose: they read
`AppViewModel` state and the app's glass host directly. Moving them means redesigning their
API around plain values and callbacks -- the same decoupling that let `AccessibilitySuite` and
`AiText` move here.

## Rules this module keeps

- No dependency on `:app` (the build enforces it).
- A new value goes in the values object of its domain, never inline in a component.
- A component that both phone and watch use belongs here, not copied into each.
