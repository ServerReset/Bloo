package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.BlooJson
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandRequest
import com.bloo.bluelink.data.withClimate
import com.bloo.bluelink.data.WatchSyncPayload
import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.ioScope
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.WatchCommandResult
import kotlinx.coroutines.tasks.await
import com.bloo.bluelink.suspendRunCatching

/**
 * The watch's window onto the phone over the Wearable Data Layer. Phone -> watch: [WatchSyncProtocol.PATH_SNAPSHOT]
 * carries the vehicles, mirrored into [SnapshotStore]. Watch -> phone: [sendCommand] sends a [WatchCommandRequest]
 * and the phone answers on [WatchSyncProtocol.PATH_COMMAND_RESULT]. Once signed in ([WearCredentialSync]) the watch
 * also talks to the car's service itself. Live, not polled.
 */
object WearDataLayerSync {
    private val scope = ioScope()
    private val json = BlooJson

    private val _vehicles = MutableStateFlow<List<VehicleSnapshot>>(emptyList())
    val vehicles: StateFlow<List<VehicleSnapshot>> = _vehicles

    /**
     * True once the phone has pushed a snapshot this session. Only ever set true: it gates just the empty state (reached
     * only via a pushed empty list), and NodeClient has no disconnect listener to clear it with.
     */
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _selectedVin = MutableStateFlow<String?>(null)

    /** The car selected on the phone, so the watch can open on the same one (see WearApp). */
    val selectedVin: StateFlow<String?> = _selectedVin

    private val _lastCommandResult = MutableStateFlow<WatchCommandResult?>(null)
    val lastCommandResult: StateFlow<WatchCommandResult?> = _lastCommandResult

    /** A newer WATCH build the phone is advertising, or null. */
    private val _updateAdvice = MutableStateFlow<UpdateAdvice?>(null)
    val updateAdvice: StateFlow<UpdateAdvice?> = _updateAdvice

    data class UpdateAdvice(val runNumber: Int, val apkUrl: String, val notes: String?)

    private var started = false

    /**
     * Begin listening, and seed from whatever the phone already pushed so the app opens on the last known state.
     */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        runCatching {
            // Not the delivery path (the manifest WatchDataListenerService is). Kept because removing a Data Layer
            // registration is untestable off-device, and being wrong means the watch stops hearing the phone.
            Wearable.getDataClient(app).addListener { }
        }
        // Seed once from anything already on the Data Layer; with nothing there, ask the phone for it.
        scope.launch {
            val seeded = runCatching { pullAll(app) }.getOrDefault(false)
            if (!seeded) requestSync(app)
        }
    }

    /** Read every current data item the phone has pushed and mirror it. True when a snapshot was found. */
    suspend fun pullAll(context: Context): Boolean {
        val app = context.applicationContext
        val items = suspendRunCatching { Wearable.getDataClient(app).dataItems.await() }.getOrNull() ?: return false
        var seeded = false
        for (item in items) {
            when (item.uri.path) {
                WatchSyncProtocol.PATH_SNAPSHOT -> {
                    mirrorSnapshot(app, DataMapItem.fromDataItem(item).dataMap.getByteArray(KEY_PAYLOAD))
                    seeded = true
                }
            }
        }
        return seeded
    }

    /**
     * Ask the phone to push its snapshot now. Retried while nothing arrives: the phone only writes when
     * its own state changes, so a watch installed while the phone is idle would otherwise wait forever on
     * "Open Bloo on your phone". Stops as soon as a push lands, or when the phone is not in reach.
     */
    suspend fun requestSync(context: Context) {
        val app = context.applicationContext
        repeat(SYNC_REQUEST_ATTEMPTS) {
            if (_connected.value) return
            WearMessages.send(app, WatchSyncProtocol.PATH_SYNC_REQUEST, ByteArray(0))
            kotlinx.coroutines.delay(SYNC_REQUEST_RETRY_MS)
        }
    }

    /** How long the watch waits between asks, and how many it makes, before leaving it to the next app open. */
    private const val SYNC_REQUEST_RETRY_MS = 20_000L
    private const val SYNC_REQUEST_ATTEMPTS = 6

    /** Apply a snapshot payload: mirror it into SnapshotStore. */
    suspend fun mirrorSnapshot(context: Context, bytes: ByteArray?) {
        // One at a time and oldest-never-wins, so an older push finishing late can't leave stale cars.
        if (bytes != null) mirrorLock.withLock { mirrorLocked(context, bytes) }
    }

    private val mirrorLock = kotlinx.coroutines.sync.Mutex()
    private var lastSentAtMs = 0L

    private suspend fun mirrorLocked(context: Context, bytes: ByteArray) {
        // The listener service can receive the first push before the Activity has ever opened.
        if (!started) start(context)
        val payload = suspendRunCatching {
            json.decodeFromString(WatchSyncPayload.serializer(), bytes.decodeToString())
        }.getOrNull() ?: return
        if (payload.sentAtMs != 0L) {
            if (payload.sentAtMs < lastSentAtMs) return
            lastSentAtMs = payload.sentAtMs
        }
        val app = context.applicationContext
        // Advanced logging follows the phone: on, the watch keeps its log and sends it back; off, it keeps nothing.
        WearLog.enabled = payload.advancedLogging
        WearLog.log("sync: ${payload.vehicles.size} car(s)")
        WearNotificationPrefs(app).apply(payload.notify)
        WearLook.applyOrSeed(app, payload.look)
        WearPresets.update(app, payload.climatePresets, payload.fahrenheit, payload.metricDistance)
        WearAccent.apply(app, payload.accent)
        WearGlass.apply(app, payload.glass)
        WearType.apply(app, payload.type)
        WearClimateChoices.apply(app, payload.climateChoices)
        WearClimateChoices.applyFeedback(payload.climateFeedback)
        WearClimateChoices.applyModels(payload.climateModels)
        WearClimateChoices.applyComfort(payload.comfortCaps, payload.comfortModels)
        // A cold process has no cars in memory: use what was stored as the "before", or a charge completed while
        // closed would raise nothing.
        val before = _vehicles.value.ifEmpty { suspendRunCatching { SnapshotStore(app).current().vehicles }.getOrDefault(emptyList()) }
        WearNotifier.onVehicles(app, before, payload.vehicles)
        // A push that carries the cars already held (the phone re-sends on every snapshot write) need not rewrite the store.
        val carsUnchanged = payload.vehicles == _vehicles.value
        _vehicles.value = payload.vehicles
        _connected.value = true
        _selectedVin.value = payload.selectedVin
        // Offer an update only when the phone advertises a NEWER watch build. Never on a Play copy: a GitHub APK is
        // signed with a different key, so installing over it fails.
        _updateAdvice.value = payload.watchUpdateRunNumber
            ?.takeIf { !BuildConfig.PLAY_DISTRIBUTION && it > BuildConfig.BUILD_RUN_NUMBER }
            ?.let { run ->
                payload.watchUpdateApkUrl?.let { url -> UpdateAdvice(run, url, payload.watchUpdateNotes) }
            }
        // Mirror into the shared store so anything reading SnapshotStore sees the same data.
        if (!carsUnchanged) suspendRunCatching { SnapshotStore(app).saveVehicles(payload.vehicles) }
        // The tile and the complication read that store: have them redraw from it now rather than at their next poll.
        WearSurfaces.refresh(app)
    }

    /**
     * Re-read the store after a command or refresh the watch ran itself, reporting the outcome as the phone's reply would.
     */
    suspend fun reloadFromStore(context: Context, result: CarCommandResult?) {
        val snapshot = SnapshotStore(context.applicationContext).current()
        if (snapshot.vehicles.isNotEmpty()) {
            WearNotifier.onVehicles(context, _vehicles.value, snapshot.vehicles)
            _vehicles.value = snapshot.vehicles
            _selectedVin.value = snapshot.selectedVin
            WearSurfaces.refresh(context)
        }
        result?.let {
            _lastCommandResult.value = WatchCommandResult(
                requestId = "local-${System.nanoTime()}", vin = it.vin, action = it.action, ok = it.ok, message = it.message,
            )
        }
    }

    fun applyCommandResult(context: Context, bytes: ByteArray?) {
        if (bytes == null) return
        val result = runCatching {
            json.decodeFromString(WatchCommandResult.serializer(), bytes.decodeToString())
        }.getOrNull() ?: return
        _lastCommandResult.value = result
    }

    /**
     * The phone pushed the watch APK bytes: write them to a cache file and return it so the
     * caller can hand it to the system package installer. Returns null on any failure.
     */
    fun writePushedApk(context: Context, bytes: ByteArray?): java.io.File? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            val dir = java.io.File(context.cacheDir, "updates").apply { mkdirs() }
            val file = java.io.File(dir, "bloo-watch.apk")
            file.writeBytes(bytes)
            file
        }.getOrNull()
    }

    /**
     * Send a command to the phone to run; its outcome arrives in [lastCommandResult]. Used when
     * the watch has no session of its own (see [WearCredentialSync.runLocally]).
     */
    fun sendCommand(context: Context, vin: String, action: String, climate: ClimateRequest? = null) {
        val app = context.applicationContext
        val request = WatchCommandRequest(
            requestId = UUID.randomUUID().toString(),
            command = CarCommand(vin, action).withClimate(climate),
        )
        scope.launch {
            val req = PutDataMapRequest.create(WatchSyncProtocol.commandPath(request.requestId)).apply {
                dataMap.putByteArray(KEY_PAYLOAD, json.encodeToString(WatchCommandRequest.serializer(), request).encodeToByteArray())
                dataMap.putLong("_ts", System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()
            runCatching { Wearable.getDataClient(app).putDataItem(req) }
        }
    }

    private const val KEY_PAYLOAD = "payload"
}
