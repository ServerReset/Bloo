package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.climatePresets
import com.bloo.bluelink.data.collapsedSections
import com.bloo.bluelink.data.defaultClimatePreset
import com.bloo.bluelink.data.enabledShortcuts
import com.bloo.bluelink.data.hotspots
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.autoPictureDone
import com.bloo.bluelink.data.imageUrl
import com.bloo.bluelink.data.setAutoPictureDone
import com.bloo.bluelink.data.setAutoPictures
import com.bloo.bluelink.data.setImageUrl
import com.bloo.bluelink.data.lastServiceMiles
import com.bloo.bluelink.data.licensePlate
import com.bloo.bluelink.data.onboardingSeen
import com.bloo.bluelink.data.powertrain
import com.bloo.bluelink.data.surroundRefused
import com.bloo.bluelink.data.surroundView
import com.bloo.bluelink.data.seatConfig
import com.bloo.bluelink.data.sectionOrder
import com.bloo.bluelink.data.serviceIntervalMiles
import com.bloo.bluelink.data.snapshot
import com.bloo.bluelink.data.textClearPhoto
import com.bloo.bluelink.data.headUnit
import com.bloo.bluelink.data.climateModel
import com.bloo.bluelink.data.comfortModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.Shortcuts
import kotlinx.coroutines.withContext

/** The value [read] finds for each vehicle that has one, keyed by VIN. */
private inline fun <T : Any> List<Vehicle>.perCar(read: (vin: String) -> T?): Map<String, T> =
    mapNotNull { v -> read(v.vin)?.let { v.vin to it } }.toMap()

/** The value [read] finds for every vehicle, keyed by VIN. */
private inline fun <T> List<Vehicle>.perCarAll(read: (vin: String) -> T): Map<String, T> = associate { it.vin to read(it.vin) }

/**
 * Reads this device's per-car / per-tile config for [vehicles] from one [prefs] snapshot and
 * returns a UiState transform folding them in, plus the resolved shortcut set (needed outside the
 * copy to re-push launcher shortcuts).
 */
// Dispatchers.Default: climatePresets JSON-decodes each car's presets, and this runs on the Loading -> Garage
// transition frame (or a settings import), so it must stay off the main thread.
internal suspend fun AppViewModel.perCarConfig(
    vehicles: List<Vehicle>,
    prefs: androidx.datastore.preferences.core.Preferences,
): PerCarConfig = withContext(Dispatchers.Default) {
    // What the car's account says it has fills in for what the person hasn't set (Hyundai/Genesis US lists it).
    val seatConfigs = vehicles.associate { it.vin to settingsStore.seatConfig(it.vin, prefs, it.seatCapability) }
    val powertrains = vehicles.perCar { settingsStore.powertrain(it, prefs) }
    val surroundViews = vehicles.perCar { settingsStore.surroundView(it, prefs) }
    // Only the cars Bluelink refused are in the map; the rest read as not refused.
    val surroundRefused = vehicles.perCar { settingsStore.surroundRefused(it, prefs).takeIf { refused -> refused } }
    val sectionOrders = vehicles.perCarAll { settingsStore.sectionOrder(it, prefs) }
    val stored = vehicles.perCar { settingsStore.imageUrl(it, prefs) }
    // A car with no picture of its own gets the bundled one for its model and paint, once, when the account tells us both. It is
    // then an ordinary choice (kept, changeable, clearable), and a cleared one is not given back.
    val auto = autoPictures(vehicles.filter { it.vin !in stored }, prefs)
    val images = stored + auto
    val textClear = vehicles.perCar { settingsStore.textClearPhoto(it, prefs) }
    val headUnits = vehicles.perCar { settingsStore.headUnit(it, prefs) }
    val climateModels = vehicles.perCar { settingsStore.climateModel(it, prefs) }
    val comfortModels = vehicles.perCar { settingsStore.comfortModel(it, prefs) }
    val plates = vehicles.perCarAll { settingsStore.licensePlate(it, prefs) }.filterValues { it.isNotBlank() }
    val lastSvc = vehicles.perCar { settingsStore.lastServiceMiles(it, prefs) }
    val svcInterval = vehicles.perCar { settingsStore.serviceIntervalMiles(it, prefs) }
    val climatePresets = vehicles.perCarAll { settingsStore.climatePresets(it, prefs) }
    val firstRun = !settingsStore.onboardingSeen(prefs)
    // First open: all pebbles start expanded regardless of stored state.
    val collapsed = if (firstRun) emptySet()
    else vehicles.flatMap { v -> settingsStore.collapsedSections(v.vin, prefs).map { "${v.vin}:$it" } }.toSet()
    val hotspots = vehicles.perCar { settingsStore.hotspots(it, prefs) }
    val shortcutSet = settingsStore.enabledShortcuts(prefs)
    PerCarConfig(
        apply = {
            it.copy(
            )
        },
        shortcutSet = shortcutSet,
        imageUrls = images,
        collapsedPebbles = collapsed,
        seatConfigs = seatConfigs,
        learned = LearnedModels(climateModels, comfortModels),
        climatePresets = climatePresets,
        powertrains = powertrains,
        sectionOrders = sectionOrders,
        headUnits = headUnits,
        service = ServiceInfo(plates, lastSvc, svcInterval),
        hotspotSections = hotspots,
        surround = SurroundUi(surroundViews, surroundRefused),
        textClearPhotos = textClear,
    )
}

/**
 * Re-reads this device's local per-car config for the loaded vehicles and folds it into state, as
 * [loadGarageInner] does at startup; no network call.
 */
internal suspend fun AppViewModel.refreshLocalCarConfig() {
    // One Preferences read for every per-car setting; see SettingsStore.snapshot().
    val prefs = settingsStore.snapshot()
    val vehicles = _vehicles.value
    if (vehicles.isEmpty()) return
    StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_PREFS_APPLIED)
    val cfg = perCarConfig(vehicles, prefs)
    StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_PER_CAR_CONFIG_DONE)
    _imageUrls.value = cfg.imageUrls
    _collapsedPebbles.value = cfg.collapsedPebbles
    _seatConfigs.value = cfg.seatConfigs
    _learned.value = cfg.learned
    _climatePresets.value = cfg.climatePresets
    _powertrains.value = cfg.powertrains
    _sectionOrders.value = cfg.sectionOrders
    _headUnitChoices.value = cfg.headUnits
    _serviceInfo.value = cfg.service
    _textClearPhotos.value = cfg.textClearPhotos
    _shortcutSet.value = cfg.shortcutSet
    _hotspotSections.value = cfg.hotspotSections
    _surround.value = cfg.surround
    _state.update { cfg.apply(it) }
    // Also re-push launcher shortcuts, as loadGarageInner does, so imported changes reach the app-icon menu.
    Shortcuts.refresh(getApplication(), vehicles, cfg.shortcutSet)
}

/**
 * Seeds [UiState.defaultClimatePresets] from the current vehicle list. Runs per garage load, not
 * inside the once-per-process [bootstrapDriveSync], which can run before any vehicle exists.
 */
internal suspend fun AppViewModel.seedDefaultClimatePresets() {
    val vehicles = _vehicles.value
    if (vehicles.isEmpty()) return
    // One Preferences read, not one per car: this is on the cold-start critical path.
    val prefs = settingsStore.snapshot()
    val presets = vehicles.associate { v ->
        v.vin to (settingsStore.defaultClimatePreset(v.vin, prefs) ?: "smart")
    }
    _defaultClimatePresets.value = presets
}

/** The bundled picture for each of [vehicles] that has not been given one before and whose model and colour match one; saved as it is chosen. */
private suspend fun AppViewModel.autoPictures(
    vehicles: List<Vehicle>,
    prefs: androidx.datastore.preferences.core.Preferences,
): Map<String, String> {
    val todo = vehicles.filter { it.colour != null && !settingsStore.autoPictureDone(it.vin, prefs) }
    if (todo.isEmpty()) return emptyMap()
    val pictures = CarPictures.all(getApplication())
    val found = todo.mapNotNull { v -> matchCarPicture(v.model, v.name, v.colour, pictures)?.let { v.vin to it.url } }.toMap()
    found.forEach { (_, url) ->
        AppLog.log("Picture chosen for a car from its model and colour: ${url.substringAfterLast('/')}")
    }
    // One write for all of them: this used to be two DataStore writes per car on the cold-start path.
    settingsStore.setAutoPictures(found)
    return found
}
