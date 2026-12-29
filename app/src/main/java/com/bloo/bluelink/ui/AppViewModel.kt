package com.bloo.bluelink.ui

import com.bloo.uicommon.Pebble

import com.bloo.bluelink.data.SurroundViewAccess

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.UpdateInfo

import com.bloo.bluelink.data.RemoteAction

import com.bloo.uicommon.ToastKind

import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import android.app.Application
import androidx.compose.runtime.Stable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.CanadaRepository
import com.bloo.bluelink.data.CredentialStore
import com.bloo.bluelink.data.Credentials
import com.bloo.bluelink.data.KiaRepository
import com.bloo.bluelink.data.SessionStore
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.StatusCache
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleRepository
import com.bloo.bluelink.data.ClimateModel
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateSync
import com.bloo.bluelink.data.ComfortModel
import com.bloo.bluelink.data.Powertrain
import com.bloo.bluelink.data.VehiclePlatform
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.SyncMerge
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.setSettingsMode
import com.bloo.bluelink.data.snapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.autolock.AutoLockController
import com.bloo.bluelink.autolock.AutoLockEvalState
import com.bloo.bluelink.data.Ai
import com.bloo.bluelink.data.BlueLinkGate
import com.bloo.bluelink.data.IntentModel
import com.bloo.bluelink.data.LearnedSettings
import com.bloo.bluelink.data.LogLevel
import com.bloo.bluelink.data.repositoryFor
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.wear.PhoneWatchSyncService
import kotlinx.coroutines.sync.Mutex


/** A transient line for the toast layer, with how it should read. */
data class UiMessage(val text: String, val kind: ToastKind = ToastKind.ERROR)

/** Per-car service data: plate, miles at the last service, and the service interval. */
data class ServiceInfo(
    val plates: Map<String, String> = emptyMap(),
    val lastService: Map<String, Int> = emptyMap(),
    val interval: Map<String, Int> = emptyMap(),
)

/** On-device AI state: what is running and the summaries it wrote, per VIN ("search" is a pseudo-VIN). */
data class AiSlices(
    val summaries: Map<String, String> = emptyMap(),
    val busy: Set<String> = emptySet(),
    /** The answer to the last free-form question, shown in the search card. */
    val reply: String? = null,
)

/** What the app has learned per car: climate temperature bias and seat/wheel comfort. */
data class LearnedModels(
    val climate: Map<String, ClimateModel> = emptyMap(),
    val comfort: Map<String, ComfortModel> = emptyMap(),
)

/** This device's place in the Drive-sync registry. */
data class SyncIdentity(
    val primaryId: String? = null,
    val deviceId: String? = null,
    val deviceName: String = "",
)

/** The Drive-sync status the UI shows. */
data class SyncStatus(
    val uri: String? = null,
    val lastSyncMs: Long = 0L,
    val error: String? = null,
    val wifiOnly: Boolean = true,
)

/** Learned models and the pinned-pebble choice, kept together for the aggregate. */
private data class MiscUi(
    val learned: LearnedModels,
    val hotspots: Map<String, String?>,
    val textClear: Map<String, Boolean>,
    val surround: SurroundUi,
    val headUnits: Map<String, VehiclePlatform>,
)

/** Saved climate presets and the default one, kept together for the aggregate. */
private data class ClimateUi(
    val presets: Map<String, List<ClimatePreset>>,
    val defaultPresets: Map<String, String>,
)

/** The sync registry, this device's identity and the sync status, kept together for the aggregate. */
private data class SyncUi(
    val devices: List<SyncMerge.SyncDevice>,
    val identity: SyncIdentity,
    val status: SyncStatus,
)

/** Surround-view access and refusal, per VIN. */
data class SurroundUi(
    val access: Map<String, com.bloo.bluelink.data.SurroundViewAccess> = emptyMap(),
    val refused: Map<String, Boolean> = emptyMap(),
)

/** The aggregate's slower-moving config slices, grouped so one combine can carry them all. */
private data class UiConfig(
    val misc: MiscUi,
    val climate: ClimateUi,
    val powertrains: Map<String, Powertrain>,
    val sync: SyncUi,
    val sectionOrders: Map<String, List<String>>,
)

/** The in-app update surface's booleans, kept together now that they own a flow. */
data class UpdateProgress(
    val tileDismissed: Boolean = false,
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val installing: Boolean = false,
    val apkReady: Boolean = false,
)

/** The aggregate's non-base slices, grouped so one combine can carry them all. */
private data class UiExtras(
    val names: Map<String, String>,
    val weather: WeatherSlices,
    val update: UpdateInfo?,
    val collapsed: Set<String>,
    val history: Map<String, List<RemoteAction>>,
)

/**
 * Skippability is ALL-or-nothing per call site: one unstable parameter makes the whole composable
 * non-skippable, no matter how stable the rest are.
 */

/** Delay before the launch-time Drive sync starts, so it does not compete with the current car's cold-start fetch. */
internal const val DRIVE_SYNC_COLD_START_DELAY_MS = 3_000L

@Stable
class AppViewModel(app: Application) : AndroidViewModel(app) {
    // Set before any other property, so timing logs measure from the constructor's first instant.
    internal val coldStartAt = System.currentTimeMillis()

    /** Startup-only: "+Nms since app start" stops meaning anything once the app has been in use. */
    internal fun logStartup(message: String) {
        AppLog.log("$message (+${System.currentTimeMillis() - coldStartAt}ms)")
        // Same breadcrumb on the startup trace, so one logcat filter interleaves all startup phases.
        StartupTrace.markIfStarting(message)
    }

    // Each store is timed: the ViewModel is built on the main thread ahead of setContent, so constructor work is on the
    // critical path to the first frame.
    internal val store = StartupTrace.trace(StartupLabels.SESSION_STORE_CONSTRUCTED) { SessionStore(app) }

    internal val settingsStore = StartupTrace.trace(StartupLabels.SETTINGS_STORE_CONSTRUCTED) { SettingsStore(app) }

    internal val credentialStore = StartupTrace.trace(StartupLabels.CREDENTIAL_STORE_CONSTRUCTED) { CredentialStore(app) }

    internal val snapshotStore = StartupTrace.trace(StartupLabels.SNAPSHOT_STORE_CONSTRUCTED) { SnapshotStore(app) }

    internal val statusCache = StartupTrace.trace(StartupLabels.STATUS_CACHE_CONSTRUCTED) { StatusCache(app) }

    internal val ai = StartupTrace.trace(StartupLabels.AI_CONSTRUCTED) { Ai(app) }
    /** Gemini Nano (Prompt API) for reading a free-form request into an intent; created here so it lives as long as the app. */
    internal val intents = IntentModel()

    // One repository per signed-in brand (any mix of brands can be active).
    internal val repos = mutableMapOf<Brand, VehicleRepository>()

    /** How many busy operations ([launchBusy]) are in flight: the spinner stays up until the LAST of them ends. */
    internal val busyCount = java.util.concurrent.atomic.AtomicInteger(0)

    internal fun repoFor(brand: Brand): VehicleRepository =
        repos.getOrPut(brand) { repositoryFor(brand, store, credentialStore) }

    internal fun kiaRepo(): KiaRepository = repoFor(Brand.KIA) as KiaRepository

    internal fun canadaRepo(brand: Brand): CanadaRepository = repoFor(brand) as CanadaRepository

    internal fun repoFor(v: Vehicle): VehicleRepository = repoFor(v.brand)

    @Volatile
    internal var loadingGarage = false

    /** A pending app-icon shortcut (vin to command) awaiting the garage to load. */
    @Volatile
    internal var pendingShortcut: Pair<String, String>? = null

    /** One-shot: has [refreshLiveChargeBar] forgotten this process's live-charge dismissals yet? See that function. */
    @Volatile
    internal var liveChargeDismissalsResetThisSession = false

    /** True during garage load if a lock screen will show, deferring status fetches until unlock to avoid blur-animation jank. */
    @Volatile
    internal var deferredStatusLoad = false


    internal val _state = MutableStateFlow(UiState())

    /**
     * The phone's own live position, split out of [UiState]: it changes every few seconds while
     * moving, and each change used to re-emit the whole 82-field state (invalidating every
     * derivedStateOf that reads it). Readers collect this flow directly.
     */
    internal val _deviceLocation = MutableStateFlow<com.bloo.bluelink.data.GeoLocation?>(null)
    val deviceLocation: StateFlow<com.bloo.bluelink.data.GeoLocation?> = _deviceLocation.asStateFlow()

    /** A status fetch that surfaces errors is in flight (drives the spinner); its own flow for the same reason. */
    internal val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    /** Settings' own pull is running (see refreshSettings). */
    internal val _settingsRefreshing = MutableStateFlow(false)
    val settingsRefreshing: StateFlow<Boolean> = _settingsRefreshing.asStateFlow()

    /** The cars such a fetch is running for, so a car's own page shows only its own. */
    internal val _refreshingVins = MutableStateFlow<Set<String>>(emptySet())
    val refreshingVins: StateFlow<Set<String>> = _refreshingVins.asStateFlow()

    /** Service info per VIN; its own flow. */
    internal val _serviceInfo = MutableStateFlow(ServiceInfo())
    val serviceInfo: StateFlow<ServiceInfo> = _serviceInfo.asStateFlow()

    /** On-device AI state; its own flow. */
    internal val _ai = MutableStateFlow(AiSlices())
    val aiSlices: StateFlow<AiSlices> = _ai.asStateFlow()

    /** Signed-in accounts (one per brand); its own flow. */
    internal val _accounts = MutableStateFlow<List<com.bloo.bluelink.data.Credentials>>(emptyList())
    val accounts: StateFlow<List<com.bloo.bluelink.data.Credentials>> = _accounts.asStateFlow()

    /** Which launcher shortcuts are enabled (null = never customised); its own flow. */
    internal val _shortcutSet = MutableStateFlow<Set<String>?>(null)
    val shortcutSet: StateFlow<Set<String>?> = _shortcutSet.asStateFlow()

    /** The transient toast line; its own flow, so a toast does not re-emit every UI slice. */
    internal val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    internal fun postMessage(text: String, kind: ToastKind = ToastKind.ERROR) {
        _message.value = UiMessage(text, kind)
    }

    /** Per-VIN time of the last status read; its own flow so a fetch does not re-emit every UI slice. */
    internal val _lastFetched = MutableStateFlow<Map<String, Long>>(emptyMap())
    val lastFetched: StateFlow<Map<String, Long>> = _lastFetched.asStateFlow()

    /** Command keys the car is being polled for; its own flow, like the rest. */
    internal val _awaitingCar = MutableStateFlow<Set<String>>(emptySet())
    val awaitingCar: StateFlow<Set<String>> = _awaitingCar.asStateFlow()

    /** Command keys in flight ("vin:action"); its own flow, like the rest. */
    internal val _pending = MutableStateFlow<Set<String>>(emptySet())
    val pending: StateFlow<Set<String>> = _pending.asStateFlow()

    /** True while the Activity is on screen; the live Drive-sync poll only runs then. Set from MainActivity. */
    internal val appForeground = MutableStateFlow(false)

    /**
     * Live vehicle status, its own flow. [state] is the compatibility aggregate below, so an
     * unmigrated reader still works; a migrated one skips re-reading the whole UiState.
     */
    internal val _statuses = MutableStateFlow<Map<String, VehicleStatus>>(emptyMap())
    val statuses: StateFlow<Map<String, VehicleStatus>> = _statuses.asStateFlow()

    /** Simple/advanced settings mode, read straight from the store; every pebble asks for it. */
    val settingsMode: StateFlow<String> =
        settingsStore.settingsModeFlow.stateIn(viewModelScope, SharingStarted.Eagerly, _state.value.settingsMode)

    /** The car's last-known position per VIN; its own flow for the same reason. */
    internal val _locations = MutableStateFlow<Map<String, com.bloo.bluelink.data.GeoLocation>>(emptyMap())
    val locations: StateFlow<Map<String, com.bloo.bluelink.data.GeoLocation>> = _locations.asStateFlow()

    /** Car photo URL per VIN; its own flow for the same reason. */
    internal val _imageUrls = MutableStateFlow<Map<String, String>>(emptyMap())
    val imageUrls: StateFlow<Map<String, String>> = _imageUrls.asStateFlow()

    /** What each car's climate controls currently show, per VIN; its own flow too. */
    internal val _climateSync = MutableStateFlow<Map<String, ClimateSync>>(emptyMap())
    val climateSync: StateFlow<Map<String, ClimateSync>> = _climateSync.asStateFlow()

    /** The garage's car list; its own flow. */
    internal val _vehicles = MutableStateFlow<List<Vehicle>>(emptyList())
    val vehicles: StateFlow<List<Vehicle>> = _vehicles.asStateFlow()

    /** Reverse-geocoded place name per VIN; its own flow. */
    internal val _placeNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val placeNames: StateFlow<Map<String, String>> = _placeNames.asStateFlow()

    /** The compact form of the same place (street + ZIP), per VIN; its own flow. */
    internal val _placeZips = MutableStateFlow<Map<String, String>>(emptyMap())
    val placeZips: StateFlow<Map<String, String>> = _placeZips.asStateFlow()

    /** Home, per-car and phone weather; declared before [state] because its initial value reads them. */
    internal val _weather = MutableStateFlow(WeatherSlices())
    internal val weatherSlices: StateFlow<WeatherSlices> = _weather.asStateFlow()

    /** The newer build on offer, if any; its own flow. */
    internal val _updateAvailable = MutableStateFlow<UpdateInfo?>(null)
    val updateAvailable: StateFlow<UpdateInfo?> = _updateAvailable.asStateFlow()

    /** The update flow's booleans (checking, downloading, installing, APK ready, tile dismissed). */
    internal val _updateProgress = MutableStateFlow(UpdateProgress())
    val updateProgress: StateFlow<UpdateProgress> = _updateProgress.asStateFlow()

    /** A busy operation is in flight (the launch-busy counter is above zero); its own flow. */
    internal val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /** The app-lock gate; its own flow. */
    internal val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /** Collapsed pebble keys ("vin:section"); its own flow. */
    internal val _collapsedPebbles = MutableStateFlow<Set<String>>(emptySet())
    val collapsedPebbles: StateFlow<Set<String>> = _collapsedPebbles.asStateFlow()

    /** Per-VIN seat heat/cool configuration; its own flow. */
    internal val _seatConfigs = MutableStateFlow<Map<String, SeatConfig>>(emptyMap())
    val seatConfigs: StateFlow<Map<String, SeatConfig>> = _seatConfigs.asStateFlow()

    /** Recent remote commands per VIN; its own flow (it changes on every command). */
    internal val _remoteActionHistory = MutableStateFlow<Map<String, List<RemoteAction>>>(emptyMap())
    val remoteActionHistory: StateFlow<Map<String, List<RemoteAction>>> = _remoteActionHistory.asStateFlow()

    /** Learned climate and comfort models; its own flow, written whenever the app learns. */
    internal val _learned = MutableStateFlow(LearnedModels())
    val learned: StateFlow<LearnedModels> = _learned.asStateFlow()

    /** Head-unit generation override per VIN; its own flow. */
    internal val _headUnitChoices = MutableStateFlow<Map<String, VehiclePlatform>>(emptyMap())
    val headUnitChoices: StateFlow<Map<String, VehiclePlatform>> = _headUnitChoices.asStateFlow()

    /** Saved climate presets per VIN; its own flow. */
    internal val _climatePresets = MutableStateFlow<Map<String, List<ClimatePreset>>>(emptyMap())
    val climatePresets: StateFlow<Map<String, List<ClimatePreset>>> = _climatePresets.asStateFlow()

    /** The preset the one-tap Start button uses, per VIN; its own flow. */
    internal val _defaultClimatePresets = MutableStateFlow<Map<String, String>>(emptyMap())
    val defaultClimatePresets: StateFlow<Map<String, String>> = _defaultClimatePresets.asStateFlow()

    /** Pebble order per VIN; its own flow. */
    internal val _sectionOrders = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val sectionOrders: StateFlow<Map<String, List<String>>> = _sectionOrders.asStateFlow()

    /** Surround-view access choice and refusal per VIN; its own flow. */
    internal val _surround = MutableStateFlow(SurroundUi())
    val surroundUi: StateFlow<SurroundUi> = _surround.asStateFlow()

    /** "Float the photo clear of the text" per VIN; its own flow. */
    internal val _textClearPhotos = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val textClearPhotos: StateFlow<Map<String, Boolean>> = _textClearPhotos.asStateFlow()

    /** Pinned secondary pebble per VIN; its own flow. */
    internal val _hotspotSections = MutableStateFlow<Map<String, String?>>(emptyMap())
    val hotspotSections: StateFlow<Map<String, String?>> = _hotspotSections.asStateFlow()

    /** User-confirmed powertrain per VIN; its own flow. */
    internal val _powertrains = MutableStateFlow<Map<String, Powertrain>>(emptyMap())
    val powertrains: StateFlow<Map<String, Powertrain>> = _powertrains.asStateFlow()

    /** The Drive-sync device registry, as the UI shows it; its own flow. */
    internal val _syncDevices = MutableStateFlow<List<SyncMerge.SyncDevice>>(emptyList())
    val syncDevices: StateFlow<List<SyncMerge.SyncDevice>> = _syncDevices.asStateFlow()

    /** This device's id/name and the primary's id; its own flow. */
    internal val _syncIdentity = MutableStateFlow(SyncIdentity())
    val syncIdentity: StateFlow<SyncIdentity> = _syncIdentity.asStateFlow()

    /** Where the sync file is and how the last pass went; its own flow. */
    internal val _syncStatus = MutableStateFlow(SyncStatus())

    /** The aggregate the UI still consumes: every slice that has not been migrated yet. */
    val state: StateFlow<UiState> = combine(
        // Two holders because the typed combine overloads stop at five flows: the base slices,
        // then the extras, paired; then the remaining five flows.
        combine(
            combine(_state, _statuses, _locations, _imageUrls, _vehicles) { base, st, loc, img, cars ->
                base.copy(statuses = st, locations = loc, imageUrls = img, vehicles = cars)
            },
            combine(_placeNames, _weather, _updateAvailable, _collapsedPebbles, _remoteActionHistory) { names, wx, up, collapsed, history ->
                UiExtras(names, wx, up, collapsed, history)
            },
        ) { agg, ex -> agg to ex },
        // The config slices in one holder: five flows is the typed combine's limit, and keeping
        // them together keeps the outer combine a two-flow one.
        combine(
            combine(_learned, _hotspotSections, _textClearPhotos, _surround, _headUnitChoices) { l, h, t, sv, hu -> MiscUi(l, h, t, sv, hu) },
            combine(_climatePresets, _defaultClimatePresets) { p, d -> ClimateUi(p, d) },
            _powertrains,
            combine(_syncDevices, _syncIdentity, _syncStatus) { d, i, st -> SyncUi(d, i, st) },
            _sectionOrders,
        ) { misc, climate, power, sync, orders ->
            UiConfig(misc, climate, power, sync, orders)
        },
        _updateProgress,
        _loading,
        _locked,
    ) { (agg, ex), cfg, up, load, lockedNow ->
        agg.copy(
            placeNames = ex.names, homeWeather = ex.weather.home, carWeather = ex.weather.car,
            phoneWeather = ex.weather.phone, updateAvailable = ex.update, collapsedPebbles = ex.collapsed,
            remoteActionHistory = ex.history, climateModels = cfg.misc.learned.climate, comfortModels = cfg.misc.learned.comfort,
            hotspotSections = cfg.misc.hotspots, textClearPhotos = cfg.misc.textClear,
            surroundViews = cfg.misc.surround.access, surroundRefused = cfg.misc.surround.refused,
            headUnitChoices = cfg.misc.headUnits,
            climatePresets = cfg.climate.presets, defaultClimatePresets = cfg.climate.defaultPresets,
            powertrains = cfg.powertrains, syncDevices = cfg.sync.devices, sectionOrders = cfg.sectionOrders,
            syncPrimaryId = cfg.sync.identity.primaryId, thisDeviceId = cfg.sync.identity.deviceId,
            syncDeviceName = cfg.sync.identity.deviceName,
            syncUri = cfg.sync.status.uri, lastSyncMs = cfg.sync.status.lastSyncMs,
            syncError = cfg.sync.status.error, syncWifiOnly = cfg.sync.status.wifiOnly,
            updateTileDismissed = up.tileDismissed, updateChecking = up.checking,
            updateDownloading = up.downloading, updateInstalling = up.installing, updateApkReady = up.apkReady,
            loading = load, locked = lockedNow,
        )
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly,
        _state.value.copy(
            statuses = _statuses.value, locations = _locations.value,
            imageUrls = _imageUrls.value, vehicles = _vehicles.value, placeNames = _placeNames.value,
            homeWeather = _weather.value.home, carWeather = _weather.value.car, phoneWeather = _weather.value.phone,
            updateAvailable = _updateAvailable.value, collapsedPebbles = _collapsedPebbles.value,
            remoteActionHistory = _remoteActionHistory.value,
            climateModels = _learned.value.climate, comfortModels = _learned.value.comfort,
            climatePresets = _climatePresets.value, defaultClimatePresets = _defaultClimatePresets.value,
            powertrains = _powertrains.value, syncDevices = _syncDevices.value, sectionOrders = _sectionOrders.value,
            syncPrimaryId = _syncIdentity.value.primaryId, thisDeviceId = _syncIdentity.value.deviceId,
            syncDeviceName = _syncIdentity.value.deviceName,
            updateTileDismissed = _updateProgress.value.tileDismissed, updateChecking = _updateProgress.value.checking,
            updateDownloading = _updateProgress.value.downloading, updateInstalling = _updateProgress.value.installing,
            updateApkReady = _updateProgress.value.apkReady,
            loading = _loading.value,
            syncUri = _syncStatus.value.uri, lastSyncMs = _syncStatus.value.lastSyncMs,
            syncError = _syncStatus.value.error, syncWifiOnly = _syncStatus.value.wifiOnly,
        ),
    )

    /** Serializes all vehicleStatus calls account-wide; Blue Link rejects overlapping requests with a 502. */
    internal val statusMutex = BlueLinkGate.statusMutex

    /**
     * The pager's current car, as its own flow rather than a [UiState] field: UiState's equals covers every field, so
     * changing one means no reader can skip.
     */
    internal val _currentIndex = MutableStateFlow(0)

    /** Whether Settings is in a visible pager column. Its own flow, like [currentIndex], since it flips on most swipes. */
    internal val _onSettingsPageSlot = MutableStateFlow(false)
    val onSettingsPageSlot: StateFlow<Boolean> = _onSettingsPageSlot.asStateFlow()
    /** The part of the window Settings takes when it is one column of several, as fractions of the width from the start edge. */
    internal val _settingsSpan = MutableStateFlow<ClosedFloatingPointRange<Float>?>(null)
    val settingsSpan: StateFlow<ClosedFloatingPointRange<Float>?> = _settingsSpan.asStateFlow()

    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    /**
     * APK download progress (0-1, null otherwise), split out of [UiState] like [currentIndex]: it ticks every 64KB, which
     * would recompose every pebble on the live pages.
     */
    internal val _updateDownloadProgress = MutableStateFlow<Float?>(null)

    val updateDownloadProgress: StateFlow<Float?> = _updateDownloadProgress.asStateFlow()

    /**
     * Status requests currently queued or running, keyed "vin:refresh" (de-dupes; a live
     * refresh=true isn't dropped behind a background refresh=false fetch for the same car).
     */
    internal val statusInFlight = mutableSetOf<String>()

    /** Subset of [statusInFlight] whose call used surfaceErrors=true (drives the spinner and settle haptic). */
    internal val surfaceInFlight = mutableSetOf<String>()

    /** VINs fetched from the network this session (cache restore doesn't count). */
    internal val sessionFetched = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    /** Guards [bootstrapDriveSync] so its collector starts once per ViewModel, however often the garage reloads. */
    internal val driveSyncBootstrapped = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Ticks whenever the activity log changes. */
    val logsVersion: StateFlow<Int> = AppLog.version

    /** Point-in-time copy of the activity log, for the Settings logs card. */
    fun logSnapshot(): List<String> = AppLog.snapshot()

    val appearance: StateFlow<SettingsStore.Appearance> =
        settingsStore.appearance.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsStore.Appearance())

    /** The active language's strings for reports made outside composition (command results, toasts). */
    internal fun strings(): com.bloo.bluelink.ui.strings.BlooStrings =
        com.bloo.bluelink.ui.strings.stringsFor(
            com.bloo.bluelink.ui.strings.resolveLanguage(
                appearance.value.language,
                getApplication<android.app.Application>().resources.configuration.locales[0]?.language ?: java.util.Locale.getDefault().language,
            ),
        )

    /** True once the saved appearance has been read: until then [appearance] is the defaults, not the person's palette. */
    val appearanceReady: StateFlow<Boolean> =
        settingsStore.appearance.map { true }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val notifications: StateFlow<SettingsStore.NotificationPrefs> =
        settingsStore.notifications.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsStore.NotificationPrefs())

    private val cacheWrite = Mutex()

    /** Hash of the maps last handed to [statusCache]: one status fetch persists the same state twice. */
    @Volatile
    private var lastCacheSignature = 0

    /** Counts which UiState slices change, for the performance report. Only while advanced logging is on. */
    private var stateProbeJob: kotlinx.coroutines.Job? = null

    internal fun startStateProbe() {
        if (stateProbeJob?.isActive == true) return
        stateProbeJob = viewModelScope.launch { _state.collect { UiStateProbe.onEmit(it) } }
    }

    /** The logging choice: Off, Simple (the activity log) or Advanced (plus the performance and watch detail). */
    fun setLogLevel(level: LogLevel) {
        com.bloo.bluelink.data.DiagSettings.setLevel(getApplication(), level)
        PerfMonitor.setAdvanced(com.bloo.bluelink.data.DiagSettings.advanced)
        if (com.bloo.bluelink.data.DiagSettings.advanced) startStateProbe() else stateProbeJob?.cancel()
        PhoneWatchSyncService.pushNow(getApplication())
    }

    /**
     * Writes live status/location maps to disk, one write at a time, reading state when its turn comes so an older save
     * cannot overwrite a newer one.
     */
    internal fun persistCache() {
        // A cheap map hash first: loadStatus persists after the fetch and again after geocoding the place,
        // and each persist used to re-encode every status to JSON and rewrite the whole DataStore entry.
        val signature = java.util.Objects.hash(_statuses.value, _locations.value, _placeNames.value, _lastFetched.value)
        if (signature == lastCacheSignature) return
        viewModelScope.launch {
            cacheWrite.withLock {
                if (signature == lastCacheSignature) return@withLock
                val s = _state.value
                // File I/O: off the main thread.
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    statusCache.save(s.statuses, s.locations, s.placeNames, _lastFetched.value)
                }
                lastCacheSignature = signature
            }
        }
    }

    init {
        logStartup("AppViewModel constructed")
        if (com.bloo.bluelink.data.DiagSettings.advanced) startStateProbe()
        // The advanced logging switch is read by the monitor itself (see DiagSettings); nothing here watches the UI state for it.
        mirrorPlayUpdates()
        // Something learned on the watch changed the stored settings: the screen reads them again.
        viewModelScope.launch { LearnedSettings.changed.collect { refreshLocalCarConfig() } }
        bootstrapColdStart()
        startChargingPoll()
        // Which cars this account was found unable to lock remotely (greyed controls); a small preferences read, off the main thread.
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val noLock = RemoteAbility.noRemoteLock(getApplication())
            if (noLock.isNotEmpty()) _state.update { it.copy(remoteLockUnavailable = noLock) }
        }
    }

    // --- Auth ------------------------------------------------------------

    // Kia sign-in is password then (usually) a one-time code; credentials are held between steps and persisted only once
    // signed in.
    internal var kiaPending: Credentials? = null

    // Canada sign-in is also two-step but email-only, and the PIN is required for every command (see CanadaApi.pinAuth),
    // so the login form's PIN travels through the OTP challenge.
    internal var canadaPending: Credentials? = null

    /** How long a text field must be quiet before its change is published: long enough to collapse a typed word. */
    internal val textFieldPublishDebounceMs = 400L

    /** In-flight debounced publishes, keyed so different fields or cars never cancel each other. */
    internal val pendingPublishes = mutableMapOf<String, Job>()

    /**
     * Saves every car for the widget and watch. [changedNow] cars (the app just changed their status) are stamped now;
     * others keep the stored status if newer (see SnapshotStore.saveVehiclesNewerStatusWins).
     */
    internal suspend fun persistSnapshots(vehicles: List<Vehicle> = _vehicles.value, changedNow: Set<String> = emptySet()) {
        val now = System.currentTimeMillis()
        val snapshots = vehicles.map { v ->
            snapshotOf(
                v, _statuses.value[v.vin], _state.value, _lastFetched.value[v.vin], _locations.value[v.vin],
                seatConfig = _seatConfigs.value[v.vin],
                comfortModel = _learned.value.comfort[v.vin], service = _serviceInfo.value,
            )
                .let { if (v.vin in changedNow && it.fetchedAt > 0L) it.copy(fetchedAt = now) else it }
        }
        // File I/O: off the main thread, so a swipe is not held up by a save.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PerfMonitor.span("snapshot.save", thresholdMs = 8) {
                snapshotStore.saveVehiclesNewerStatusWins(snapshots)
            }
        }
        refreshLiveChargeBar(vehicles)
    }

    /** Re-sorts a freshly fetched vehicle list to the user's saved drag-and-drop [order] of VINs. */

    // --- AutoLock (app/.../autolock/) -------------------------------------
    // Thin passthroughs: these values are only consumed in the background by the auto-lock receiver/service.

    /** Live per-car evaluation state (phase and grace countdown) for the Settings section to show. */
    val autoLockState: StateFlow<Map<String, AutoLockEvalState>>
        get() = AutoLockController.state

    /** Collapse keys ("<vin>:<section>") on their own small flow. */
    val collapsedSections: StateFlow<Set<String>> = state
        .map { it.collapsedPebbles }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // --- App self-update (GitHub Actions builds; Bloo isn't on the Play Store) ---

    val currentBuildNumber: Int get() = BuildConfig.BUILD_RUN_NUMBER

    /** Keyboard shortcuts for the screen that owns them (help, search, settings, back); see [onShortcut]. */
    internal val shortcutEvents = kotlinx.coroutines.flow.MutableSharedFlow<Shortcut>(extraBufferCapacity = 8)
    /** Per-VIN pending debounced climate save (see saveClimateDebounced). */
    internal val climateSaveJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    /** The climate slice: its presets, draft mirror and saves, over this view model's state. */
    internal val climate = ClimateController(getApplication(), settingsStore, _state, _climateSync, _climatePresets, viewModelScope, climateSaveJobs)
    /** The watch-the-car-until-it-agrees job for each command key; a newer command for the same action replaces it. */
    internal val commandConfirmJobs = mutableMapOf<String, kotlinx.coroutines.Job>()
    /** Door commands in a row the server took and the car never did, by VIN (see [noteDoorCommand]). */
    internal val doorCommandsNotDone = mutableMapOf<String, Int>()

    internal var liveLocationJob: kotlinx.coroutines.Job? = null

    // Appearance setters live in AppViewModelAppearance.kt, sync ones in AppViewModelSync.kt; each writes one SettingsStore
    // field and `appearance` mirrors it (none touch _state).

    // --- Weather ---------------------------------------------------------
    internal val weather = WeatherController(getApplication(), settingsStore, _state, _weather, viewModelScope, _deviceLocation, _message, _locations)

    fun clearWeatherLocation() = weather.clearWeatherLocation()

    fun loadHomeWeather(force: Boolean = false) = weather.loadHomeWeather(force)

    fun loadCarWeather(v: Vehicle, force: Boolean = false) = weather.loadCarWeather(v, force)

    fun loadPhoneWeather(force: Boolean = false) = weather.loadPhoneWeather(force)

    /** Wipes the in-memory activity log (not persisted). */
    fun clearLogs() = AppLog.clear()

    /** Dismiss the current snackbar. */
    fun clearMessage() { _message.value = null }

    /** Logs [msg] and shows it as an error toast. */
    fun reportError(msg: String) {
        AppLog.log("⚠ $msg")
        showError(msg)
    }

    /** Shows [msg] as an error toast, without logging it (for callers that log their own, more detailed line). */
    fun showError(msg: String) = postMessage(msg, ToastKind.ERROR)

    /** A neutral, non-error snackbar message (e.g. a setup nudge). */
    fun reportInfo(msg: String) = postMessage(msg, ToastKind.INFO)

    /** Switch between simple and advanced settings view. */
    fun setSettingsMode(mode: String) {
        _state.update { it.copy(settingsMode = mode) }
        persist { setSettingsMode(mode) }
    }
}
