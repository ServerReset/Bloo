package com.bloo.bluelink.ui

/**
 * The app's immutable UI state snapshot, its screen dispatcher, and the pure decision functions
 * that answer "what shows for this car". Plain Kotlin over plain data (no Android, no coroutines)
 * so it runs as JVM unit tests.
 */

import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.Credentials
import com.bloo.bluelink.data.DEFAULT_SECTIONS
import com.bloo.bluelink.data.EvTrip
import com.bloo.bluelink.data.GeoLocation
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.Weather
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.engineLabel
import com.bloo.bluelink.data.isGen5W
import com.bloo.bluelink.data.platformOverridable
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.data.AiAvailability
import com.bloo.bluelink.data.CarAlerts
import com.bloo.bluelink.data.ClimateSync
import com.bloo.bluelink.data.ComfortModel
import com.bloo.bluelink.data.SurroundViewAccess
import com.bloo.bluelink.data.SyncMerge
import com.bloo.bluelink.data.resolvePowertrain
import com.bloo.bluelink.data.surroundViewShown
import com.bloo.bluelink.update.UpdateInfo
import androidx.compose.runtime.Immutable

/**
 * Keeps UiState STABLE for Compose: its List/Map/Set fields are interfaces, so without this every
 * pebble taking it would be non-skippable and recompose with each parent frame.
 */
@Immutable
data class UiState(
    // Loading, not Login: see Screen.Loading.
    val screen: Screen = Screen.Loading,
    /**
     * App-lock overlay (real app renders blurred behind it). True when the app lock is on and the phone's own lock is
     * the unlock.
     */
    val locked: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val vehicles: List<Vehicle> = emptyList(),
    // currentIndex is deliberately NOT here; see AppViewModel.currentIndex.
    val statuses: Map<String, VehicleStatus> = emptyMap(),
    /** Wall-clock millis the app last pulled status from the server, keyed by VIN. */
    val lastFetched: Map<String, Long> = emptyMap(),
    val locations: Map<String, GeoLocation> = emptyMap(),
    /**
     * The DEVICE's own last-known position (one value, not per-VIN). Refreshed on cold start,
     * pull-to-refresh and [AppViewModel.locate]; never polled on its own.
     */
    val deviceLocation: GeoLocation? = null,
    /**
     * A short human-readable name for [deviceLocation] (reverse-geocoded on refresh), shown as the
     * phone-side location label in the Location pebble. Null until a fix has been
     * geocoded -- geocoding fails routinely and is never treated as an error.
     */
    val devicePlace: String? = null,
    /** Recent EV trips by VIN (loaded lazily when the Trips pebble is shown). */
    val trips: Map<String, List<EvTrip>> = emptyMap(),
    /** User-named climate presets by VIN. */
    val climatePresets: Map<String, List<ClimatePreset>> = emptyMap(),
    /**
     * Live climate draft by VIN, shared between simultaneous compositions of one car's climate
     * pebble.
     */
    val climateSync: Map<String, ClimateSync> = emptyMap(),
    val seatConfigs: Map<String, SeatConfig> = emptyMap(),
    val powertrains: Map<String, Powertrain> = emptyMap(),
    /** Per car: the surround-view choice. Absent means the default, [SurroundViewAccess.AUTO]. */
    val surroundViews: Map<String, SurroundViewAccess> = emptyMap(),
    /** Per car: Bluelink refused a surround-view request, so the car does not take the photos. */
    val surroundRefused: Map<String, Boolean> = emptyMap(),
    val sectionOrders: Map<String, List<String>> = emptyMap(),
    val imageUrls: Map<String, String> = emptyMap(),
    /** Per car: whether its name and charge sit clear of its photo. Absent until the user chooses (see [textClearPhoto]). */
    val textClearPhotos: Map<String, Boolean> = emptyMap(),
    /** Per car: the head unit the person chose where the account cannot tell (see [com.bloo.bluelink.data.headUnit]). */
    val headUnitChoices: Map<String, VehiclePlatform> = emptyMap(),
    /** Per car: what smart climate has learned from the person's feel answers (see ClimateModel). */
    val climateModels: Map<String, com.bloo.bluelink.data.ClimateModel> = emptyMap(),
    /** Per car: what smart comfort has learned from the person's own seat, wheel and defrost settings. */
    val comfortModels: Map<String, ComfortModel> = emptyMap(),
    val placeNames: Map<String, String> = emptyMap(),
    /**
     * Compact form of [placeNames] (street + ZIP) for space-constrained glance layouts. In-memory
     * only; not persisted to statusCache.
     */
    val placeZips: Map<String, String> = emptyMap(),
    /** Current weather at the user's configured "home" location, if loaded. */
    val homeWeather: Weather? = null,
    /** Current weather at each car's last-known location, keyed by VIN. */
    val carWeather: Map<String, Weather> = emptyMap(),
    /**
     * Weather at the PHONE's own position ([deviceLocation]); always tracks the live device fix,
     * unlike [homeWeather].
     */
    val phoneWeather: Weather? = null,
    val licensePlates: Map<String, String> = emptyMap(),
    val lastServiceMiles: Map<String, Int> = emptyMap(),
    val serviceIntervalMiles: Map<String, Int> = emptyMap(),
    /** In-flight commands, keyed "vin:action", so each control can show its own spinner. */
    val pending: Set<String> = emptySet(),
    /** Commands the car has accepted but not yet confirmed, as "vin:action". Their controls stay blurred until it confirms. */
    val awaitingCar: Set<String> = emptySet(),
    /**
     * Cars whose account cannot lock or unlock them remotely, as learned (see [RemoteAbility]): a shared-key driver without the paid
     * remote package has the server take the command and the car never do it. Their door controls are greyed with a note.
     */
    val remoteLockUnavailable: Set<String> = emptySet(),
    /**
     * Recent remote commands by VIN, newest first, a rolling [REMOTE_ACTION_HISTORY_DAYS]-day
     * window written by [AppViewModel.runCommand]. Shown by RemoteActionsInline.
     */
    val remoteActionHistory: Map<String, List<RemoteAction>> = emptyMap(),
    /** Collapsed pebbles, keyed "vin:section". Absent = expanded. */
    val collapsedPebbles: Set<String> = emptySet(),
    /**
     * Per-VIN pebbles pinned to the dual-column hotspot. Primary slot is always "controls" (not
     * stored); the secondary slot is user-selected, a String or null.
     */
    val hotspotSections: Map<String, String?> = emptyMap(),
    /** Enabled app-icon shortcut ids ("cmd_vin"); null = show all. */
    val shortcutSet: Set<String>? = null,
    /** Shizuku installed + running, so the "seamless install" toggle is worth showing. */
    val shizukuAvailable: Boolean = false,
    /** On-device Gemini Nano availability + opt-in, and produced summaries. */
    val aiSupported: Boolean = false,
    val aiEnabled: Boolean = false,
    /** What the last Gemini Nano probe found (null until it has run); shown in the Debug card. */
    val aiAvailability: AiAvailability? = null,
    /** The car (VIN) whose photo someone just asked to change; the root photo host consumes it. */
    val photoPickRequest: String? = null,
    /** A picture shared into the app from another app, waiting for the car it is for (see ShareIntake.kt). */
    val sharedImageUri: String? = null,
    /** The car a shared picture is for, once chosen; the crop step runs for it. */
    val sharedImageVin: String? = null,
    /** A settings file shared into the app that checked out as a Bloo backup, waiting for the wearer to confirm. */
    val sharedSettingsUri: String? = null,
    /** Summarize each car on open/refresh without being asked. Off by default; only meaningful when [aiActive]. */
    val aiAutoSummarize: Boolean = false,
    val aiSummaries: Map<String, String> = emptyMap(),
    /** In-flight AI work: VINs being summarized, plus "search" for the query box. */
    val aiBusy: Set<String> = emptySet(),
    val aiSearchReply: String? = null,
    /**
     * A car's full-screen map overlay is expanded. Hides the floating search bubble, which shares a
     * corner with the map's bottom action row.
     */
    val mapExpanded: Boolean = false,
    /**
     * Gentle hint shown on the garage right after onboarding, nudging the user toward Settings to
     * fine-tune each car.
     */
    val showSettingsHint: Boolean = false,
    /** The welcome cards, summoned again from Settings (see [showWelcomeCards]). */
    val welcomeCardsOpen: Boolean = false,
    /** All signed-in accounts (one per brand). */
    val accounts: List<Credentials> = emptyList(),
    /** Showing the login form to add another account while already signed in. */
    val addingAccount: Boolean = false,
    /**
     * True when the user backed out of the biometric prompt to the login screen. Cancelling in this
     * state must re-lock rather than navigate to the garage.
     */
    val lockedToLogin: Boolean = false,
    /**
     * The phone restarted and the app is sealed (see BootGate): the login form is the first step of
     * the re-auth, checking what is typed against the stored account instead of signing in.
     */
    val bootReauth: Boolean = false,
    /** Kia sign-in only: a pending one-time-code challenge. */
    val kiaOtp: KiaOtpUi? = null,
    /** Canada sign-in only (Hyundai/Genesis/Kia): a pending one-time-code challenge. */
    val canadaOtp: CanadaOtpUi? = null,
    val message: String? = null,
    /** Controls the snackbar's colour, icon and dwell time. */
    val messageType: ToastKind = ToastKind.ERROR,
    /** A newer CI build than installed, if found. Drives the update tile; null means no tile. */
    val updateAvailable: UpdateInfo? = null,
    /** "Remind me" also sets this, plus a snooze and a 1-day reminder worker. */
    val updateTileDismissed: Boolean = false,
    /** Play reports a newer build for this copy (Play-installed copies only). Mirrored from PlayUpdates so the pebble list sees it. */
    val playUpdateAvailable: Boolean = false,
    /** True while the update APK downloads in-app (see AppViewModel.downloadUpdateInBackground). */
    val updateDownloading: Boolean = false,
    // Download progress is NOT here: it ticks per 64KB chunk and would recompose every live pebble.
    // It lives in AppViewModel.updateDownloadProgress and only the update tile collects it.
    /**
     * True once the update APK has finished downloading and is sitting in the cache ready to hand
     * to the installer -- lets the update tile's button do "tap to download, tap again to install".
     * Reset by a fresh update check finding a different/no build available.
     */
    val updateApkReady: Boolean = false,
    /**
     * True while a Shizuku seamless install is running, so a second Install tap (or a
     * permission-grant retry) can't spawn a concurrent PackageInstaller session.
     */
    val updateInstalling: Boolean = false,
    /**
     * True while the pre-install guide is up: shown before handing the APK to the system installer
     * when Shizuku (seamless install) is off, so the Play-Protect steps are seen first.
     */
    val showInstallGuide: Boolean = false,
    /**
     * A manual "Check for updates" is in flight (spinner + disabled button). Background checks
     * don't set it.
     */
    val updateChecking: Boolean = false,
    /** Settings mode: "simple" (essential settings) or "advanced" (all settings). */
    val settingsMode: String = "simple",
    /** Per-VIN default preset ID for the one-tap climate Start button. */
    val defaultClimatePresets: Map<String, String> = emptyMap(),
    /** Drive URI (content://...) for auto-backup; null when not configured. */
    val syncUri: String? = null,
    val lastSyncMs: Long = 0L,
    /** Wi-Fi only sync (true) or any network (false). */
    val syncWifiOnly: Boolean = true,
    /** Why the last Drive sync didn't fully succeed; null if it did or hasn't run. */
    val syncError: String? = null,
    /**
     * Devices sharing this sync file (name/model/last-seen), for the Settings "your devices" list.
     * From the last sync's merged registry / cache.
     */
    val syncDevices: List<SyncMerge.SyncDevice> = emptyList(),
    /** The device id designated primary (source of truth), or null if none. */
    val syncPrimaryId: String? = null,
    /** This device's own sync id, to mark "This device" and hide "Make primary" on self. */
    val thisDeviceId: String? = null,
    /** This device's friendly sync name (editable in Settings). */
    val syncDeviceName: String = "",
    /**
     * Short biometric of the Drive file this device syncs to; differing values mean different
     * files. Null if sync is off.
     */
    val syncFileFingerprint: String? = null,
    /**
     * Set when the garage fetch came back empty because a request actually failed (network/API
     * error), not because the account genuinely has zero vehicles. Distinguishes a real failure
     * from "not signed in" / "no vehicles" on the status card GarageScreen folds in as a page when
     * there are no vehicles (see GarageStatusCard, Guard.kt).
     */
    val garageLoadError: String? = null,
    /**
     * Whether [garageLoadError] happened while the device had no real internet connectivity, as
     * opposed to a live network reporting an actual API/auth failure (Hyundai/Kia's own servers
     * down for maintenance, an expired token, etc).
     */
    val garageLoadOffline: Boolean = false,
) {
    fun statusFor(v: Vehicle): VehicleStatus? = statuses[v.vin]

    fun fetchedAt(v: Vehicle): Long? = lastFetched[v.vin]

    fun isPending(vin: String, action: String): Boolean = "$vin:$action" in pending
    fun isAwaitingCar(vin: String, action: String): Boolean = "$vin:$action" in awaitingCar

    fun isPebbleExpanded(vin: String, section: String): Boolean = "$vin:$section" !in collapsedPebbles

    /**
     * Pebbles pinned to the hotspot as a list for rendering. Primary slot is always "controls"
     * (lights/horn) - permanently pinned. Secondary slot is user-selectable from hotspotSections.
     * Returns a list: ["controls"] or ["controls", userSelectedPebble]
     */
    fun hotspotFor(vin: String): List<String> {
        val secondary = hotspotSections[vin]
        return if (secondary.isNullOrEmpty()) listOf("controls") else listOf("controls", secondary)
    }

    fun isShortcutEnabled(vin: String, cmd: String): Boolean =
        shortcutSet?.contains("${cmd}_$vin") ?: true

    fun seatConfigFor(v: Vehicle): SeatConfig = seatConfigs[v.vin] ?: SeatConfig()

    /** The learned comfort of the driver who is driving [vin] now. */
    fun comfortModelOf(vin: String): ComfortModel? =
        comfortModels[vin]

    fun sectionsFor(v: Vehicle): List<String> = sectionOrders[v.vin] ?: DEFAULT_SECTIONS

    /**
     * Effective powertrain: user override, else EV/gas inferred from the API, via
     * [com.bloo.bluelink.data.resolvePowertrain], the one rule shared with the background alerts ([CarAlerts]).
     */
    fun powertrainOf(v: Vehicle): Powertrain =
        resolvePowertrain(v, powertrains[v.vin])

    /** Has a high-voltage battery you can charge (EV or plug-in hybrid). */
    fun hasBattery(v: Vehicle): Boolean = powertrainOf(v) == Powertrain.EV || powertrainOf(v) == Powertrain.PHEV

    /** Burns fuel (everything except a pure EV). */
    fun hasFuel(v: Vehicle): Boolean = powertrainOf(v) != Powertrain.EV

    /**
     * Effective head-unit generation: user override, else API inference. Not overridable where
     * [com.bloo.bluelink.data.platformOverridable] is false.
     */
    fun platformOf(v: Vehicle): VehiclePlatform =
        // Only where the account cannot tell: a car that reports its own generation is never second-guessed.
        headUnitChoices[v.vin]?.takeIf { !v.platformOverridable }
            ?: if (v.isGen5W) VehiclePlatform.GEN5W else VehiclePlatform.CCNC

    /** The person's surround-view choice for [v]. */
    fun surroundAccessOf(v: Vehicle): SurroundViewAccess =
        surroundViews[v.vin] ?: SurroundViewAccess.AUTO

    /** Whether a surround-view feature shows for [v], given whether its brand has it ([hasFeature]). The 3D surroundings share the choice. */
    fun surroundOn(v: Vehicle, hasFeature: Boolean): Boolean =
        surroundViewShown(
            hasFeature, platformOf(v), v.trim, surroundViews[v.vin], refused = surroundRefused[v.vin] == true,
        )

    /** [com.bloo.bluelink.data.isGen5W] honouring the user override; all UI gates read this. */
    fun isGen5WEffective(v: Vehicle): Boolean = platformOf(v) == VehiclePlatform.GEN5W

    /** On-device AI is usable: the device has Gemini Nano AND the user has it switched on. */
    val aiActive: Boolean get() = aiSupported && aiEnabled

    /**
     * Whether [section] has anything to show for [v]; the one predicate every section list filters
     * through. Caller-specific gates (the "charge" hasBattery check, CompactKnownTiles membership)
     * are applied on top.
     */
    fun isSectionAvailable(v: Vehicle, section: String): Boolean {
        return when (section) {
            // Only where Gemini Nano exists: a setting synced from a device that has it must not make
            // the pebble appear on one that does not.
            "ai" -> aiActive
            // Trips: EV-only, not served by Gen5W head units, and only Hyundai/Genesis US has the endpoint
            // (Brand.supportsTrips); the other repositories would render nothing.
            "trips" -> hasBattery(v) && !isGen5WEffective(v) && v.brand.supportsTrips
            // `!updateTileDismissed`: a dismissed tile renders nothing and would leave a phantom
            // slot.
            "update" -> updateOffered()
            else -> true
        }
    }

    /**
     * Whether the car is moving/on, for the header. Speed (from a location fix) is the strongest
     * signal; otherwise fall back to the ignition state. Null when we genuinely can't tell (e.g. an
     * EV that's never been located).
     */
    fun drivingLabel(v: Vehicle): String? {
        val status = statusFor(v)
        // Charging means parked; never show a driving badge.
        if (status?.evStatus?.batteryCharge == true) return null
        val engine = status?.engine
        return when {
            // Use isDriving, not a separate speed lookup, so the badge and the climate gate agree.
            isDriving(v) -> "Driving"
            else -> engineLabel(engine)
        }
    }

    /** True when the car is moving; makes climate read-only (the car rejects it while driving). */
    fun isDriving(v: Vehicle): Boolean = (speedOf(v) ?: 0.0) > 0.0

    /**
     * True while the car is moving or its engine/ignition is on. The car rejects the commands that
     * actuate the vehicle (charge, climate) in this state, so their controls render disabled rather
     * than firing a command that comes straight back rejected.
     */
    fun isRunning(v: Vehicle): Boolean {
        val status = statusFor(v)
        // Charging means parked: never gate on a stale speed while it sits on the charger.
        if (status?.evStatus?.batteryCharge == true) return false
        return isDriving(v) || status?.engine == true
    }

    /**
     * The car's best-known speed: the tracked location's, else the last status's. One accessor so
     * [isDriving] and [drivingLabel] agree; `locations` is fresher but only written with lat AND
     * lon.
     */
    fun speedOf(v: Vehicle): Double? =
        locations[v.vin]?.speed ?: statusFor(v)?.vehicleLocation?.speed?.value

    /** Powertrain label for the header. */
    fun powertrainLabel(v: Vehicle): String = when (powertrainOf(v)) {
        Powertrain.GAS -> "Gas"
        Powertrain.HYBRID -> "Hybrid"
        Powertrain.PHEV -> "PHEV"
        Powertrain.EV -> "EV"
    }
}
