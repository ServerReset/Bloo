package com.bloo.bluelink.wear

import com.bloo.bluelink.data.withDefaultStart
import android.content.Context
import androidx.compose.ui.graphics.toArgb
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlooJson
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.climateModelNow
import com.bloo.bluelink.data.comfortModelNow
import com.bloo.bluelink.data.seatConfig
import com.bloo.bluelink.data.learnComfort
import com.bloo.bluelink.data.encodeClimateModel
import com.bloo.bluelink.data.learnClimate
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.SeatConfig
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandRequest
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.data.WatchAccent
import com.bloo.bluelink.data.WatchGlass
import com.bloo.bluelink.data.ClimateChoices
import com.bloo.bluelink.data.WatchType
import com.bloo.bluelink.data.WatchLookPrefs
import com.bloo.bluelink.data.WatchNotifyPrefs
import com.bloo.bluelink.data.WatchSyncPayload
import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.data.notificationPrefs
import com.bloo.bluelink.data.decodeNotificationPrefs
import com.bloo.bluelink.data.snapshot
import com.bloo.bluelink.data.comfortModel
import com.bloo.bluelink.data.climateModel
import com.bloo.bluelink.data.setNotifyChargeComplete
import com.bloo.bluelink.data.setNotifyCharging
import com.bloo.bluelink.data.setNotifyAutoLock
import com.bloo.bluelink.data.setNotifyWatchLowBattery
import com.bloo.bluelink.data.setWatchLook
import com.bloo.bluelink.data.watchLook
import com.bloo.bluelink.data.climatePresets
import kotlinx.coroutines.flow.first
import com.bloo.bluelink.ioScope
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.bloo.bluelink.data.ApiHttp
import com.bloo.bluelink.data.BootGate
import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.DiagSettings
import com.bloo.bluelink.data.LearnedSettings
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.SmartClimateMode
import com.bloo.bluelink.data.WatchClimateFeedback
import com.bloo.bluelink.data.WatchComfortChoice
import com.bloo.bluelink.ui.blooColorScheme
import com.bloo.bluelink.ui.comfortCapsOf
import kotlinx.serialization.json.Json
import com.bloo.bluelink.suspendRunCatching

/**
 * Phone side of the watch sync. The watch is an AUXILIARY surface: it never talks to the
 * network or Drive -- everything it shows is pushed from here, and every command it wants run
 * is executed HERE through the normal [CarCommandRunner] and reported back. This service:
 *
 *  - PUSHES a [WatchSyncPayload] (the vehicles and the watch's settings)
 *    whenever anything the watch shows changes, so the watch mirrors the phone in real time.
 *  - RECEIVES [WatchCommandRequest] items and runs them, then pushes [WatchCommandResult].
 *
 * A [WearableListenerService] so a push can be triggered even when the phone app is not in the
 * foreground (a command from the watch wakes this). [pushNow] is called from the phone app's
 * own snapshot writes to keep the watch live while it is open.
 */
/**
 * One urgent data item at [path]: the fields [fill] writes, plus a timestamp, so the watch sees a change even when the payload is the same.
 */
private fun dataItem(path: String, fill: com.google.android.gms.wearable.DataMap.() -> Unit) =
    PutDataMapRequest.create(path).apply {
        dataMap.fill()
        dataMap.putLong("_ts", System.currentTimeMillis())
    }.asPutDataRequest().setUrgent()

class PhoneWatchSyncService : WearableListenerService() {
    private val scope = ioScope()
    private val json = BlooJson

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Sealed after a restart: nothing runs until the user signs in, watch commands included.
        if (BootGate.isLocked(applicationContext)) return
        for (event in dataEvents) {
            if (event.type != DataEvent.TYPE_CHANGED) continue
            val path = event.dataItem.uri.path ?: continue
            if (!WatchSyncProtocol.isCommandPath(path)) continue
            val map = DataMapItem.fromDataItem(event.dataItem).dataMap
            // A command that sat in the Data Layer while the phone was unreachable must not run hours later: an unlock
            // delivered then would open a car the wearer has long since left. The watch stamps each one (_ts).
            val sentAt = map.getLong("_ts")
            if (sentAt > 0L && System.currentTimeMillis() - sentAt > MAX_COMMAND_AGE_MS) {
                AppLog.log("WatchSync: dropped a stale command (${(System.currentTimeMillis() - sentAt) / 1000}s old)")
                continue
            }
            val bytes = map.getByteArray(KEY_PAYLOAD) ?: continue
            val request = runCatching {
                json.decodeFromString(WatchCommandRequest.serializer(), bytes.decodeToString())
            }.getOrNull() ?: continue
            // Delivered twice (a retry of the transport, or the same item seen again): run it once.
            if (!firstSighting(request.requestId)) continue
            AppLog.log("WatchSync: command ${request.command.action} for ${request.command.vin}")
            // Taken off the Data Layer once seen, so it can never be delivered (and run) again later.
            runCatching { Wearable.getDataClient(applicationContext).deleteDataItems(event.dataItem.uri) }
            scope.launch { runCommand(request) }
        }
    }

    override fun onMessageReceived(messageEvent: com.google.android.gms.wearable.MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (BootGate.isLocked(applicationContext)) return
        when (messageEvent.path) {
            WatchSyncProtocol.PATH_CRED_KEY -> WatchSignIn.onKey(messageEvent.sourceNodeId, messageEvent.data)
            WatchSyncProtocol.PATH_CRED_ACK -> WatchSignIn.onAck()
            // A watch that has nothing yet asks for it now, and keeps asking for a while: the phone may be
            // open with nothing new to write, so waiting for its next change can mean waiting forever.
            WatchSyncProtocol.PATH_SYNC_REQUEST -> pushNow(applicationContext)
            // A feel answer from the watch's smart climate: kept with the phone's, and the plan is sent back so both agree.
            WatchSyncProtocol.PATH_CLIMATE_FEEDBACK -> runCatching {
                json.decodeFromString(WatchClimateFeedback.serializer(), messageEvent.data.decodeToString())
            }.getOrNull()?.let { f ->
                ClimateChoices.recordFeedback(applicationContext, f.vin, f.ambientF, f.deltaF)
                // The learned model takes the answer too, then the plan goes back with the learned numbers, so both devices agree.
                scope.launch {
                    SettingsStore(applicationContext).learnClimate(f.vin, f.ambientF, f.deltaF)
                    LearnedSettings.changed.tryEmit(Unit)
                    pushNow(applicationContext)
                }
            }
            // A comfort choice made on the watch: the learned model takes it, then the plan goes back with the learned numbers.
            WatchSyncProtocol.PATH_COMFORT_CHOICE -> runCatching {
                json.decodeFromString(WatchComfortChoice.serializer(), messageEvent.data.decodeToString())
            }.getOrNull()?.let { c ->
                scope.launch {
                    val mode = runCatching { SmartClimateMode.valueOf(c.mode) }.getOrNull() ?: return@launch
                    SettingsStore(applicationContext).learnComfort(c.vin, mode, c.levels.toIntArray())
                    LearnedSettings.changed.tryEmit(Unit)
                    pushNow(applicationContext)
                }
            }
            // The watch's own log lines (advanced logging only), kept in the phone's activity log, marked as the watch's.
            WatchSyncProtocol.PATH_WATCH_LOG -> {
                val lines = messageEvent.data.decodeToString().lines().filter { it.isNotBlank() }
                if (lines.isNotEmpty()) AppLog.log("watch: ${lines.size} line(s)")
                lines.forEach { AppLog.log("  watch ${it.take(400)}") }
            }
            WatchSyncProtocol.PATH_LOOK_PREFS -> scope.launch {
                runCatching { json.decodeFromString(WatchLookPrefs.serializer(), messageEvent.data.decodeToString()) }
                    .getOrNull()?.let { look ->
                        // Stored with the phone's settings (so Drive carries it); only echoed back when it really changed.
                        if (SettingsStore(applicationContext).setWatchLook(look)) pushNow(applicationContext)
                    }
            }
            WatchSyncProtocol.PATH_NOTIF_PREFS -> scope.launch {
                runCatching { json.decodeFromString(WatchNotifyPrefs.serializer(), messageEvent.data.decodeToString()) }
                    .getOrNull()?.let { p ->
                        val store = SettingsStore(applicationContext)
                        store.setNotifyCharging(p.charging)
                        store.setNotifyChargeComplete(p.chargeComplete)
                        store.setNotifyWatchLowBattery(p.lowBattery)
                        store.setNotifyAutoLock(p.autoLock)
                        if (!p.charging) {
                            LiveCharge.cancelAll(applicationContext, SnapshotStore(applicationContext).current().vehicles.map { it.vin })
                        }
                        pushNow(applicationContext)
                    }
            }
        }
    }

    private suspend fun runCommand(request: WatchCommandRequest) {
        // The runner handles REFRESH itself (fresh status, which the snapshot write pushes back to the watch) and turns any failure
        // into a failed result; this only guards against the call itself throwing.
        val result = suspendRunCatching { CarCommandRunner.execute(applicationContext, request.command.withDefaultStart(applicationContext)) }
            .getOrElse { CarCommandResult(request.command.vin, request.command.action, ok = false, message = it.message) }
        val out = WatchCommandResult(
            requestId = request.requestId, vin = result.vin, action = result.action, ok = result.ok,
            message = result.message,
        )
        pushBytes(WatchSyncProtocol.PATH_COMMAND_RESULT, json.encodeToString(WatchCommandResult.serializer(), out))
    }

    private fun pushBytes(path: String, jsonString: String) {
        val req = dataItem(path) { putByteArray(KEY_PAYLOAD, jsonString.encodeToByteArray()) }
        runCatching { Wearable.getDataClient(applicationContext).putDataItem(req) }
    }

    companion object {
        private const val KEY_PAYLOAD = "payload"

        /** How old a watch command may be and still run: a few minutes covers a slow link, not a day offline. */
        private const val MAX_COMMAND_AGE_MS = 90_000L

        private val seenRequests = LinkedHashSet<String>()

        /** True the first time [requestId] is seen (the last 64 are remembered). */
        @Synchronized
        private fun firstSighting(requestId: String): Boolean {
            if (!seenRequests.add(requestId)) return false
            if (seenRequests.size > 64) seenRequests.remove(seenRequests.first())
            return true
        }

        /** The last watch update the phone advertised, so a plain snapshot push does not erase the watch's offer. */
        @Volatile private var lastAdvice: Triple<Int, String, String?>? = null

        /**
         * Download the watch APK at [url] on a background thread and push it to any paired watch as
         * a Data Layer asset, so the watch can offer to install the new build. A no-op when no watch
         * is paired (the push simply goes nowhere).
         */
        fun pushWatchApk(context: Context, url: String) {
            val app = context.applicationContext
            ioScope().launch {
                runCatching {
                    val bytes = ApiHttp.client.newCall(
                        okhttp3.Request.Builder().url(url).get().build(),
                    ).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        resp.body.bytes()
                    }
                    val asset = com.google.android.gms.wearable.Asset.createFromBytes(bytes)
                    val req = dataItem(WatchSyncProtocol.PATH_WATCH_APK) { putAsset("apk", asset) }
                    Wearable.getDataClient(app).putDataItem(req).await()
                    AppLog.log("WatchSync: pushed watch APK (${bytes.size} bytes)")
                }.onFailure { AppLog.log("WatchSync: watch APK push failed (${it.javaClass.simpleName})") }
            }
        }

        /**
         * Push the current snapshot + lock config to every paired watch, off the caller's thread; a
         * no-op with no watch. The watchUpdate* params advertise a newer watch build (null = none).
         */
        fun pushNow(
            context: Context,
            watchUpdateRunNumber: Int? = null,
            watchUpdateApkUrl: String? = null,
            watchUpdateNotes: String? = null,
        ) {
            val app = context.applicationContext
            val job = ioScope().launch {
                val snapshot = SnapshotStore(app).current()
                if (watchUpdateRunNumber != null && watchUpdateApkUrl != null) {
                    lastAdvice = Triple(watchUpdateRunNumber, watchUpdateApkUrl, watchUpdateNotes)
                }
                val advice = lastAdvice
                // ONE settings snapshot for the whole payload. Every SettingsStore.x() below used to open
                // its own DataStore read (~5 + 6N of them per push, and a push follows every snapshot change).
                val settings = SettingsStore(app)
                val prefs = settings.snapshot()
                val appearance = settings.appearance.first()
                val notifyPrefs = settings.decodeNotificationPrefs(prefs)
                val payload = WatchSyncPayload(
                    vehicles = snapshot.vehicles,
                    selectedVin = snapshot.selectedVin,
                    sentAtMs = System.currentTimeMillis(),
                    advancedLogging = DiagSettings.advanced,
                    watchUpdateRunNumber = advice?.first,
                    watchUpdateApkUrl = advice?.second,
                    watchUpdateNotes = advice?.third,
                    notify = WatchNotifyPrefs(notifyPrefs.charging, notifyPrefs.chargeComplete, notifyPrefs.watchLowBattery, notifyPrefs.autoLockAlerts),
                    look = settings.watchLook(prefs),
                    climatePresets = snapshot.vehicles.associate { it.vin to settings.climatePresets(it.vin, prefs) }
                        .filterValues { it.isNotEmpty() },
                    fahrenheit = appearance.useFahrenheit,
                    metricDistance = appearance.metricDistance,
                    accent = watchAccentOf(app, appearance),
                    glass = WatchGlass(appearance.glassClarity, appearance.ultraGlass),
                    type = WatchType(appearance.fontChoice, appearance.classicHeadings),
                    climateFeedback = snapshot.vehicles.associate { it.vin to ClimateChoices.feedback(app, it.vin) }
                        .filterValues { it.isNotEmpty() },
                    comfortCaps = watchComfortCaps(snapshot.vehicles) { settings.seatConfig(it, prefs) },
                    comfortModels = snapshot.vehicles.mapNotNull { v ->
                        settings.comfortModel(v.vin, prefs)?.let { v.vin to it.encode() }
                    }.toMap(),
                    climateModels = snapshot.vehicles.mapNotNull { v ->
                        settings.climateModel(v.vin, prefs)?.let { v.vin to encodeClimateModel(it) }
                    }.toMap(),
                    climateChoices = snapshot.vehicles.associate { it.vin to ClimateChoices.list(app, it.vin) }
                        .filterValues { it.isNotEmpty() },
                )
                val jsonString = Json.encodeToString(WatchSyncPayload.serializer(), payload)
                val req = dataItem(WatchSyncProtocol.PATH_SNAPSHOT) { putByteArray(KEY_PAYLOAD, jsonString.encodeToByteArray()) }
                runCatching { Wearable.getDataClient(app).putDataItem(req) }
                    .onFailure { AppLog.log("WatchSync: push failed (${it.javaClass.simpleName})") }
            }
            // Fire-and-forget: the caller is a snapshot write, not a place to await the network.
            job.invokeOnCompletion { }
        }
    }
}

/**
 * The phone's palette as the watch should wear it: the same colour scheme the phone resolves for its own screens (dark, as the
 * watch is), with the same dynamic colour, palette, custom palette and vibrancy. Null if the scheme cannot be built (the watch
 * then keeps what it has).
 */
private fun watchAccentOf(context: Context, appearance: SettingsStore.Appearance): WatchAccent? = runCatching {
    val custom = if (!appearance.dynamicColor) appearance.customPalettes.find { it.id == appearance.activeCustomPaletteId } else null
    val scheme = blooColorScheme(
        context = context,
        dark = true,
        dynamicColor = appearance.dynamicColor,
        colorPalette = appearance.colorPalette,
        customPalette = custom,
        vibrancy = appearance.vibrancy,
    )
    WatchAccent(
        primary = scheme.primary.toArgb(), onPrimary = scheme.onPrimary.toArgb(),
        secondary = scheme.secondary.toArgb(), tertiary = scheme.tertiary.toArgb(),
    )
}.getOrNull()

/**
 * The seat/wheel caps the watch gets, per car: the snapshot's own, which are already capability-aware
 * (a snapshot resolves the person's choice over the car's account, see SnapshotOf), so the watch agrees
 * with the phone. An older cached snapshot without them falls back to the saved seat settings.
 */
internal fun watchComfortCaps(vehicles: List<VehicleSnapshot>, saved: (String) -> SeatConfig): Map<String, String> =
    vehicles.associate { v -> v.vin to (v.comfortCaps ?: comfortCapsOf(saved(v.vin)).encode()) }
