package com.bloo.bluelink.ui

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.Vehicle

/**
 * How often the selected charging car is fetched while on screen, so its charge bar follows. The background
 * LiveChargePollWorker is for the notification and runs far less often.
 */
internal const val CHARGING_POLL_MS = 30_000L

/** The car the garage is on, or null when there is none. */
private fun AppViewModel.selectedVehicleOrNull(): Vehicle? =
    _state.value.vehicles.getOrNull(_currentIndex.value)

/** Whether [v] is charging, by the status the app holds for it. */
internal fun AppViewModel.isChargingNow(v: Vehicle?): Boolean =
    v != null && _state.value.statusFor(v)?.evStatus?.batteryCharge == true

/**
 * Quietly fetches the selected car's status if it is charging. Called on foreground and page settle, so the bar is
 * current when looked at.
 */
fun AppViewModel.refreshSelectedIfCharging() {
    val v = selectedVehicleOrNull() ?: return
    if (!isChargingNow(v)) return
    // A settle only reads if the last read is old: otherwise quick swipes each sent a request whose reply landed mid-swipe.
    val now = System.currentTimeMillis()
    if (now - (lastChargeRefreshMs[v.vin] ?: 0L) < CHARGE_REFRESH_MIN_GAP_MS) return
    lastChargeRefreshMs[v.vin] = now
    // A live read wakes the car and counts against the daily limit; a charging car reports to the server on its own, so
    // the server copy is read in between and the car asked at most every few minutes.
    val live = now - (lastLiveChargeRefreshMs[v.vin] ?: 0L) >= LIVE_CHARGE_REFRESH_GAP_MS
    if (live) lastLiveChargeRefreshMs[v.vin] = now
    loadStatus(v, refresh = live, errorMessage = "Charge refresh failed", surfaceErrors = false)
}

/** When each car was last asked directly (a live, car-waking read) while charging. */
private val lastLiveChargeRefreshMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

/** The shortest gap between two live charge reads of the same car; the server's copy is read in between. */
private const val LIVE_CHARGE_REFRESH_GAP_MS = 5L * 60_000L

/** When each car's charge status was last asked for, so a settle does not ask again straight away. */
private val lastChargeRefreshMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

/** The shortest gap between two charge refreshes for the same car. */
private const val CHARGE_REFRESH_MIN_GAP_MS = 20_000L

/** While the app is on screen, keep the selected car's status fresh every [CHARGING_POLL_MS] for as long as it is charging. */
internal fun AppViewModel.startChargingPoll() {
    viewModelScope.launch {
        appForeground.collectLatest { onScreen ->
            if (!onScreen) return@collectLatest
            refreshSelectedIfCharging()
            while (true) {
                delay(CHARGING_POLL_MS)
                refreshSelectedIfCharging()
            }
        }
    }
}
