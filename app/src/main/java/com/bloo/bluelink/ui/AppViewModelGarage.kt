package com.bloo.bluelink.ui

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.VehiclePlatform

import com.bloo.bluelink.data.Powertrain

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Screen

import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import android.app.Application
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.defaultClimatePreset
import com.bloo.bluelink.data.isCarConfigured
import com.bloo.bluelink.data.lastVehicleVin
import com.bloo.bluelink.data.onboardingSeen
import com.bloo.bluelink.data.snapshot
import com.bloo.bluelink.data.vehicleOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.uicommon.content
import com.bloo.bluelink.suspendRunCatching

// --- Garage loading, cached publish, and per-car config seeding --

/**
 * Result of [perCarConfig]: a UiState transform folding in the config fields, plus the shortcut set
 * the caller needs for [Shortcuts.refresh].
 */
internal class PerCarConfig(
    val apply: (UiState) -> UiState,
    val shortcutSet: Set<String>?,
    /** The photo map, published to its own flow by the callers rather than copied into UiState. */
    val imageUrls: Map<String, String>,
    /** Collapsed pebble keys, same arrangement as [imageUrls]. */
    val collapsedPebbles: Set<String>,
    /** Seat heat/cool config per VIN, same arrangement again. */
    val seatConfigs: Map<String, com.bloo.bluelink.data.SeatConfig>,
    /** Learned climate/comfort models, same arrangement again. */
    val learned: LearnedModels,
    /** Saved climate presets per VIN, same arrangement again. */
    val climatePresets: Map<String, List<com.bloo.bluelink.data.ClimatePreset>>,
    /** Powertrain per VIN, same arrangement again. */
    val powertrains: Map<String, com.bloo.bluelink.data.Powertrain>,
    /** Pebble order per VIN, same arrangement again. */
    val sectionOrders: Map<String, List<String>>,
    /** Pinned pebble per VIN, same arrangement again. */
    val hotspotSections: Map<String, String?>,
    /** Photo text-clear flag per VIN, same arrangement again. */
    val textClearPhotos: Map<String, Boolean>,
    /** Surround access/refusal, same arrangement again. */
    val surround: SurroundUi,
    /** Head-unit override per VIN, same arrangement again. */
    val headUnits: Map<String, com.bloo.bluelink.data.VehiclePlatform>,
    /** Service data per VIN, same arrangement again. */
    val service: ServiceInfo,
)

/** Full garage (re)load in [launchBusy]: shows [UiState.loading]; a thrown exception becomes a snackbar. */
fun AppViewModel.loadGarage() = launchBusy { loadGarageInternal() }

/**
 * Re-entrancy gate around [loadGarageInner], so only one garage load runs at a time (e.g. login finishing alongside a
 * pull-to-refresh).
 */
internal suspend fun AppViewModel.loadGarageInternal() {
    if (loadingGarage) return
    loadingGarage = true
    try {
        PerfMonitor.span("garage.load", thresholdMs = 16) { loadGarageInner() }
    } finally {
        loadingGarage = false
    }
}

/** Whether there is a validated internet network, to tell a real API/auth failure from no connection. */
private fun AppViewModel.isDeviceOnline(): Boolean {
    val cm = getApplication<Application>()
        .getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        ?: return true
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
    return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

/** Publishes the last-known garage from disk before the network fetch; it stays if the fetch fails. */
private suspend fun AppViewModel.publishCachedGarage() {
    if (_state.value.screen != Screen.Loading) return
    val cached = suspendRunCatching { snapshotStore.current() }.getOrNull() ?: return
    if (cached.vehicles.isEmpty()) return
    val cachedVehicles = cached.vehicles.map { it.toVehicle() }
    val prefs = settingsStore.snapshot()
    if (resolveScreen(cachedVehicles, prefs) != Screen.Garage) return
    val cfg = perCarConfig(cachedVehicles, prefs)
    val lastVin = settingsStore.lastVehicleVin(prefs)
    val index = cachedVehicles.indexOfFirst { it.vin == lastVin }.let { if (it < 0) 0 else it }
    val defaultPresets = cachedVehicles.associate { v ->
        v.vin to (settingsStore.defaultClimatePreset(v.vin, prefs) ?: "smart")
    }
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
    _vehicles.value = cachedVehicles
    // Outside the update: MutableStateFlow.update may retry its block on a CAS race.
    _defaultClimatePresets.value = defaultPresets
    _state.update {
        cfg.apply(it).copy(
            screen = Screen.Garage,
            garageLoadError = null,
        )
    }
    _currentIndex.value = index
    AppLog.log("⚡ Cached garage shown before the network: ${cachedVehicles.size} vehicle(s)")
}

suspend fun AppViewModel.loadGarageInner() {
    logStartup("loadGarageInner: started")
    // Fire-and-forget, parallel to the vehicle fetch.
    refreshDeviceLocation()
    StartupTrace.markIfStarting(
        "loadGarageInner: refreshDeviceLocation() dispatched (repos=${repos.size})",
    )
    // Started once per app open; no explicit stop, the subscription dies with the process.
    beginLiveDeviceLocation()
    StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_LIVE_LOCATION_STARTED)
    // The fetch is a network round trip that would otherwise gate the garage behind Screen.Loading; the cached list is on
    // disk (see publishCachedGarage).
    publishCachedGarage()
    // Merge vehicles from every signed-in brand; one brand failing must not hide the others.
    // Failures are tracked apart from "zero vehicles" so an API failure never reads as signed out.
    var lastError: String? = null
    // .toList() first: the loop suspends, and logout()/repoFor() may mutate `repos` meanwhile
    // (ConcurrentModificationException). A snapshot also keeps a mid-load sign-out's vehicles out.
    val vehiclesFetchStartedAt = System.currentTimeMillis()
    val failedBrands = mutableListOf<Brand>()
    val answered = repos.entries.toList().flatMap { (brand, r) ->
        suspendRunCatching {
            // Cold-start diagnostic: separates statusMutex wait from r.vehicles() itself.
            val lockWaitStartedAt = System.currentTimeMillis()
            statusMutex.withLock {
                val lockWaitMs = System.currentTimeMillis() - lockWaitStartedAt
                if (lockWaitMs > 200) {
                    AppLog.log("loadGarageInner: waited ${lockWaitMs}ms for statusMutex before fetching vehicles")
                }
                r.vehicles()
            }
        }.getOrElse { e ->
            // Malformed responses (see ResponseFraming) get a readable message instead of okio's parser text; this is for when
            // the API layer's one retry also fails.
            val msg = com.bloo.bluelink.data.ResponseFraming.userMessage(e)
                ?: e.message
                ?: "Couldn't load vehicles"
            AppLog.log("⚠ $msg")
            lastError = msg
            failedBrands += brand
            emptyList()
        }
    }
    // When some brand answered, a failed brand keeps its on-screen cars, so one timeout does not drop them from the saved
    // list widgets and workers read. When none answered, the empty path below keeps everything.
    val fetched = if (answered.isEmpty()) answered
    else answered + failedBrands.flatMap { b -> _vehicles.value.filter { it.brand == b } }
    logStartup(
        "loadGarageInner: vehicle list fetched in " +
            "${System.currentTimeMillis() - vehiclesFetchStartedAt}ms: ${fetched.size} vehicle(s)",
    )
    if (fetched.isEmpty()) {
        // Bootstrap Drive sync even on an empty/failed cold start; it is idempotent, so the later call is a no-op.
        bootstrapDriveSync()
        StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_PUBLISHING_EMPTY)
        _state.update {
            it.copy(
                // GarageScreen folds the status card in as a pager page.
                screen = Screen.Garage,
                garageLoadError = lastError,
                garageLoadOffline = lastError != null && !isDeviceOnline(),
            )
        }
        return
    }
    // One Preferences read for every per-car setting, taken after the network work so it is not stale.
    val snapshotStartedAt = System.currentTimeMillis()
    val prefs = settingsStore.snapshot()
    val snapshotMs = System.currentTimeMillis() - snapshotStartedAt
    if (snapshotMs > 500) {
        logStartup("loadGarageInner: settingsStore.snapshot() took ${snapshotMs}ms")
    }
    val vehicles = applyOrder(fetched, settingsStore.vehicleOrder(prefs))
    // The per-car/per-tile config fields, shared with refreshLocalCarConfig via perCarConfig.
    StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_PREFS_APPLIED)
    val cfg = perCarConfig(vehicles, prefs)
    StartupTrace.markIfStarting(StartupLabels.LOAD_GARAGE_PER_CAR_CONFIG_DONE)
    // All three read the same prefs snapshot rather than re-fetching the DataStore per vehicle.
    val lastVin = settingsStore.lastVehicleVin(prefs)
    val index = vehicles.indexOfFirst { it.vin == lastVin }.let { if (it < 0) 0 else it }
    val screen = resolveScreen(vehicles, prefs)
    // Folded into this update to avoid an extra recomposition at the Loading-to-Garage flip.
    val defaultPresets = vehicles.associate { v -> v.vin to (settingsStore.defaultClimatePreset(v.vin, prefs) ?: "smart") }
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
    _vehicles.value = vehicles
    _defaultClimatePresets.value = defaultPresets
    _state.update {
        // Shared config first, then the fields only the full garage load owns.
        cfg.apply(it).copy(
            screen = screen,
            // A brand that failed while others answered still says so (its cars are kept above), not silently.
            garageLoadError = lastError,
        )
    }
    // Startup breadcrumb: CrashActivity's report includes the AppLog tail, so this shows whether the garage was reached.
    AppLog.log("✓ Garage loaded: ${vehicles.size} vehicle(s), screen=$screen")
    // The cached status is on screen, so an auto-summary on open can be written now.
    vehicles.forEach { autoSummarize(it) }
    val shortcutSet = cfg.shortcutSet
    // Restores the last-selected car (currentIndex is its own flow).
    _currentIndex.value = index
    // Disk write for the whole garage.
    snapshotStore.saveVehiclesKeepingStatus(vehicles.map {
        snapshotOf(
            it, null, _state.value, location = _locations.value[it.vin],
            seatConfig = _seatConfigs.value[it.vin], comfortModel = _learned.value.comfort[it.vin],
            service = _serviceInfo.value,
        )
    })
    // One-time: start the Drive auto-sync bootstrap and collector (seedDefaultClimatePresets is folded into the update).
    bootstrapDriveSync()
    // Off the main thread: ShortcutManagerCompat does a synchronous binder round trip per call.
    viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        runCatching { Shortcuts.refresh(getApplication(), vehicles, shortcutSet) }
    }
    tryRunPendingShortcut()
    // Defer status fetching while locked, so it does not jank the lock-away blur.
    val currentLocked = _locked.value
    if (!currentLocked) {
        logStartup("loadGarageInner: fetching status for ${vehicles[index].name} (current car)")
        ensureStatus(vehicles[index], logStartupTiming = true)
        viewModelScope.launch {
            vehicles.forEachIndexed { i, v -> if (i != index) ensureStatus(v) }
        }
        prefetchCardWeather(vehicles)
    } else {
        // Locked session: defer status fetching until after unlock animation completes.
        logStartup("loadGarageInner: locked, deferring status fetch until unlock")
        deferredStatusLoad = true
    }
}

/**
 * Picks the landing screen for a signed-in session: [firstRunScreen] on a first-run device, [Screen.CarSetup] for an
 * uncovered vehicle, else the garage.
 */
internal suspend fun AppViewModel.resolveScreen(
    vehicles: List<Vehicle>,
    prefs: androidx.datastore.preferences.core.Preferences,
    firstRunScreen: Screen = Screen.Onboarding,
): Screen {
    val firstRun = !settingsStore.onboardingSeen(prefs)
    val unconfiguredVins = vehicles.filter { !settingsStore.isCarConfigured(it.vin, prefs) }.map { it.vin }
    return when {
        firstRun -> firstRunScreen
        unconfiguredVins.isNotEmpty() -> Screen.CarSetup(unconfiguredVins)
        else -> Screen.Garage
    }
}
