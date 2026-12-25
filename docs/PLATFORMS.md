# Platforms and system integrations

What Bloo plugs into, per platform, and what is verified where. The short version: every
platform integrates through the same standard Android APIs; vendors (Samsung, OPPO, vivo,
Xiaomi, Honor, Google) expose no third-party SDK for their signature shell features, so the
work is doing the standard surface well and not fighting the skins.

## Android (all devices)

| Feature | Mechanism |
|---|---|
| Home-screen widgets | 2 AppWidget providers + config activity |
| Quick Settings tile | `LockTileService` |
| Live Updates / promoted ongoing notification | `LiveCharge` (`setRequestPromotedOngoing`, API 36) with permission + settings deep link |
| Launcher shortcuts | Dynamic per-car shortcuts (lock/unlock, climate, open) |
| Share targets | `ACTION_SEND` for images, settings files and text (a Bloo link in it opens like a deep link) |
| Share sources | A car link, the car location, a settings export, a debug report |
| Open with Bloo | `ACTION_VIEW` for a settings JSON from Files/Drive; files can also be dropped onto the window (ChromeOS/DeX/desktop) |
| Deep links / verified app links | `bloo://car/<id>`, `bloo://settings`, `https://lordreset.duckdns.org/bloo/...` (navigation only; a link that leaves the phone names the car by a short fingerprint, never its VIN) |
| Handoff (Android 17) | `setHandoffEnabled` / `onHandoffActivityDataRequested`: the car or Settings page on screen continues on the person's other devices |
| Continuation | `onProvideAssistContent` hands the viewed car to the system for pickup on another device |
| Google App Actions | `actions.intent.OPEN_APP_FEATURE` opens a feature by name |
| Predictive back | Opted in; map sheet drives blur/shrink from back progress |
| Cross-device continuation | `onProvideAssistContent` hands the viewed car to the system as its verified HTTPS link, for picking the session up on another device |
| Splash screen | Android 12+ splash theme |
| Per-app language | `locales_config.xml` + in-app selector |
| Dynamic color / Material You | Wallpaper palette with custom palette fallback |
| Baseline profile | Measured on the Pixel, shipped in `src/main/baseline-prof.txt` |
| Credentials / passkeys | Credential Manager in the login flow |
| Haptics, notifications, FGS types | Standard APIs with typed foreground service |

## Google

- **App Actions**: `actions.intent.OPEN_APP_FEATURE` (`res/xml/shortcuts.xml`) lets
  Gemini/Assistant open a Bloo feature by name; the feature routes through the same
  navigation-only deep-link paths.
- **Android Auto / Automotive**: `CarAppService` (IOT category) showing the garage as a
  `PaneTemplate`; template rendering is asserted with the car `app-testing` artifacts.
- **Play**: in-app updates via Play's In-App Updates API (play flavor only).

## Android XR

- Runs as an ordinary 2D panel in Home Space, and in Full Space it hosts its UI in a
  movable, resizable `SpatialPanel` (Jetpack Compose for XR). The spatial pane draws no
  background: each glass surface carries its own, so the environment shows between them.
- Two car columns below 1200dp of panel width, the normal rules above (the panel is resizable).
- Verified on the Android XR emulator (`gms_sdk_xr64_x86_64`): installed, launched, rendered.

## Samsung

- **One UI / DeX / Multi-window**: standard windowing. Verified in freeform desktop windows
  (388x690 dp and 1140x720 dp) with keyboard focus and mouse clicks.
- **Samsung Pass**: comes through Credential Manager/autofill - nothing vendor-specific.
- **Galaxy Watch**: the `:wear` module targets Wear OS, which Galaxy Watch runs.
- **S Pen / pointer hover**: standard hover events (hover tint pinned by Robolectric tests).
- **Routines**: can open the app or a deep link like any launcher action - no SDK exists.
- **Knox / Secure Folder / Dual Messenger**: these are standard multi-user or cloned-install
  scenarios; the app keeps all state per install and works in either space.

## OPPO / OnePlus / vivo / Xiaomi / Honor

ColorOS, OxygenOS, OriginOS, HyperOS and MagicOS expose no third-party SDK for their shell
features. What matters is that the standard surface works on their skins:

- Widgets, tile, notifications/Live Updates where the skin forwards them, shortcuts and deep
  links (their "Routines"-style tools can open an app action).
- Split-screen, floating windows and foldables: the app is resizable, has no orientation lock
  and no max aspect ratio, so it adapts to any window.
- Parallel Space / app cloning: each clone is its own install and data directory.
- Per-app language and dark/dynamic color: standard APIs their settings expose.

## ChromeOS ("google book")

Runs the same APK in a resizable desktop window, including file drops onto it. Verified at tablet width and in freeform
desktop windows; keyboard shortcuts (Tab/PageUp/PageDown for cars, Ctrl+, for Settings) and
pointer clicks are supported.

## What still needs hardware

- Real ChromeOS hardware (only window emulation was possible in the lab).
- A second continuation-capable device for an end-to-end handoff.
- A paired phone/watch for full watch interaction frames.
- A physical mouse for hover (hover is pinned by Robolectric tests instead).
- Play-signed HTTPS app-link verification (assetlinks already carries all three fingerprints).
- A Samsung tablet/DeX pass and a Galaxy Watch install.
