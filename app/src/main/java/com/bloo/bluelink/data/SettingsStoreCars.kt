package com.bloo.bluelink.data

import com.bloo.bluelink.data.UiState

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bloo.bluelink.ui.ThemeMode
import kotlinx.coroutines.flow.first
import com.bloo.bluelink.suspendRunCatching

// --- Per-car identity, layout, AutoLock, climate, palettes, chargers and weather --

suspend fun SettingsStore.licensePlate(vin: String): String = licensePlate(vin, SettingsSnapshot.read(context))

fun SettingsStore.licensePlate(vin: String, p: Preferences): String =

    p[stringPreferencesKey("plate_$vin")] ?: ""

suspend fun SettingsStore.setLicensePlate(vin: String, value: String) {
    editTracked {
        val key = stringPreferencesKey("plate_$vin")
        if (value.isBlank()) it.remove(key) else it[key] = value.trim()
    }
}

suspend fun SettingsStore.lastServiceMiles(vin: String): Int? = lastServiceMiles(vin, SettingsSnapshot.read(context))

fun SettingsStore.lastServiceMiles(vin: String, p: Preferences): Int? = p[stringPreferencesKey("svc_last_$vin")]?.toIntOrNull()

suspend fun SettingsStore.setLastServiceMiles(vin: String, value: Int?) {
    editTracked { it.putOrRemove(stringPreferencesKey("svc_last_$vin"), value) }
}

suspend fun SettingsStore.serviceIntervalMiles(vin: String): Int? = serviceIntervalMiles(vin, SettingsSnapshot.read(context))

fun SettingsStore.serviceIntervalMiles(vin: String, p: Preferences): Int? = p[stringPreferencesKey("svc_interval_$vin")]?.toIntOrNull()

suspend fun SettingsStore.setServiceIntervalMiles(vin: String, value: Int?) {
    editTracked { it.putOrRemove(stringPreferencesKey("svc_interval_$vin"), value) }
}

suspend fun SettingsStore.lastVehicleVin(): String? = lastVehicleVin(SettingsSnapshot.read(context))

fun SettingsStore.lastVehicleVin(p: Preferences): String? = p[SettingsStore.Keys.LAST_VIN]

suspend fun SettingsStore.setLastVehicleVin(vin: String) {
    editTracked { it[SettingsStore.Keys.LAST_VIN] = vin }
}

/** User-defined display order of vehicles (by VIN). */
suspend fun SettingsStore.vehicleOrder(): List<String> = vehicleOrder(SettingsSnapshot.read(context))

fun SettingsStore.vehicleOrder(p: Preferences): List<String> =

    p[SettingsStore.Keys.ORDER]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()

suspend fun SettingsStore.setVehicleOrder(order: List<String>) {
    editTracked { it[SettingsStore.Keys.ORDER] = order.joinToString("\n") }
}

/**
 * Force the settings DataStore's first load now, on the warm-up thread: the first read parses the
 * file and would otherwise sit on the cold-start path; later reads come from memory.
 */
suspend fun SettingsStore.warmUp() {
    suspendRunCatching { SettingsSnapshot.read(context) }
}

/**
 * ONE Preferences snapshot for a caller reading many keys: each `data.first()` is a round trip on
 * the DataStore actor. Pass it to the `Preferences` overloads, which keep each key and default in one place.
 */
suspend fun SettingsStore.snapshot(): Preferences {
    StartupTrace.markIfStarting(StartupLabels.SETTINGS_SNAPSHOT_BEGIN)
    val prefs = SettingsSnapshot.read(context)
    StartupTrace.markIfStarting(StartupLabels.SETTINGS_SNAPSHOT_DONE)
    return prefs
}

/** Optional user-set photo URL per vehicle (empty = use the default gradient). */
suspend fun SettingsStore.imageUrl(vin: String): String? = imageUrl(vin, SettingsSnapshot.read(context))

fun SettingsStore.imageUrl(vin: String, p: Preferences): String? =

    p[stringPreferencesKey("img_$vin")]?.takeIf { it.isNotBlank() }

suspend fun SettingsStore.setImageUrl(vin: String, url: String) {
    editTracked {
        val key = stringPreferencesKey("img_$vin")
        if (url.isBlank()) it.remove(key) else it[key] = url.trim()
    }
}

/** Whether this car has already been given a bundled picture automatically (so clearing it is not undone). */
fun SettingsStore.autoPictureDone(vin: String, p: Preferences): Boolean = p[booleanPreferencesKey("auto_img_$vin")] == true

/** Records every auto-chosen picture in ONE tracked write, instead of two DataStore writes per car. */
internal suspend fun SettingsStore.setAutoPictures(found: Map<String, String>) {
    if (found.isEmpty()) return
    val touched = found.keys.flatMap { listOf("img_$it", "auto_img_$it") }.toSet()
    editTracked(touched) {
        found.forEach { (vin, url) ->
            it[stringPreferencesKey("img_$vin")] = url
            it[booleanPreferencesKey("auto_img_$vin")] = true
        }
    }
}

suspend fun SettingsStore.setAutoPictureDone(vin: String) {
    editTracked { it[booleanPreferencesKey("auto_img_$vin")] = true }
}

/**
 * Reads the per-seat heat/cool flags for [vin] (e.g. "seat_dh_$vin" for driver-heat), falling back
 * to the older per-axle flags, then to what [carCaps] says the car has, then a default.
 */
suspend fun SettingsStore.seatConfig(vin: String): SeatConfig =

    seatConfig(vin, SettingsSnapshot.read(context))

/** Takes a Preferences: thirteen keys per car would otherwise be thirteen DataStore round trips. */
fun SettingsStore.seatConfig(vin: String, p: Preferences, carCaps: SeatCapability? = null): SeatConfig =
    seatConfigFrom(p, vin, carCaps)

/** [seatConfig]'s body, readable without a store, so the fallback order is pinned by a plain test. */
internal fun seatConfigFrom(p: Preferences, vin: String, carCaps: SeatCapability? = null): SeatConfig {
    fun b(key: String): Boolean? = p[booleanPreferencesKey(key)]
    // Migration: older builds stored grouped front/rear flags.
    val oldFrontHeat = b("seat_fh_$vin")
    val oldFrontCool = b("seat_fc_$vin")
    val oldRearHeat = b("seat_rh_$vin")
    val oldRearCool = b("seat_rc_$vin")
    return SeatConfig(
        driverHeat = b("seat_dh_$vin") ?: oldFrontHeat ?: carCaps?.driverHeat ?: true,
        driverCool = b("seat_dc_$vin") ?: oldFrontCool ?: carCaps?.driverCool ?: false,
        passHeat = b("seat_ph_$vin") ?: oldFrontHeat ?: carCaps?.passHeat ?: true,
        passCool = b("seat_pc_$vin") ?: oldFrontCool ?: carCaps?.passCool ?: false,
        rearLeftHeat = b("seat_rlh_$vin") ?: oldRearHeat ?: carCaps?.rearLeftHeat ?: false,
        rearLeftCool = b("seat_rlc_$vin") ?: oldRearCool ?: carCaps?.rearLeftCool ?: false,
        rearRightHeat = b("seat_rrh_$vin") ?: oldRearHeat ?: carCaps?.rearRightHeat ?: false,
        rearRightCool = b("seat_rrc_$vin") ?: oldRearCool ?: carCaps?.rearRightCool ?: false,
        steeringWheel = b("seat_sw_$vin") ?: carCaps?.wheel ?: false,
    )
}

/** [field] is one of dh/dc/ph/pc/rlh/rlc/rrh/rrc. */
suspend fun SettingsStore.setSeatFlag(vin: String, field: String, value: Boolean) {
    editTracked { it[booleanPreferencesKey("seat_${field}_$vin")] = value }
}

fun SettingsStore.onboardingSeen(p: Preferences): Boolean = p[booleanPreferencesKey(PrefKeys.ONBOARDING_SEEN)] ?: false

/** True once a car has been through the feature-setup wizard. */
fun SettingsStore.isCarConfigured(vin: String, p: Preferences): Boolean = p[booleanPreferencesKey("car_configured_$vin")] ?: false

/** The first-run pages are done and every car in [vins] is set up, in ONE write so a kill can't land between them. */
suspend fun SettingsStore.finishOnboarding(vins: List<String>) {
    editTracked { prefs ->
        prefs[booleanPreferencesKey(PrefKeys.ONBOARDING_SEEN)] = true
        vins.forEach { prefs[booleanPreferencesKey("car_configured_$it")] = true }
    }
}

/** Every car in [vins] is set up, in one write (see [finishOnboarding]). */
suspend fun SettingsStore.setCarsConfigured(vins: List<String>) {
    if (vins.isEmpty()) return
    editTracked { prefs -> vins.forEach { prefs[booleanPreferencesKey("car_configured_$it")] = true } }
}

/**
 * The detail-pebble section order for [vin], reconciled against [DEFAULT_SECTIONS] so a section
 * added by an update still appears: "summary"/"controls" go first, others after their nearest default predecessor.
 */
suspend fun SettingsStore.sectionOrder(vin: String): List<String> =

    sectionOrder(vin, SettingsSnapshot.read(context))

fun SettingsStore.sectionOrder(vin: String, p: Preferences): List<String> {
    val saved = p[stringPreferencesKey("sections_$vin")]
        ?.split(",")?.filter { it.isNotBlank() }
    val valid = saved?.filter { it in DEFAULT_SECTIONS } ?: emptyList()
    if (valid.isEmpty()) return DEFAULT_SECTIONS
    val result = valid.toMutableList()
    val missing = DEFAULT_SECTIONS.filter { it !in result }
    val (lead, trail) = missing.partition { it == "summary" || it == "controls" }
    // Prepend any missing pinned-lead sections in order.
    lead.reversed().forEach { s -> result.add(0, s) }
    // Each other new section goes after its nearest preceding sibling (e.g. "ai" after "charge").
    for (section in trail) {
        val defIdx = DEFAULT_SECTIONS.indexOf(section)
        val predecessor = DEFAULT_SECTIONS.subList(0, defIdx).lastOrNull { it in result }
        val pos = if (predecessor != null) result.indexOf(predecessor) + 1 else result.size
        result.add(pos, section)
    }
    return result
}

suspend fun SettingsStore.setSectionOrder(vin: String, order: List<String>) {
    editTracked { it[stringPreferencesKey("sections_$vin")] = order.joinToString(",") }
}

/** Reads [key] as a comma-separated set, dropping empty segments so "" decodes to an empty set. */
private fun SettingsStore.csv(p: androidx.datastore.preferences.core.Preferences, key: String): Set<String> =

    p[stringPreferencesKey(key)]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

suspend fun SettingsStore.collapsedSections(vin: String): Set<String> = collapsedSections(vin, SettingsSnapshot.read(context))

fun SettingsStore.collapsedSections(vin: String, p: Preferences): Set<String> =

    csv(p, "collapsed_$vin")

/** Toggles [section] in [vin]'s collapsed set, read-modify-write in one transaction so no write is lost. */
suspend fun SettingsStore.setSectionCollapsed(vin: String, section: String, collapsed: Boolean) {
    editTracked {
        val set = csv(it, "collapsed_$vin").toMutableSet()
        if (collapsed) set.add(section) else set.remove(section)
        it[stringPreferencesKey("collapsed_$vin")] = set.joinToString(",")
    }
}

/**
 * On by default: on a device with Gemini Nano the AI features simply work, and on one without it the
 * setting means nothing (nothing AI is shown -- see UiState.aiActive). A person who turned it off,
 * here or on another device, has a stored value that wins.
 */
suspend fun SettingsStore.aiEnabled(): Boolean =
    SettingsSnapshot.read(context)[booleanPreferencesKey(PrefKeys.AI_ENABLED)] ?: true

suspend fun SettingsStore.setAiEnabled(value: Boolean) {
    editTracked { it[booleanPreferencesKey(PrefKeys.AI_ENABLED)] = value }
}

/** Whether to summarize each car automatically when the app opens or refreshes. Off until chosen. */
suspend fun SettingsStore.aiAutoSummarize(): Boolean =
    SettingsSnapshot.read(context)[booleanPreferencesKey(PrefKeys.AI_AUTO_SUMMARIZE)] ?: false

suspend fun SettingsStore.setAiAutoSummarize(value: Boolean) {
    editTracked { it[booleanPreferencesKey(PrefKeys.AI_AUTO_SUMMARIZE)] = value }
}

/** The single pebble pinned to the hotspot's secondary slot for [vin], or null if none
 *  selected. The primary slot ("controls") is hardcoded and never persisted here. */
suspend fun SettingsStore.hotspots(vin: String): String? = hotspots(vin, SettingsSnapshot.read(context))

fun SettingsStore.hotspots(vin: String, p: Preferences): String? {
    return p[stringPreferencesKey("hotspots_$vin")]?.takeIf { it.isNotBlank() }
}

suspend fun SettingsStore.setHotspots(vin: String, section: String?) {
    editTracked {
        val key = stringPreferencesKey("hotspots_$vin")
        it.putNonBlank(key, section)
    }
}

/** The user's hybrid/PHEV answer (the API only knows EV vs. gas); null = not confirmed, use the API guess. */
suspend fun SettingsStore.powertrain(vin: String): Powertrain? = powertrain(vin, SettingsSnapshot.read(context))

fun SettingsStore.powertrain(vin: String, p: Preferences): Powertrain? =

    p[stringPreferencesKey("ptrain_$vin")]
        ?.let { runCatching { Powertrain.valueOf(it) }.getOrNull() }

suspend fun SettingsStore.setPowertrain(vin: String, value: Powertrain) {
    editTracked { it[stringPreferencesKey("ptrain_$vin")] = value.name }
}


fun SettingsStore.surroundView(vin: String, p: Preferences): SurroundViewAccess? =
    p[stringPreferencesKey("surround_$vin")]
        ?.let { runCatching { SurroundViewAccess.valueOf(it) }.getOrNull() }

suspend fun SettingsStore.setSurroundView(vin: String, value: SurroundViewAccess) {
    editTracked { it[stringPreferencesKey("surround_$vin")] = value.name }
}

/** Whether Bluelink refused this car's surround-view request: the car's own answer that it does not take the photos. */
fun SettingsStore.surroundRefused(vin: String, p: Preferences): Boolean =
    p[booleanPreferencesKey("surround_refused_$vin")] ?: false

suspend fun SettingsStore.setSurroundRefused(vin: String, refused: Boolean) {
    editTracked { it[booleanPreferencesKey("surround_refused_$vin")] = refused }
}

// Global appearance setters; decoding happens once, in SettingsStore.appearance.
suspend fun SettingsStore.setThemeMode(mode: ThemeMode) {
    editTracked { it[SettingsStore.Keys.THEME] = mode.name }
}

suspend fun SettingsStore.setFontChoice(choice: FontChoice) {
    editTracked { it[SettingsStore.Keys.FONT] = choice.name }
}

suspend fun SettingsStore.setDynamicColor(enabled: Boolean) {
    putFlag(SettingsStore.Keys.DYNAMIC, enabled)
}

/** Whether a car's name and charge sit clear of its photo rather than over it. Null until the user chooses, so a cut-out defaults to clear. */
fun SettingsStore.textClearPhoto(vin: String, p: Preferences): Boolean? =
    p[stringPreferencesKey("text_clear_$vin")]?.toBooleanStrictOrNull()

suspend fun SettingsStore.setTextClearPhoto(vin: String, value: Boolean) {
    editTracked { it[stringPreferencesKey("text_clear_$vin")] = value.toString() }
}

/**
 * The head unit a person says their car has. Null until they choose, which reads as what the account says (the newer ccNC where it
 * says nothing: Kia, Europe, Canada).
 */
fun SettingsStore.headUnit(vin: String, p: Preferences): VehiclePlatform? =
    p[stringPreferencesKey("head_unit_$vin")]?.let { name -> VehiclePlatform.entries.firstOrNull { it.name == name } }

suspend fun SettingsStore.setHeadUnit(vin: String, value: VehiclePlatform?) {
    editTracked {
        val key = stringPreferencesKey("head_unit_$vin")
        if (value == null) it.remove(key) else it[key] = value.name
    }
}

/** What smart climate has learned for a car, kept with the synced settings. Null until it has learned anything. */
fun SettingsStore.climateModel(vin: String, p: Preferences): ClimateModel? =
    p[stringPreferencesKey("climate_model_$vin")]?.let { decodeClimateModel(it) }

/** What smart climate has learned for a car, as stored right now. */
suspend fun SettingsStore.climateModelNow(vin: String): ClimateModel? =
    climateModel(vin, SettingsSnapshot.read(context))

/** What smart comfort has learned for a car, kept with the synced settings. Null until it has learned anything. */
fun SettingsStore.comfortModel(key: String, p: Preferences): ComfortModel? =
    p[stringPreferencesKey("comfort_model_$key")]?.let { ComfortModel.decode(it) }



/** What smart comfort has learned for a car, as stored right now. */
suspend fun SettingsStore.comfortModelNow(key: String): ComfortModel? =
    comfortModel(key, SettingsSnapshot.read(context))

/** Learns the person's own comfort settings for a car on a kind of day, writes the result, and returns it. */
suspend fun SettingsStore.learnComfort(key: String, mode: SmartClimateMode, levels: IntArray): ComfortModel {
    // Read and written in ONE edit so simultaneous watch and phone answers both count.
    var next = ComfortModel()
    editTracked { prefs ->
        next = (comfortModel(key, prefs) ?: ComfortModel()).learn(mode, levels)
        prefs[stringPreferencesKey("comfort_model_$key")] = next.encode()
    }
    return next
}

/** Learns one feel answer for a car from what is stored, writes the result, and returns it. */
suspend fun SettingsStore.learnClimate(vin: String, ambientF: Int, deltaF: Int): ClimateModel {
    // Inside one edit, for the same reason as learnComfort: two answers at once both count.
    var next = ClimateModel()
    editTracked { prefs ->
        next = (climateModel(vin, prefs) ?: ClimateModel()).learn(ambientF, deltaF)
        prefs[stringPreferencesKey("climate_model_$vin")] = encodeClimateModel(next)
    }
    return next
}
