package com.bloo.bluelink.ui

import com.bloo.bluelink.data.batteryOf
import com.bloo.bluelink.data.keepingRangeOf
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.newerStatus
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.liveChargeDismissed
import com.bloo.bluelink.data.notificationPrefs
import com.bloo.bluelink.data.setLiveChargeDismissed
import com.bloo.bluelink.data.toGeoLocation
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.ResponseFraming
import com.bloo.bluelink.work.LiveChargePollWorker
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.suspendRunCatching

private const val WeatherInitialDelayMs = 2_000L
private const val WeatherFetchPacingMs = 500L

// --- Per-car status loading and the live-charge bar --

/**
 * Loads, once and in the background, the weather the cards would otherwise fetch the moment they first appear (the Location and Climate
 * cards ask for the car's weather when composed). Done a little after the status loads and one car at a time, so a swipe lands on a page
 * that already has it, rather than showing it a second or so after the page stops: that wait was the network, not drawing.
 */
internal fun AppViewModel.prefetchCardWeather(vehicles: List<Vehicle>) {
    viewModelScope.launch {
        kotlinx.coroutines.delay(WeatherInitialDelayMs)
        for (v in vehicles) {
            if (_weather.value.car[v.vin] == null && !_pending.value.isPending(v.vin, "carWeather")) loadCarWeather(v)
            kotlinx.coroutines.delay(WeatherFetchPacingMs)
        }
        if (_weather.value.home == null) loadHomeWeather()
    }
}

/** Fetches fresh status once per session; cached data shows instantly, but a live pull keeps a warm cache from going stale. */
internal fun AppViewModel.ensureStatus(
    v: Vehicle,
    /** Startup-only: logs when this fetch's status was actually ready, for [loadGarageInner]'s cold-start timeline. */
    logStartupTiming: Boolean = false,
) {
    if (v.vin in sessionFetched) return
    val startedAt = System.currentTimeMillis()
    // Background load: log failures without a toast, so one flaky car does not spam errors.
    loadStatus(
        v, refresh = false, errorMessage = strings().couldNotLoadStatus, surfaceErrors = false,
        // onStatusApplied, not logSuccess: logSuccess waits for the whole body (geocode up to GEOCODE_TIMEOUT_MS, alerts,
        // persistence), none of which the pebbles need.
        onStatusApplied = if (logStartupTiming) {
            {
                logStartup(
                    "loadGarageInner: current car's status applied to state in " +
                        "${System.currentTimeMillis() - startedAt}ms",
                )
            }
        } else null,
        logSuccess = if (logStartupTiming) {
            {
                "loadGarageInner: current car's status fetch FULLY done (incl. geocode/" +
                    "alerts/persist) in ${System.currentTimeMillis() - startedAt}ms " +
                    "(+${System.currentTimeMillis() - coldStartAt}ms since app start)"
            }
        } else null,
        logStartupTiming = logStartupTiming,
    )
}

fun AppViewModel.refreshStatus(v: Vehicle) {
    loadStatus(
        v, refresh = true, errorMessage = strings().refreshFailed,
        logSuccess = { "Status refreshed for ${v.name}" }, surfaceErrors = true,
    )
    // A manual refresh is when the user wants everything current, so also run the (debounced) update check.
    checkForUpdate()
    refreshDeviceLocation()
}

/** Fetches one car's status. */
internal fun AppViewModel.loadStatus(
    v: Vehicle,
    refresh: Boolean,
    errorMessage: String,
    // A lazy supplier so a caller can measure elapsed time at completion; an eager String would always read "0ms".
    logSuccess: (() -> String)? = null,
    surfaceErrors: Boolean = true,
    // Fires the instant the fetched status lands in `_state`, not when this function finishes.
    onStatusApplied: (() -> Unit)? = null,
    // Startup-only: logs coroutine start and mutex acquisition, splitting a slow "status applied" into dispatch wait,
    // mutex wait and network time.
    logStartupTiming: Boolean = false,
) {
    val calledAt = System.currentTimeMillis()
    // Keyed on (vin, refresh) so a pull-to-refresh is never deduped behind a queued background fetch for the same car.
    val inFlightKey = "${v.vin}:$refresh"
    synchronized(statusInFlight) {
        if (!statusInFlight.add(inFlightKey)) return
        if (surfaceErrors) surfaceInFlight.add(v.vin)
    }
    // Spinner and settle haptic only for user refreshes; background fetches leave `refreshing` alone.
    if (surfaceErrors) {
        _refreshing.value = true
        _refreshingVins.update { it + v.vin }
    }
    viewModelScope.launch {
        if (logStartupTiming) {
            logStartup(
                "loadStatus: coroutine dispatched in ${System.currentTimeMillis() - calledAt}ms " +
                    "(time for Main to schedule it -- a big number here means Main was busy " +
                    "with something else, not the network)",
            )
        }
        try {
            // Only status() needs the account-wide mutex (Blue Link 502s on overlap); exit it before the slow local follow-up
            // (alerts, Geocoder) so other fetches are not stalled.
            val beforeLockAt = System.currentTimeMillis()
            val s = statusMutex.withLock {
                if (logStartupTiming) {
                    logStartup("loadStatus: statusMutex acquired in ${System.currentTimeMillis() - beforeLockAt}ms")
                }
                repoFor(v).status(v, refresh = refresh)
            }
            s?.let { fetched ->
                // A plain fetch can answer with a server snapshot older than what is on screen (issue #13): keep the newer.
                val held = _statuses.value[v.vin]
                val newest = newerStatus(held, fetched, refresh)
                val status = newest.keepingRangeOf(held, batteryOf(v, powertrains.value))
                if (newest !== fetched) {
                    AppLog.log("status: the server's snapshot is older than the one shown; keeping the newer one")
                }
                // The status payload carries last-known GPS for free, avoiding the rate-limited findMyCar (as the official app does).
                val statusLoc = status.toGeoLocation()
                _statuses.update { it + (v.vin to status) }
                // When the car's information was last refreshed: the header's first chip. Only a locate recorded it before, so the
                // chip was all but never there.
                _lastFetched.update { it + (v.vin to System.currentTimeMillis()) }
                if (statusLoc != null) _locations.update { it + (v.vin to statusLoc) }
                onStatusApplied?.invoke()
                persistSnapshots()
                persistCache()
                checkAlerts(v, status)
                // Auto-AI: refresh the summary off the new data if enabled.
                autoSummarize(v)
                statusLoc?.let { loc ->
                    if (applyPlace(v, loc)) {
                        // Re-persist with the label, so the next cold start shows the right place; only when a label arrived.
                        persistCache()
                    }
                }
                // Mark fetched only on a non-null status, so a car that returned null (asleep) is retried when viewed.
                sessionFetched.add(v.vin)
            }
            logSuccess?.let { AppLog.log(it()) }
        } catch (e: Exception) {
            rethrowIfCancellation(e)
            val msg = ResponseFraming.userMessage(e)
                ?: e.message
                ?: errorMessage
            AppLog.log("⚠ ${v.name}: $msg")
            if (surfaceErrors) showError("${v.name}: $msg")
        } finally {
            // Clear refreshing only when no user-visible fetches remain, so background fetches cannot end the spinner early.
            val noMoreSurface = synchronized(statusInFlight) {
                statusInFlight.remove(inFlightKey)
                // Only clear this VIN's surface entry if THIS call added it (surfaceErrors=true).
                if (surfaceErrors) surfaceInFlight.remove(v.vin)
                surfaceInFlight.isEmpty()
            }
            if (surfaceErrors) _refreshingVins.update { it - v.vin }
            if (noMoreSurface) _refreshing.value = false
        }
    }
}

/** Brings the live-charge notification ([LiveCharge]) in step with what the app just fetched, not only the workers. */
internal suspend fun AppViewModel.refreshLiveChargeBar(vehicles: List<Vehicle>) {
    if (!settingsStore.notificationPrefs().charging) return
    if (!liveChargeDismissalsResetThisSession) {
        liveChargeDismissalsResetThisSession = true
        vehicles.forEach { v ->
            suspendRunCatching {
                if (settingsStore.liveChargeDismissed(v.vin)) settingsStore.setLiveChargeDismissed(v.vin, false)
            }
        }
    }
    val statuses = _statuses.value
    var anyCharging = false
    vehicles.forEach { v ->
        // Only cars we hold a status for: LiveCharge.update cancels on charging = false, and a missing status would delete a
        // bar a worker correctly posted.
        val status = statuses[v.vin] ?: return@forEach
        val ev = status.evStatus
        if (ev?.batteryCharge == true) anyCharging = true
        suspendRunCatching {
            LiveCharge.sync(context = getApplication(), settings = settingsStore, vin = v.vin, carName = v.name, ev = ev)
        }
    }
    if (anyCharging) LiveChargePollWorker.kick(getApplication())
}
