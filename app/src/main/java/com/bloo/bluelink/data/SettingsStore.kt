package com.bloo.bluelink.data

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.GlassStops

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bloo.bluelink.ui.ColorPalette
import com.bloo.bluelink.ui.CustomPaletteData
import com.bloo.bluelink.ui.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * App appearance preferences, kept separate from the session so sign-out keeps them. A thin typed
 * wrapper over one Jetpack DataStore<Preferences> ([Context.settingsDataStore]), a flat key-value
 * bag.
 */
class SettingsStore(internal val context: Context) {
    /** App-wide keys only; per-car keys are interpolated ad hoc (see [seatConfig]). */
    internal object Keys {
        val THEME = stringPreferencesKey(PrefKeys.THEME_MODE)
        val FONT = stringPreferencesKey(PrefKeys.FONT_CHOICE)
        val DYNAMIC = stringPreferencesKey(PrefKeys.DYNAMIC_COLOR)
        val PALETTE = stringPreferencesKey(PrefKeys.COLOR_PALETTE)
        val CUSTOM_PALETTES = stringPreferencesKey(PrefKeys.CUSTOM_PALETTES)
        val ACTIVE_CUSTOM_PALETTE_ID = stringPreferencesKey(PrefKeys.ACTIVE_CUSTOM_PALETTE_ID)
        val WEATHER_LAT = stringPreferencesKey(PrefKeys.WEATHER_LAT)
        val WEATHER_LON = stringPreferencesKey(PrefKeys.WEATHER_LON)
        val WEATHER_LABEL = stringPreferencesKey(PrefKeys.WEATHER_LABEL)
        val WEATHER_FOLLOWS_DEVICE = stringPreferencesKey(PrefKeys.WEATHER_FOLLOWS_DEVICE)
        val BIOMETRIC = stringPreferencesKey(PrefKeys.BIOMETRIC_LOCK)
        val SHOW_SMART_CLIMATE = stringPreferencesKey(PrefKeys.SHOW_SMART_CLIMATE)
        val LOCK_TIMING = stringPreferencesKey(PrefKeys.LOCK_TIMING)
        val FLIPPED = stringPreferencesKey(PrefKeys.COLUMNS_FLIPPED)
        val UI_SCALE = stringPreferencesKey(PrefKeys.UI_SCALE)
        val VIBRANCY = stringPreferencesKey(PrefKeys.VIBRANCY)
        val GLASS_CLARITY = stringPreferencesKey(PrefKeys.GLASS_CLARITY)
        val ULTRA_GLASS = stringPreferencesKey(PrefKeys.ULTRA_GLASS)
        val HAPTICS = stringPreferencesKey(PrefKeys.HAPTICS_ENABLED)
        val SEAMLESS_INSTALL_SHIZUKU = stringPreferencesKey(PrefKeys.SEAMLESS_INSTALL_SHIZUKU)
        val CLASSIC_HEADINGS = stringPreferencesKey(PrefKeys.CLASSIC_HEADINGS)
        val REDUCE_MOTION = stringPreferencesKey(PrefKeys.REDUCE_MOTION)
        val KEYBOARD_SHORTCUTS = stringPreferencesKey(PrefKeys.KEYBOARD_SHORTCUTS)
        val REDUCE_TRANSPARENCY = stringPreferencesKey(PrefKeys.REDUCE_TRANSPARENCY)
        val MIRROR_BLUELINK = stringPreferencesKey(PrefKeys.MIRROR_BLUELINK)
        // Fractions of the search bubble's drag range, not raw dp, so a resized display can't clamp it to a corner.
        val SEARCH_BUBBLE_X = stringPreferencesKey(PrefKeys.SEARCH_BUBBLE_X)
        val SEARCH_BUBBLE_Y = stringPreferencesKey(PrefKeys.SEARCH_BUBBLE_Y)
        val UNIT_SYSTEM = stringPreferencesKey(PrefKeys.UNIT_SYSTEM)
        val TEMP_UNIT = stringPreferencesKey(PrefKeys.TEMP_UNIT)
        val HAND_MODE = stringPreferencesKey(PrefKeys.HAND_MODE)
        val LAYOUT_DIRECTION = stringPreferencesKey(PrefKeys.LAYOUT_DIRECTION)
        val DISTANCE_UNIT = stringPreferencesKey(PrefKeys.DISTANCE_UNIT)
        val LAST_VIN = stringPreferencesKey(PrefKeys.LAST_VEHICLE_VIN)
        val LANGUAGE = stringPreferencesKey(PrefKeys.LANGUAGE)
        val ORDER = stringPreferencesKey(PrefKeys.VEHICLE_ORDER)
        val SETTINGS_MODE = stringPreferencesKey(PrefKeys.SETTINGS_MODE)
        /** Per-VIN default climate preset ID for the one-tap Start button in advanced mode. */
        const val DEFAULT_CLIMATE_PRESET_PREFIX = "default_climate_preset_"
    }

    @Immutable
    data class Appearance(
        val themeMode: ThemeMode = ThemeMode.SYSTEM,
        val fontChoice: FontChoice = FontChoice.ATKINSON,
        val dynamicColor: Boolean = true,
        /**
         * Which built-in palette to use when dynamic colour is off and no custom palette is active.
         */
        val colorPalette: ColorPalette = ColorPalette.BLUE,
        /** User-saved custom colour palettes. */
        val customPalettes: List<CustomPaletteData> = emptyList(),
        /** ID of the active custom palette, or null to use a built-in palette. */
        val activeCustomPaletteId: String? = null,
        /** User-set weather location (latitude/longitude/place label), or null if unset. */
        val weatherLat: Double? = null,
        val weatherLon: Double? = null,
        val weatherLabel: String? = null,
        /**
         * False whenever a place is set explicitly, or the location is cleared -- see
         * [setWeatherLocation].
         */
        val weatherFollowsDevice: Boolean = false,
        /** True for °F, false for °C. Derived from [unitSystem], unless [tempUnit] overrides it. */
        val useFahrenheit: Boolean = true,
        /**
         * True for km (and km/h), false for miles. Derived from [unitSystem], unless [distanceUnit]
         * overrides it.
         */
        val metricDistance: Boolean = false,
        /**
         * Which hand holds the phone: "auto" (follow the system layout direction), "right" (left-to-right layout) or
         * "left" (the whole UI mirrored).
         */
        val handMode: String = "auto",
        /** Layout direction override: "auto" (follow the system/app language), "ltr" or "rtl". Wins over [handMode]. */
        val layoutDirection: String = "auto",
        /** "auto" (follow [unitSystem]), "f" or "c". */
        val tempUnit: String = "auto",
        /** "auto" (follow [unitSystem]), "mi" or "km". */
        val distanceUnit: String = "auto",
        val biometricLock: Boolean = false,
        /** When the biometric lock re-engages after leaving the foreground. */
        val lockTiming: LockTiming = LockTiming.IMMEDIATE,
        /** In the wide expanded view, put pebbles on the left, controls right. */
        val columnsFlipped: Boolean = false,
        /** Whether the climate card shows the smart climate panel; off leaves the presets and controls only (GitHub issue #18). */
        val showSmartClimate: Boolean = true,
        /** Text/UI scale multiplier (0.85 to 1.3). */
        val uiScale: Float = 1f,
        /** Colour vibrancy multiplier (0.5 to 1.6, 1 = default). */
        val vibrancy: Float = 1f,
        /** How transparent floating glass's backing is: 0 = solid, 1 = none (one of [GlassStops]). */
        val glassClarity: Float = 0.9f,
        /**
         * Ultra glass: glass on EVERY surface, not just the floating chrome -- cards and panels
         * included. See GlassChrome.glassCardFill.
         */
        val ultraGlass: Boolean = false,
        /** Unit system: "imperial" (miles, mph, F) or "metric" (km, km/h, C). */
        val unitSystem: String = "imperial",
        /** UI language preference: "system", "en" or "es" (see ui.strings.Language). */
        val language: String = "system",
        /** Haptic feedback across the UI. */
        val hapticsEnabled: Boolean = true,
        /**
         * Install updates silently via Shizuku instead of the system installer. Device-local, so it
         * never roams via Drive sync (see SyncMerge.DEVICE_LOCAL_KEYS).
         */
        val seamlessInstallShizuku: Boolean = false,
        /** Headings and titles in a classical serif, whatever the body font is. */
        val classicHeadings: Boolean = false,
        /** The app's own reduce-motion switch, on top of Android's. Battery Saver and Android can hold it on; see resolveAccessibility. */
        val reduceMotion: Boolean = false,
        val keyboardShortcuts: Boolean = true,
        /** Solid surfaces in place of glass: nothing shows through the cards and bars. */
        val reduceTransparency: Boolean = false,
        /** Show the official Blue Link apps' notifications as Bloo's (needs notification access for Bloo). */
        val mirrorBlueLink: Boolean = false,
    )

    /** Every stored preference by key, live: what search reads so it can show any value in the store. */
    // Off main and deduplicated: search re-scores every result on each emission.
    val allPrefs: Flow<Map<String, Any>> = context.settingsDataStore.data.map { it.toNameMap() }
        .distinctUntilChanged()
        .flowOn(kotlinx.coroutines.Dispatchers.Default)

    /**
     * Every key [appearance] reads. Kept beside it: a field added to Appearance without its key here
     * would stop updating live, so the signature must list all of them.
     */
    private fun appearanceSignature(p: Preferences): Int {
        var h = 1
        fun mix(v: Any?) { h = 31 * h + (v?.hashCode() ?: 0) }
        mix(p[Keys.THEME]); mix(p[Keys.FONT]); mix(p[Keys.DYNAMIC]); mix(p[Keys.PALETTE])
        mix(p[Keys.CUSTOM_PALETTES]); mix(p[Keys.ACTIVE_CUSTOM_PALETTE_ID])
        mix(p[Keys.WEATHER_LAT]); mix(p[Keys.WEATHER_LON]); mix(p[Keys.WEATHER_LABEL]); mix(p[Keys.WEATHER_FOLLOWS_DEVICE])
        mix(p[Keys.BIOMETRIC]); mix(p[Keys.LOCK_TIMING]); mix(p[Keys.FLIPPED]); mix(p[Keys.SHOW_SMART_CLIMATE])
        mix(p[Keys.UI_SCALE]); mix(p[Keys.VIBRANCY]); mix(p[Keys.GLASS_CLARITY]); mix(p[Keys.ULTRA_GLASS])
        mix(p[Keys.HAPTICS]); mix(p[Keys.UNIT_SYSTEM]); mix(p[Keys.TEMP_UNIT]); mix(p[Keys.HAND_MODE]); mix(p[Keys.DISTANCE_UNIT]); mix(p[Keys.LAYOUT_DIRECTION])
        mix(p[Keys.SEAMLESS_INSTALL_SHIZUKU]); mix(p[Keys.CLASSIC_HEADINGS]); mix(p[Keys.REDUCE_MOTION])
        mix(p[Keys.MIRROR_BLUELINK]); mix(p[Keys.REDUCE_TRANSPARENCY]); mix(p[Keys.KEYBOARD_SHORTCUTS]); mix(p[Keys.SETTINGS_MODE]); mix(p[Keys.LANGUAGE])
        return h
    }

    // Each field falls back to its default on a missing or bad key: collected at launch, must never crash.
    // The signature gate skips the 25-field decode (and the palette JSON) for writes that cannot change
    // Appearance: this flow is collected for the app's whole life and every alert timestamp dirties the store.
    val appearance: Flow<Appearance> = context.settingsDataStore.data
        .map { prefs -> appearanceSignature(prefs) to prefs }
        .distinctUntilChanged { a, b -> a.first == b.first }
        .map { (_, prefs) ->
        Appearance(
            // Legacy "AMOLED"/"SYSTEM_AMOLED" map to the nearest current mode so AMOLED users stay dark.
            themeMode = when (val raw = prefs[Keys.THEME]) {
                "AMOLED" -> ThemeMode.DARK
                "SYSTEM_AMOLED" -> ThemeMode.SYSTEM
                null -> ThemeMode.SYSTEM
                else -> enumOrNull<ThemeMode>(raw) ?: ThemeMode.SYSTEM
            },
            fontChoice = enumOrNull<FontChoice>(prefs[Keys.FONT])
                ?: FontChoice.ATKINSON,
            dynamicColor = prefs.flag(Keys.DYNAMIC, true),
            colorPalette = enumOrNull<ColorPalette>(prefs[Keys.PALETTE])
                ?: ColorPalette.BLUE,
            customPalettes = prefs[Keys.CUSTOM_PALETTES]?.let { json ->
                decodeJsonOr(paletteJson, paletteListSerializer, json, emptyList())
            } ?: emptyList(),
            activeCustomPaletteId = prefs[Keys.ACTIVE_CUSTOM_PALETTE_ID],
            weatherLat = prefs[Keys.WEATHER_LAT]?.toDoubleOrNull(),
            weatherLon = prefs[Keys.WEATHER_LON]?.toDoubleOrNull(),
            weatherLabel = prefs[Keys.WEATHER_LABEL],
            weatherFollowsDevice = prefs[Keys.WEATHER_FOLLOWS_DEVICE]?.toBoolean() ?: false,
            biometricLock = prefs.flag(Keys.BIOMETRIC, false),
            lockTiming = enumOrNull<LockTiming>(prefs[Keys.LOCK_TIMING])
                ?: LockTiming.IMMEDIATE,
            columnsFlipped = prefs.flag(Keys.FLIPPED, false),
            showSmartClimate = prefs.flag(Keys.SHOW_SMART_CLIMATE, true),
            // Clamp on read so a corrupt or foreign backup (e.g. ui_scale="10") can't lock the user out of Settings.
            uiScale = (prefs.floatOr(Keys.UI_SCALE, 1f)).coerceIn(0.85f, 1.3f),
            vibrancy = (prefs.floatOr(Keys.VIBRANCY, 1f)).coerceIn(0.5f, 1.6f),
            glassClarity = (prefs.floatOr(Keys.GLASS_CLARITY, 0.9f)).coerceIn(0f, 1f),
            ultraGlass = prefs.flag(Keys.ULTRA_GLASS, false),
            hapticsEnabled = prefs.flag(Keys.HAPTICS, true),
            unitSystem = prefs[Keys.UNIT_SYSTEM] ?: "imperial",
            language = prefs[Keys.LANGUAGE] ?: "system",
            // Shared rule (FormatUtils.useFahrenheit); per-measurement overrides apply only in Advanced mode.
            useFahrenheit = resolveFahrenheit(prefs[Keys.UNIT_SYSTEM], prefs[Keys.TEMP_UNIT].takeIf { prefs[Keys.SETTINGS_MODE] == "advanced" }),
            metricDistance = resolveMetricDistance(prefs[Keys.UNIT_SYSTEM], prefs[Keys.DISTANCE_UNIT].takeIf { prefs[Keys.SETTINGS_MODE] == "advanced" }),
            tempUnit = prefs[Keys.TEMP_UNIT] ?: "auto",
            handMode = prefs[Keys.HAND_MODE] ?: "auto",
            layoutDirection = prefs[Keys.LAYOUT_DIRECTION] ?: "auto",
            distanceUnit = prefs[Keys.DISTANCE_UNIT] ?: "auto",
            seamlessInstallShizuku = prefs.flag(Keys.SEAMLESS_INSTALL_SHIZUKU, false),
            classicHeadings = prefs.flag(Keys.CLASSIC_HEADINGS, false),
            reduceMotion = prefs.flag(Keys.REDUCE_MOTION, false),
            reduceTransparency = prefs.flag(Keys.REDUCE_TRANSPARENCY, false),
            mirrorBlueLink = prefs.flag(Keys.MIRROR_BLUELINK, false),
            keyboardShortcuts = prefs.flag(Keys.KEYBOARD_SHORTCUTS, true),
        )
    }
        // Off main: a ~40-field decode with JSON parses, and map{} runs in the collector's context.
        .flowOn(Dispatchers.Default)

    // --- Notifications --------------------------------------------------

    /**
     * App-wide notification toggles. [service] gates the foreground-service notification; the
     * left-open/running/unlocked alerts fire once their condition holds for the paired *Minutes.
     */
    @Immutable
    data class NotificationPrefs(
        val service: Boolean = true,
        val doorOpen: Boolean = true,
        val doorOpenMinutes: Int = 5,
        val running: Boolean = true,
        val runningMinutes: Int = 10,
        val unlocked: Boolean = true,
        val unlockedMinutes: Int = 10,
        /** The Live Update charging notification (see [LiveCharge]). */
        val charging: Boolean = true,
        /**
         * The "Locked" / "Would have locked" notification AutoLock posts when it acts. The lock
         * FAILED notification is deliberately not governed by this: it is always worth seeing.
         */
        val autoLockAlerts: Boolean = true,
        /** Notification when the car's engine is started. */
        val carStarted: Boolean = true,
        /** Notification when charging is complete. */
        val chargeComplete: Boolean = true,
        /** The watch's own "battery is low" notification (the phone has no equivalent). */
        val watchLowBattery: Boolean = true,
        /** The car's own 12 V starter battery, when it drops low. */
        val low12V: Boolean = true,
        /** The car's tyre-pressure warning lamp. */
        val tirePressure: Boolean = true,
    )

    /**
     * Reactive equivalent of [notificationPrefs] for UI that needs to update live when the user
     * changes a toggle in Settings while the screen is open.
     */
    /** The simple/advanced switch, reactive from the store (UiState also mirrors it for the aggregate). */
    val settingsModeFlow: Flow<String> = context.settingsDataStore.data
        .map { settingsMode(it) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val notifications: Flow<NotificationPrefs> = context.settingsDataStore.data
        // Same gate as appearance: skip the decode for writes that cannot change it (the store is
        // written by alert timestamps and sync stamps all day).
        .map { p -> notificationSignature(p) to p }
        .distinctUntilChanged { a, b -> a.first == b.first }
        .map { (_, p) -> decodeNotificationPrefs(p) }
        .flowOn(Dispatchers.Default)

    // --- Device sync identity + registry (all device-local: see SyncMerge.DEVICE_LOCAL_KEYS) ---
    // Written with the raw DataStore, not editTracked, so they never dirty the sync set or the content hash.

    internal val devicesJson = BlooJson
    internal val deviceListSerializer = ListSerializer(SyncMerge.SyncDevice.serializer())

    /** Outcome of one [performMainToMainSync] pass. */
    data class MainToMainSyncOutcome(
        /** False when sync isn't configured, or was skipped (Wi-Fi-only, not on Wi-Fi). */
        val ran: Boolean,
        val imported: Boolean,
        val uploaded: Boolean,
        /** The timestamp this pass recorded as the last-sync time (unchanged if !ran). */
        val syncedAtMs: Long,
        /**
         * A user-facing reason the pass didn't fully succeed, or null if it did (or wasn't
         * configured - that's not a failure).
         */
        val error: String? = null,
        /** The merged device registry after this pass (for the ViewModel/Settings). */
        val devices: List<SyncMerge.SyncDevice> = emptyList(),
        /** The primary device id recorded in the file, or null if none. */
        val primaryDeviceId: String? = null,
        /**
         * This device's own sync id (so the UI can mark "this device" / hide "make primary" on self
         * without a second read).
         */
        val selfDeviceId: String? = null,
    )

    /** Result of [testSyncRoundTrip]: [ok] plus a [message] naming which step passed or failed. */
    data class SyncTestResult(val ok: Boolean, val message: String)

    // --- Per-car climate settings + presets ------------------------------

    internal val climateJson = BlooJson
    internal val presetListSerializer = ListSerializer(ClimatePreset.serializer())

    // --- Custom colour palettes ------------------------------------------

    internal val paletteJson = BlooJson
    internal val paletteListSerializer = ListSerializer(CustomPaletteData.serializer())

    // --- Full settings backup --------------------------------------------

    internal val backupJson = BlooBackupJson

    /** The settings-backup format version. */
    internal val BACKUP_VERSION = SyncMerge.BACKUP_VERSION

    /** Keys for this device's own Drive-sync wiring; never included in or restored from a backup. */
    internal val DEVICE_LOCAL_KEYS = SyncMerge.DEVICE_LOCAL_KEYS

    /** How recently a file in `cars/` must have been written to be spared by [pruneOrphanPhotos]. */
    internal val MIN_ORPHAN_AGE_MS = 10 * 60 * 1000L
}

/** A stored whole number, or [default] when it was never written or does not parse. */
internal fun Preferences.intOr(key: Preferences.Key<String>, default: Int): Int = this[key]?.toIntOrNull() ?: default

/** A stored decimal, or [default] when it was never written or does not parse. */
internal fun Preferences.floatOr(key: Preferences.Key<String>, default: Float): Float = this[key]?.toFloatOrNull() ?: default

/** Saves a true/false setting as its text, the form [flag] reads back. */
internal suspend fun SettingsStore.putFlag(key: Preferences.Key<String>, value: Boolean) =
    // The exact key is known, so skip editTracked's whole-store before/after diff.
    editTracked(setOf(key.name)) { it[key] = value.toString() }

/** A stored true/false preference, or [default] when it has never been written or is not a boolean. */
internal fun Preferences.flag(key: Preferences.Key<String>, default: Boolean): Boolean =
    this[key]?.toBooleanStrictOrNull() ?: default

/** The store as `name -> value`: the one view both sync export and search build from, so they can't drift. */
internal fun androidx.datastore.preferences.core.Preferences.toNameMap(): Map<String, Any> =
    asMap().entries.associate { it.key.name to it.value }
