package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.RemoteAction

import com.bloo.uicommon.ToastKind

import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.hasLocationPermission
import com.bloo.bluelink.data.CarCommandGate
import com.bloo.bluelink.data.CarCommandIds
import kotlinx.coroutines.flow.collectLatest
import androidx.core.content.edit
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlueLinkException
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.ReservChargeInfos
import com.bloo.bluelink.data.TargetSOC
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.saveClimate
import com.bloo.bluelink.data.toGeoLocation
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.bloo.bluelink.autolock.LocationHelper
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.data.smartClimateRequestFor
import kotlinx.coroutines.sync.withLock

// --- Live device location + remote vehicle commands --
// Each command calls runCommand with a "vin:action" key (per-action pending/double-tap guard), a message, an optional
// optimistic patch and the suspend `block`. See runCommand.

/**
 * Starts the [UiState.deviceLocation] subscription; [restart] replaces a running one. Without permission the flow
 * closes, leaving a completed job so [ensureLiveDeviceLocation] can start a working one once permission is granted.
 */
fun AppViewModel.beginLiveDeviceLocation(restart: Boolean = false) {
    if (!restart && liveLocationJob?.isActive == true) return
    liveLocationJob?.cancel()
    liveLocationJob = viewModelScope.launch {
        // Only while on screen: the fused-location request is torn down when the app leaves and restarted when it returns.
        appForeground.collectLatest { onScreen ->
            if (!onScreen) return@collectLatest
            // See MIN_DEVICE_LOCATION_INTERVAL_MS/_MOVE_METERS: publishing every raw fix let a jitter burst flood distinct
            // GeoLocation values and OOM the app.
            var lastPublished: android.location.Location? = null
            var lastPublishedAtMs = 0L
            var lastGeocodedAtMs = 0L
            var lastWeatherAtMs = 0L
            LocationHelper.liveUpdates(getApplication()).collect { loc ->
                val now = System.currentTimeMillis()
                val last = lastPublished
                // Published only on real movement (beyond the fix's accuracy and the minimum), so GPS jitter on a still phone does not
                // recompose every Location card and the map. A burst inside the minimum interval is dropped regardless.
                val accuracy = if (loc.hasAccuracy()) loc.accuracy else 0f
                val moved = last == null || last.distanceTo(loc) >= maxOf(MIN_DEVICE_LOCATION_MOVE_METERS, accuracy)
                val tooSoon = last != null && now - lastPublishedAtMs < MIN_DEVICE_LOCATION_INTERVAL_MS
                if (!moved || tooSoon) return@collect
                lastPublished = loc
                lastPublishedAtMs = now
                _deviceLocation.value = loc.toDeviceGeoLocation()
                // Weather follows the phone at most once a minute (each pass can geocode, write and fetch).
                val pollScale = DeviceStatus.policy(getApplication()).pollIntervalMultiplier
                if (lastWeatherAtMs == 0L || now - lastWeatherAtMs >= DEVICE_GEOCODE_INTERVAL_MS * pollScale) {
                    lastWeatherAtMs = now
                    weather.refreshDeviceLocationForWeather(loc)
                    // Keeps the weather card's car-vs-you merge using the current position.
                    weather.loadPhoneWeather()
                }
                // Reverse-geocode at most every DEVICE_GEOCODE_INTERVAL_MS (always until we have a place).
                if (_state.value.devicePlace == null || now - lastGeocodedAtMs >= DEVICE_GEOCODE_INTERVAL_MS) {
                    lastGeocodedAtMs = now
                    reverseGeocode(loc.toDeviceGeoLocation())?.let { place ->
                        _state.update { it.copy(devicePlace = place.full) }
                    }
                }
            }
        }
    }
}

/**
 * Starts the live device-location collector if it is not running. Called every foreground, so a permission granted
 * from system settings is picked up without a restart.
 */
fun AppViewModel.ensureLiveDeviceLocation() {
    val app = getApplication<android.app.Application>()
    if (!app.hasLocationPermission()) {
        // Permission revoked: drop the collector so a later grant starts a fresh, working one.
        liveLocationJob?.cancel()
        liveLocationJob = null
        return
    }
    if (liveLocationJob?.isActive == true) return
    beginLiveDeviceLocation(restart = true)
}

fun AppViewModel.locate(v: Vehicle) = runCommand(v.vin, CarCommandIds.LOCATE, strings().locationUpdated, optimistic = null) {
    // "Locate" also refreshes the device's own position. Fire-and-forget: a slow device fix must not delay the car locate.
    refreshDeviceLocation()
    // GPS rides along with a status refresh; prefer it over the rate-limited findMyCar.
    val s = repoFor(v).status(v, refresh = true)
    s?.let { st ->
        _statuses.update { it + (v.vin to st) }
        _lastFetched.update { it + (v.vin to System.currentTimeMillis()) }
    }
    val statusLoc = s.toGeoLocation()
    // findMyCar (rate-limited) only if status carried no GPS; if it then fails but a fix is cached, keep showing that.
    val hadCached = _locations.value[v.vin] != null
    val loc = statusLoc ?: try {
        repoFor(v).location(v)
    } catch (e: BlueLinkException) {
        if (hadCached) null else throw e
    }
    when {
        loc != null -> {
            _locations.update { it.withCar(v.vin, loc) }
            applyPlace(v, loc)
            loadCarWeather(v, force = true)
            persistCache()
            // persistCache() only writes the phone's status cache; snapshot surfaces (widget, watch) read SnapshotStore.
            persistSnapshots()
        }
        hadCached -> reportInfo(strings().showingLastKnownLocation)
        else -> throw BlueLinkException(
            strings().couldntGetLocation,
        )
    }
}

// --- Commands (per-action pending + optimistic state flip) -----------

/** Endpoint family comes from [v.isEv], but a user-marked PHEV the API reports as gas must use the EV endpoints. */

// Lock/unlock share the "doors" key, so one in flight blocks the other rather than racing through the API.
fun AppViewModel.lock(v: Vehicle) =
    runCommand(v.vin, "doors", strings().locked, { it.copy(doorLock = true) }, confirm = { it.doorLock == true }, notDone = strings().carDidntLock, isLock = true) { repoFor(v).lock(v) }
fun AppViewModel.unlock(v: Vehicle) =
    runCommand(v.vin, "doors", strings().unlocked, { it.copy(doorLock = false) }, confirm = { it.doorLock == false }, notDone = strings().carDidntUnlock) { repoFor(v).unlock(v) }

// Both share the "hornLights" key. Momentary, with no state to flip, so no optimistic patch: only the spinner.
fun AppViewModel.flashLights(v: Vehicle) = runCommand(v.vin, "hornLights", strings().lightsFlashing, null) { repoFor(v).flashLights(v) }
fun AppViewModel.hornAndLights(v: Vehicle) = runCommand(v.vin, "hornLights", strings().hornLightsDesc, null) { repoFor(v).hornAndLights(v) }

/** Turn climate off; optimistically flips [VehicleStatus.airCtrlOn]. */
fun AppViewModel.stopClimate(v: Vehicle) =
    runCommand(v.vin, "climate", strings().climateOffWord, { it.copy(airCtrlOn = false) }, confirm = { it.airCtrlOn == false }) {
        repoFor(v).stopClimate(v)
    }

/** Starts climate with [req]. Shares the "climate" key with [stopClimate] so start and stop cannot race. */
fun AppViewModel.startClimate(v: Vehicle, req: ClimateRequest) = run {
    // A manual setting that differs from the smart comfort just chosen teaches the model what the person wanted.
    SmartComfortLearning.manualSend(v.vin, req)?.let { learnComfort(v, it, req) }
    startClimateSent(v, req)
}

private fun AppViewModel.startClimateSent(v: Vehicle, req: ClimateRequest) =
    // degLabel converts and suffixes the °F value per the user's unit.
    runCommand(
        v.vin,
        "climate",
        strings().climateOnTpl.replace("%1\$s", com.bloo.bluelink.data.degLabel(
            req.tempF.toString(),
            fahrenheit = appearance.value.useFahrenheit,
        )),
        { it.copy(airCtrlOn = true) },
        confirm = { it.airCtrlOn == true },
    ) {
        repoFor(v).startClimate(v, req)
    }.also {
    persist { saveClimate(v.vin, req) }
}

// These hit EV-only endpoints, so route through electric(v) (forces isEv for user-marked PHEVs).

/** Begin charging; optimistically sets [VehicleStatus.evStatus]'s batteryCharge to true. */
fun AppViewModel.startCharge(v: Vehicle) =
    runCommand(
        v.vin, "charge", strings().charging, { it.copy(evStatus = it.evStatus?.copy(batteryCharge = true)) },
        confirm = { it.evStatus?.batteryCharge == true },
    ) {
        repoFor(v).startCharge(electric(v, _state.value))
    }

/** Stop charging; optimistic mirror of [startCharge]. Shares the "charge" key. */
fun AppViewModel.stopCharge(v: Vehicle) =
    runCommand(
        v.vin, "charge", strings().chargingStopped, { it.copy(evStatus = it.evStatus?.copy(batteryCharge = false)) },
        confirm = { it.evStatus?.batteryCharge == false },
    ) {
        repoFor(v).stopCharge(electric(v, _state.value))
    }

/** Sets AC (L2) and DC (fast) charge targets. Own "chargeLimit" key so it does not block start/stop. */
fun AppViewModel.setChargeLimits(v: Vehicle, acPercent: Int, dcPercent: Int) =
    runCommand(
        v.vin, "chargeLimit", strings().chargeLimitsSetTpl.replace("%1\$s", acPercent.toString()).replace("%2\$s", dcPercent.toString()),
        // Optimistic: the limit is the seam in the hero's charge bar and notification; runCommand reverts on refusal.
        { st ->
            val ev = st.evStatus
            if (ev == null) {
                st
            } else {
                st.copy(
                    evStatus = ev.copy(
                        // Replaced wholesale: these two plug types are the whole list and setChargeTargets sends both.
                        reservChargeInfos = ReservChargeInfos(
                            listOf(
                                TargetSOC(plugType = 0, targetSOClevel = dcPercent),
                                TargetSOC(plugType = 1, targetSOClevel = acPercent),
                            ),
                        ),
                    ),
                )
            }
        },
    ) {
        repoFor(v).setChargeTargets(electric(v, _state.value), acPercent, dcPercent)
    }

/**
 * Starts climate at the temperature the parked car's weather calls for, without depending on a loaded weather pebble.
 * The lookup happens before the account lock; with no location or weather it says so.
 */
fun AppViewModel.startSmartClimate(v: Vehicle, onResolved: (ClimateRequest) -> Unit = {}) {
    viewModelScope.launch {
        val request = smartClimateRequestFor(getApplication(), v.vin)
        if (request == null) {
            showError(strings().smartClimateNeedsLocation)
            return@launch
        }
        // Told before the start goes out, so the sliders can bounce to what it sets.
        onResolved(request)
        startClimate(v, request)
    }
}

/** Runs a command with a per-action spinner; on success logs, shows a message and optimistically flips the cached status. */
internal fun AppViewModel.runCommand(
    vin: String,
    action: String,
    success: String,
    optimistic: ((VehicleStatus) -> VehicleStatus)?,
    // The status that shows the car really did it; when given, the app watches for it after acceptance (see [confirmWithCar]).
    confirm: ((VehicleStatus) -> Boolean)? = null,
    /**
     * What to say when the server took the command but the car's status never shows it done ("The car didn't unlock"). Given, the shown
     * state goes back to the car's real one and the command is recorded as not done, instead of standing as a success it never was.
     */
    notDone: String? = null,
    /** A lock command: failures may be explained by the car still running, so the hint is appended then. */
    isLock: Boolean = false,
    block: suspend () -> Unit,
) {
    val key = "$vin:$action"
    viewModelScope.launch {
        // One request per action at a time, covering every path besides the (disabled) controls.
        val door = key.endsWith(":doors")
        if (key in _pending.value) {
            if (door) com.bloo.bluelink.data.LockLog.log("app: '$success' for $vin ignored, one is already pending")
            return@launch
        }
        // Refused too while a background path (an alert, the widget or the watch) is already sending this command.
        if (!CarCommandGate.begin(key)) {
            if (door) com.bloo.bluelink.data.LockLog.log("app: '$success' for $vin ignored, a background path is already sending it")
            return@launch
        }
        val startedAt = System.currentTimeMillis()
        _pending.update { it + key }
        _message.value = null
        // Snapshot the pre-command status so a failure can revert locally (no network).
        val prior = _statuses.value[vin]
        if (door) com.bloo.bluelink.data.LockLog.log("app: '$success' asked for $vin; before: ${com.bloo.bluelink.data.LockLog.status(prior)}")
        // Apply and persist the optimistic state before the network round-trip.
        if (optimistic != null) {
            _statuses.update { m -> m[vin]?.let { held -> m + (vin to optimistic(held)) } ?: m }
            persistSnapshots(changedNow = setOf(vin))
        }
        try {
            // Serialize with status fetches: Hyundai rejects overlapping requests. Capped as a whole: each request has its own timeouts,
            // but nothing limited the wait for the lock plus the car's confirmation, so a stalled command could sit at "Sending…" for good.
            // Null from withTimeoutOrNull is the cap, turned into an ordinary failure (a timeout's own exception is a cancellation).
            withTimeoutOrNull(COMMAND_TIMEOUT_MS) { statusMutex.withLock { block() }; Unit }
                ?: throw com.bloo.bluelink.data.BlueLinkException(
                    strings().noAnswerMinutesTpl.replace("%1\$s", (COMMAND_TIMEOUT_MS / 60_000).toString()),
                )
            if (door) com.bloo.bluelink.data.LockLog.log("app: '$success' request returned after ${System.currentTimeMillis() - startedAt}ms")
            AppLog.log("$success: accepted by the server" + if (confirm != null) ", waiting for the car" else "")
            // Watched commands are only "sent" until the car shows them; unwatched ones have nothing more to wait for.
            recordRemoteAction(vin, success, status = if (confirm != null) strings().sentWord else strings().successWord)
            // Confirm the optimistic state (or reapply if it wasn't set above).
            if (optimistic != null) {
                _statuses.update { m -> m[vin]?.let { held -> m + (vin to optimistic(held)) } ?: m }
            }
            persistSnapshots(changedNow = setOf(vin))
            if (confirm != null) {
                _awaitingCar.update { it + key }
                confirmWithCar(vin, key, success, confirm, notDone, isLock)
            }
            // Auto-AI: a command changed the car's state, refresh the summary.
            _vehicles.value.firstOrNull { it.vin == vin }?.let { autoSummarize(it) }
        } catch (e: Exception) {
            rethrowIfCancellation(e)
            if (door) {
                com.bloo.bluelink.data.LockLog.log(
                    "app: '$success' failed after ${System.currentTimeMillis() - startedAt}ms: ${com.bloo.bluelink.data.LockLog.failure(e)}",
                )
            }
            val msg = (e.message ?: strings().commandFailed) +
                if (isLock && prior?.engine == true) " " + strings().mayBeRunningHint else ""
            recordRemoteAction(vin, success, status = strings().failedWord, details = msg)
            // The server said the car did not do it: that counts toward learning the account cannot (see noteDoorCommand).
            if ((e as? com.bloo.bluelink.data.BlueLinkException)?.carRefused == true) noteDoorCommand(vin, key, done = false)
            reportError(msg)
            if (optimistic != null && prior != null) {
                _statuses.update { it + (vin to prior) }
                persistSnapshots(changedNow = setOf(vin))
            }
            // Still schedule a refresh to reconcile; `prior` may be slightly stale.
            viewModelScope.launch {
                _vehicles.value.firstOrNull { it.vin == vin }?.let { refreshStatus(it) }
            }
        } finally {
            // Hold the lock at least MIN_COMMAND_LOCK_MS so a double-tap cannot overlap. NonCancellable so the release always runs;
            // otherwise the process-wide gate could stay shut until the app was killed.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < MIN_COMMAND_LOCK_MS) kotlinx.coroutines.delay(MIN_COMMAND_LOCK_MS - elapsed)
                _pending.update { it - key }
                CarCommandGate.end(key)
            }
        }
    }
}

/** Appends a [UiState.remoteActionHistory] entry for [vin], newest first, in a [REMOTE_ACTION_HISTORY_DAYS]-day window. */
internal fun AppViewModel.recordRemoteAction(vin: String, action: String, status: String, details: String? = null) {
    val entry = RemoteAction(
        id = java.util.UUID.randomUUID().toString(), action = action, timestamp = java.time.Instant.now().toString(),
        status = status, details = details,
    )
    // Pruned by age on every write (the only sweep). An unparseable timestamp is kept.
    val cutoff = java.time.Instant.now().minus(
        java.time.Duration.ofDays(REMOTE_ACTION_HISTORY_DAYS),
    )
    val existing = _remoteActionHistory.value[vin].orEmpty()
    val kept = (listOf(entry) + existing)
        .filter { a ->
            runCatching { java.time.Instant.parse(a.timestamp).isAfter(cutoff) }
                .getOrDefault(true)
        }
        .take(REMOTE_ACTION_HISTORY_MAX)
    _remoteActionHistory.update { it + (vin to kept) }
}

/** How often, and for how long, the app asks the car's cloud status whether a command has really happened. */
private const val CONFIRM_INTERVAL_MS = 5_000L
private const val CONFIRM_ATTEMPTS = 9

/**
 * After acceptance, polls the car's cloud status (without waking it) until [confirm] holds and toasts "confirmed by the
 * car"; after about 45 s says "sent, not yet confirmed" and shows the real state. A newer command for the same action
 * replaces the watch.
 */
private fun AppViewModel.confirmWithCar(vin: String, key: String, success: String, confirm: (VehicleStatus) -> Boolean, notDone: String?, isLock: Boolean = false) {
    commandConfirmJobs[key]?.cancel()
    commandConfirmJobs[key] = viewModelScope.launch {
        val me = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
        try {
            val v = _vehicles.value.firstOrNull { it.vin == vin } ?: return@launch
            var lastSeen: VehicleStatus? = null
            repeat(CONFIRM_ATTEMPTS) { attempt ->
                kotlinx.coroutines.delay(CONFIRM_INTERVAL_MS)
                val seen = try {
                    statusMutex.withLock { repoFor(v).status(v, refresh = false) }
                } catch (e: Exception) {
                    rethrowIfCancellation(e)
                    if (key.endsWith(":doors")) com.bloo.bluelink.data.LockLog.log("app: status check failed: ${com.bloo.bluelink.data.LockLog.failure(e)}")
                    null
                }
                if (key.endsWith(":doors")) {
                    com.bloo.bluelink.data.LockLog.log(
                        "app: '$success' check ${attempt + 1}/$CONFIRM_ATTEMPTS: ${com.bloo.bluelink.data.LockLog.status(seen)}",
                    )
                }
                if (seen != null) lastSeen = seen
                if (seen != null && confirm(seen)) {
                    // Take the car's reading in (location, alerts and all), then say it is done.
                    loadStatus(v, refresh = false, errorMessage = strings().refreshFailed, surfaceErrors = false)
                    AppLog.log("$success: confirmed by the car")
                    recordRemoteAction(vin, success, status = "Success")
                    noteDoorCommand(vin, key, done = true)
                    postMessage(strings().commandConfirmedTpl.replace("%1\$s", success), ToastKind.SUCCESS)
                    return@launch
                }
            }
            val last = lastSeen
            if (notDone != null && last != null) {
                // The car answered every check and never showed it done: the command did nothing. Show its real state again and say
                // so, rather than leaving the optimistic "Unlocked" standing (a key user without remote access saw exactly that).
                AppLog.log("$success: NOT done, the car's status never changed")
                _statuses.update { it + (vin to last) }
                persistSnapshots(changedNow = setOf(vin))
                recordRemoteAction(vin, success, status = "Failed", details = "The server took it, but the car never did it")
                val runningHint = if (isLock && last.engine == true) " " + strings().mayBeRunningHint else ""
                reportError(strings().commandNotDoneTpl.replace("%1\$s", notDone) + runningHint)
                noteDoorCommand(vin, key, done = false)
            } else {
                AppLog.log("$success: sent, the car has not confirmed yet")
                loadStatus(v, refresh = false, errorMessage = strings().refreshFailed, surfaceErrors = false)
                reportInfo(strings().commandSentUnconfirmedTpl.replace("%1\$s", success))
            }
        } finally {
            // Only the newest confirmation clears the mark: one it replaced is cancelled and must not unblur a command it no longer owns.
            if (commandConfirmJobs[key] === me) _awaitingCar.update { it - key }
        }
    }
}

/** Opens or closes the car's charge port (Canada). Runs like the other commands: pending, then confirmed or reverted. */
fun AppViewModel.setChargePort(v: Vehicle, open: Boolean) =
    runCommand(v.vin, "chargePort", if (open) "Charge port opened" else "Charge port closed", null) {
        canadaRepo(v.brand).chargePort(electric(v, _state.value), open)
    }

/** Turns battery preconditioning on or off (Canada). */
fun AppViewModel.setBatteryPreconditioning(v: Vehicle, on: Boolean) =
    runCommand(v.vin, "preconditioning", if (on) "Battery preconditioning on" else "Battery preconditioning off", null) {
        canadaRepo(v.brand).batteryPreconditioning(electric(v, _state.value), on)
    }

/** The longest a command may take, lock wait and the car's answer together, before it is reported as unanswered. */
private const val COMMAND_TIMEOUT_MS = 3 * 60_000L

/**
 * What the app has learned about which remote commands an account can really send: kept on the phone, per car, so a car whose door
 * commands never do anything has its lock controls greyed out from the next start too. A command that does work clears it.
 */
internal object RemoteAbility {
    private const val PREFS = "bloo-remote-ability"
    private const val KEY_NO_LOCK = "noRemoteLock"

    fun noRemoteLock(context: android.content.Context): Set<String> =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getStringSet(KEY_NO_LOCK, emptySet()).orEmpty()

    fun setNoRemoteLock(context: android.content.Context, vin: String, unavailable: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        val now = prefs.getStringSet(KEY_NO_LOCK, emptySet()).orEmpty().toMutableSet()
        if (if (unavailable) now.add(vin) else now.remove(vin)) prefs.edit { putStringSet(KEY_NO_LOCK, now) }
    }
}

/** Two door commands in a row that the car never did mean this account cannot send them; one that the car did clears that. */
private const val DOOR_NOT_DONE_LIMIT = 2

/**
 * Counts a door command's outcome for [vin] ([key] "vin:doors" only; other commands are ignored). After [DOOR_NOT_DONE_LIMIT] in a row
 * not done, remote lock is marked unavailable for the car (greyed controls, remembered); one done clears it.
 */
internal fun AppViewModel.noteDoorCommand(vin: String, key: String, done: Boolean) {
    if (!key.endsWith(":doors")) return
    if (done) {
        doorCommandsNotDone.remove(vin)
        if (vin in _state.value.remoteLockUnavailable) {
            RemoteAbility.setNoRemoteLock(getApplication(), vin, false)
            _state.update { it.copy(remoteLockUnavailable = it.remoteLockUnavailable - vin) }
        }
        return
    }
    val count = (doorCommandsNotDone[vin] ?: 0) + 1
    doorCommandsNotDone[vin] = count
    if (count >= DOOR_NOT_DONE_LIMIT && vin !in _state.value.remoteLockUnavailable) {
        AppLog.log("Remote lock looks unavailable on this account for a car: $count door commands taken by the server, none done by the car")
        RemoteAbility.setNoRemoteLock(getApplication(), vin, true)
        _state.update { it.copy(remoteLockUnavailable = it.remoteLockUnavailable + vin) }
    }
}

/** Clears what was learned about [vin]'s remote lock, so its controls work again (the account may have gained access since). */
fun AppViewModel.retryRemoteLock(vin: String) {
    doorCommandsNotDone.remove(vin)
    RemoteAbility.setNoRemoteLock(getApplication(), vin, false)
    _state.update { it.copy(remoteLockUnavailable = it.remoteLockUnavailable - vin) }
}
