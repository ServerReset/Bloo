# Changelog

Dated, newest first. The privacy policy keeps its own dated log of the changes that touch your data.

## Unreleased

### 20 December 2026

**Added**
- Spanish, everywhere: the whole interface -- phone, watch, home-screen widgets and notifications, including notification channel names -- now speaks Spanish when the device or the in-app language setting asks for it. The language setting lives in Settings (Visuals) and on the welcome screen, and each language is one swappable file, so a third language is one file plus one registry entry.
- The watch is on Google Play: Bloo for Wear OS reached Closed testing (build 5598, with the phone build) and is installable on a Pixel Watch from Play for everyone in the testing group.

**Fixed**
- Settings cards had quietly lost their glass: a few card types drew their surface without the blurred backdrop the rest of the app uses, so they read as flat fills and the floating chrome over them had nothing to blur. They frost again.
- The "Floating photo" layout setting did nothing on the garage's main hero -- only the summary-pebble path passed it -- so the big photo text stayed boxed whatever the toggle said. The garage hero floats now.
- The crash screen, widget status chips, the search engine row and the wear climate card all showed a few English words whatever language was active; they read from the active language now, as does the marker inside a too-big copied report.

**Performance**
- Pebbles below the fold are no longer composed during a page swipe's landing: off-screen rows are estimated placeholders while the landing frame settles (the worst landing frame on the Pixel measured 91 ms before, 41 ms after), and the rows still fill in one per frame afterwards. The glass and effects stay on throughout, as before.

### 18 December 2026

**Fixed**
- The glass no longer disappears while swiping pages on a loaded phone. When frames missed their deadline the app dropped the backdrop blur -- exactly during a glass-heavy swipe -- and only ambient motion was meant to step aside. The blur now depends only on real power state (Battery Saver/lean or mid-range hardware); the frame governor pays for the glass by stepping the refresh rate down instead.
- The car page's pull-back page-turn follows the same rule: a missed frame no longer turns it off. It still steps aside for Battery Saver, mid-range hardware, reduce motion and the two-column grid.
- Charge-time summaries no longer print "1 minutes" (or "1 hour 1 minutes"): a count of one reads "1 minute".
- A 360-camera name outside the four-entry calibration map no longer crashes the surround build: its points are dropped and the rest of the view still builds.
- The pebble fill-in after a swipe allocates no intermediate lists: the schedule is index pairs computed once, not a copied list chunked per frame.
- The benchmark build can be seeded again: its fixture receivers now actually compile into the variant (the old source-set registration was ineffective on AGP 9) and are kept by R8, instead of the seeding broadcast dying with ClassNotFoundException.
- The surround builder percentiles select their neighbour statistic inside the already-partitioned tail instead of repartitioning the whole array (measured 9-29% faster at bin sizes, same results).

**Shared code**
- The shortest-angle formula, inlined four times across the surround code, is now one documented helper (`shortestTurn`), pinned against the old inline formula over a full circle.
- Android Lint is at zero warnings in app code across all modules: the three boot/Bluetooth receivers, the intent launches and the API-31 permission read were each verified as safe and marked with the reason, rather than hidden under a blanket baseline.

### 17 December 2026

**Fixed**
- An alert notification's button (Lock, ...) and a scheduled command's alarm ran the whole car call inside the broadcast that started them. A car call can outlive a broadcast's own timeout -- the account-wide command gate may hold it for minutes -- and the system then shows "Bloo isn't responding". Both now hand the command to an expedited worker and return, so the call is bounded by the command's own timeout instead.
- One HTTP call could hang for many minutes and hold the account-wide command gate the whole time: a field log showed a status request at 544 seconds with every other command queued behind it. Every call now has a whole-call cap (90 seconds; 30 for weather and updates), so a stalled DNS lookup or a trickling server is cut off and the gate is released.
- Kia's seat heat/vent state is read from where Kia reports it, the climate block's per-seat heat/vent numbers (the same encoding the command sends). Only Hyundai's flat seat field was read, so a Kia's seats always read as unreported and the app could not show what the car's seats were doing.
- Canada's climate command sends the car's own 0-8 seat codes again (the reference passes them straight through and other clients map onto the same codes). The old 0-3 heat-only guess sent "off" for medium heat and "low cool" for high heat, and lost cooling entirely.
- Canada's status also reads the newer seatHeaterVentInfo block, so seats show on cars that report them there.
- Europe's status now shows the seats and steering-wheel heat that the GSPA cabin tree already carries (Cabin.Seat.Row1/Row2 and Cabin.SteeringWheel); they were never read.
- Europe's status also reports whether the climate is running, from the HVAC blower level, so its running state and the climate shortcut's direction are right there too. No optimistic guess is written for Europe: the read is best effort, and a guess would outlive a car that never reports it.
- Europe: a car that doesn't speak the newer CCS2 protocol now gets the full legacy climate start (temperature, duration, defrost, seats and wheel heat) instead of a bare start action that dropped every setting.
- The charge percentage keeps the app's own font: it was wearing the decorative display face, which some phones draw as a serif italic (issue #23).
- A freshly installed watch asks the phone for its data, retrying for a couple of minutes, instead of waiting on "Open Bloo on your phone" until the phone happens to change something.
- AutoLock now tells you when it cannot work at all: without the Nearby devices permission nothing can see the car's Bluetooth, and it only wrote a log line -- a report from the field had that 44 times. It posts the same notice the Bluetooth receiver does, with one id so it never piles up.
- AutoLock's pre-lock check logs the inputs it decided from (the car's own report time against the departure, and the lock/engine/driving values), so a skipped lock can be explained from a log alone.
- Every car command logs how long it took and whether it worked, so a report shows a slow command beside the "another command is running" refusals it causes.
- The watch's notification buttons and AutoLock hand their car call to WorkManager instead of holding the broadcast open, so a slow command can no longer make the watch app "not responding". WorkManager is set up on demand on the watch, not at startup.
- Reports now open with a network summary: every host the app called this session, counted by HTTP code or failure kind (a timeout, a DNS failure), so a report tells a car-server outage from an app bug at a glance -- host names and numbers only, no paths or values. Each host's call count, average and worst time follow, so a slow endpoint stands out beside its failures.
- Reports also carry a State section: the app's permissions (notifications, Bluetooth, activity recognition, background running), whether the watch app is installed, AutoLock's state, and each car's brand, powertrain, head unit and seat capability -- no VIN, car name or place.
- A crash report now includes the session's network summary too, so a crash right after a timeout or a server error can be told from one on a quiet connection.
- All eight of Material's expressive shape steps are now set from the app's own corner scale. Three of them (the increased and extra-extra steps) had been left at Material's stock radii, so every component that asks for those shapes fell out of the app's shape language.
- The head-unit choice is the expressive toggle group: the chosen one morphs to its larger shape from the theme's own shape scale, and tapping the current one does nothing.
- A dialog's content-size animation now follows the theme's expressive motion scheme instead of a fixed spring, so dialogs move like the rest of the app.
- The button glyph cross-fade and the one disabled treatment follow the theme's expressive effects motion too, so every button animates on the app's motion scheme rather than a fixed duration.
- The value transitions of changing numbers follow the theme's expressive effects motion as well.
- The pebble header's trailing control (the action and its chevron) reveals on that same expressive effects motion.
- A changed text's fade follows the expressive effects motion too (its old fixed duration is gone).
- Hyundai and Genesis US cars fill in their own seat and steering-wheel capability: the account's per-seat seatConfigurations and steeringWheelHeatCapable now decide which seat controls appear, instead of the app guessing. The person's own choices still win.
- The watch's seat and wheel switches follow the same per-car seat setup as the phone (they were recomputed from saved settings alone, so a car whose seats come from its account showed fewer switches on the watch than on the phone).
- The seat probe now also logs heat/cool/vent-named fields from the car's configuration section, since Kia does not have to call a seat option a seat, so the next report can identify it whatever it is named. It also asks for the vehicle feature section, which Kia needs (alongside the seat option) before it returns seat climate data.
- The steering-wheel level is sent as chosen (1 low, 2 high). It was inverted by an unverified guess; four independent US clients pass the chosen level straight through, one documenting the meaning.

### 16 December 2026

**Watch**
- Both watch tiles are rebuilt on the Material 3 tile layouts: the car tile is the charge ring at the edge (scaled to the charge limit, so a full ring is at the limit), the value and state, and one main action; the climate tile lists its start rows as standard buttons, two at most (a third never fitted).
- Seats read what each seat really does: the front seats step three levels of heat or cooling and a rear heated seat is a single on, on the sliders and in the running climate summary alike. Where the car reports a level, that level always wins.
- Fixed: the hub showed a bare dash when the lock state was unknown, though the car knew its range; the range now follows the watch's unit setting everywhere it shows.

**Kia**
- A climate start always carries the seat settings, off seats included: Kia's own app sends all four, and a seat left out keeps its old setting.
- Logs & reports gains a "Seat config probe" switch: it asks Kia for the car's seat configuration and logs it, for a report about seats.

**Shared code**
- Fixed: a second leaving row jumped in front of a survivor it followed; a subset reorder could place one item twice; a pending watch command cleared on another command's result; a tile fallback that failed as well left the tile unanswered for good; the watch tile, complication and notifier could read the distance unit before it loaded.
- Every lint finding in our own code is fixed (the four modules are clean), dead tile glyphs and drawables from the Material 3 migration are removed, and the face's fast hub-offset path is pinned to agree with the geometry it duplicates.

### 14 December 2026

**Watch**
- The watch's screens are rebuilt on Wear Compose Material3's own components: settings are standard switches, actions are standard buttons, the quarter picker is a single-choice list, and sections use standard headers and text. The face -- its quadrants, ring, hub and editor -- is unchanged, and its screen now carries the same expressive motion, palette, typography and shape scale as the phone.
- The private watch vocabulary (pebbles, action/toggle/stat rows, captions) is deleted; only the editor's round glass key remains.

### 12 December 2026

**Shared code**
- One standard vocabulary for the screens: the shared `Ds` components and `uicommon` shells now cover the last hand-drawn text, button, surface and picker sites, and the search pill draws on the shared `GlassSurface` (which gained an optional border for its glow).
- Every glass value (rim, sheen, refraction, shadow, status tint, clarity stops) lives in one place, `BlooGlass`/`GlassStops`, and the glass settings have one access path (`LocalGlassSettings`).
- Tests moved next to the code they test: the `:app` copies of `:uicommon` tests are merged into the `:uicommon` versions, and the watch-phone sync format, the pager wrap arithmetic and the command parser gained their own pins.
- Dead code removed: a duplicate `MorphSegmented` wrapper, an unused `SettingsCard`, and their re-export imports.
- All four modules are lint-clean of actionable findings, the tree compiles with no warnings (and warnings now fail the build), and every APK variant still builds.

**Performance**
- The strip behind the clock no longer blurs: it was blurring an already-smooth background. Measured on the Pixel, it costs about 10% of the GPU time of expanding a card, and the strip is pixel-identical without it.

**Look and words**
- The strip widget now shows a preview in the launcher's widget picker, like the card widget.
- Copy fixes across the app, following the wording rules: "car", never "vehicle"; "sign in", never "login"; no shouted words; messages end their sentences.

### 30 October 2026

**Security**
- The app no longer has its own PIN. It unlocks with the phone's own lock: fingerprint, face, PIN, pattern or password.
- The watch no longer has its own PIN either. Its own screen lock holds it after a restart, and commands run as they are tapped. The phone's "Ask the watch for my PIN" setting is gone.
- Sign-in credentials, car service PINs and session tokens are in a vault sealed by a key that needs the phone to be unlocked. That key stays usable for 30 days after each unlock, and it survives a new fingerprint being enrolled.
- Background work (status, alerts, AutoLock, the watch) keeps using a second vault sealed by a key that needs no unlock.
- An app PIN and its lockout counters from an older version are deleted the first time this version opens the vault.
- After a restart, signing in asks for your phone's lock before it checks your details, because the sign-ins stay locked until then.
- The sign-in vault is not replaced when it is locked. A save to a locked vault is refused, and the file is left as it was.

**Map and watch**
- Map: each car's pin shows its photo, and tapping a pin selects that car. Cars that sit together share one pill of photos.
- Map: the top bar folds to a handle or a single line, dismisses from the line, and grows on one timeline.
- Map: a single tap on another car switches the bar and centres the map. Expanding a car selects it.
- Map: a pinch across a zoom step keeps the previous zoom's tiles on screen, so the map does not go blank.
- Watch: swipe up and down between cars, and left and right through each car's sections. The watch remembers where you were.
- Watch: charging shows on the watch face and in Recents, as a live ongoing activity.
- Map: a car that leaves the screen springs from its place to the edge, and fades; coming back reverses it. Off-screen pins take no taps, so a tap on a visible car reaches that car.
- Map: the previous zoom level stays under the map until the new level's tiles have arrived, within 3 seconds at most. Tiles are kept for 256MB (up from 100MB) and kept past the server's expiry, so a map looked at recently draws offline.
- Climate: a preset edits in place under its own name, with no pop-up, and saving a preset names it under the controls. While climate runs, the presets and controls fold away to a read-only summary, which folds back when climate stops. The seats are full-width sliders.
- Smart climate: the target weighs humidity, wind, day or night, the next few hours, and your past settings, and says why it chose its target.

**Shared code**
- Shared UI moved to `uicommon`: the photo tile, the status card, the pull-to-refresh state and its over-pull rule, the page dots, the list merge and the displayed-items helper.
