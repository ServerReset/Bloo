package com.bloo.bluelink.ui

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.CarAlerts
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.setDefaultClimatePreset
import com.bloo.bluelink.data.setLastVehicleVin
import com.bloo.bluelink.data.setSectionCollapsed
import com.bloo.bluelink.data.setVehicleOrder
import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

/** AppViewModel's car selection, pebble and trip actions, as extensions. */

/** Evaluates [status] against the alert thresholds ([CarAlerts]), notifying per alert and showing the first in-app. */
internal suspend fun AppViewModel.checkAlerts(v: Vehicle, status: VehicleStatus) {
    // The tracked phone location is a better "driving" signal than the status, which often has no fix.
    val alerts = CarAlerts.evaluate(settingsStore, v, status, driving = _state.value.isDriving(v))
    alerts.forEach { Notifications.post(getApplication(), it.id, it.title, it.text, it.actions, it.channelId, it.localOnly) }
    alerts.firstOrNull()?.let { a -> showError(a.text) }
}

// --- App PIN (device unlock PIN) -------------------------------------

// --- Garage / vehicles ----------------------------------------------

/** Switches the visible car, loading its status only if missing, so a car that failed at startup retries when viewed. */
fun AppViewModel.selectIndex(index: Int) {
    val v = _state.value.vehicles.getOrNull(index) ?: return
    // A no-op selection must not emit: an emission recomposes every composed page, and settledPage re-fires on re-settles.
    if (_currentIndex.value == index) {
        ensureStatus(v)
        return
    }
    _currentIndex.value = index
    persist { setLastVehicleVin(v.vin) }
    // After a beat, and only if still on screen: a fetch started at settle would land on the next swipe.
    viewModelScope.launch {
        kotlinx.coroutines.delay(SettleFetchDelayMs)
        if (_currentIndex.value == index) ensureStatus(v)
    }
}

/** How long a car must stay on screen before its status is fetched on a swipe. */
private const val SettleFetchDelayMs = 600L

/** Persist a new car display order (drag-and-drop in Settings). */
fun AppViewModel.reorderVehicles(order: List<Vehicle>) {
    _state.update { s ->
        // Keep the same car selected across a reorder, not the same position.
        val selectedVin = s.vehicles.getOrNull(_currentIndex.value)?.vin
        val newIndex = order.indexOfFirst { it.vin == selectedVin }
        if (newIndex >= 0) _currentIndex.value = newIndex
        s.copy(vehicles = order)
    }
    viewModelScope.launch {
        settingsStore.setVehicleOrder(order.map { it.vin })
        persistSnapshots(order)
    }
}

/** Publishes after [textFieldPublishDebounceMs] of quiet on [key], so text fields do not fan out every keystroke. */
internal fun AppViewModel.publishDebounced(key: String) {
    pendingPublishes[key]?.cancel()
    pendingPublishes[key] = viewModelScope.launch {
        delay(textFieldPublishDebounceMs)
        persistSnapshots()
        pendingPublishes.remove(key)
    }
}

/** Settings cards use this too via [SettingsPseudoVehicle] (only `vin` is read), so they persist like a car's pebble. */
fun AppViewModel.togglePebble(v: Vehicle, section: String) {
    val key = "${v.vin}:$section"
    val collapsedNow = key !in _state.value.collapsedPebbles
    _state.update {
        it.copy(collapsedPebbles = if (collapsedNow) it.collapsedPebbles + key else it.collapsedPebbles - key)
    }
    persist { setSectionCollapsed(v.vin, section, collapsedNow) }
}

/** Fetch recent EV trips once per session (the Trips pebble calls this lazily). */
fun AppViewModel.loadTrips(v: Vehicle) {
    if (v.vin in _state.value.trips || _state.value.isPending(v.vin, "trips")) return
    viewModelScope.launch {
        _state.update { it.copy(pending = it.pending + "${v.vin}:trips") }
        // Cache only on success: a cached empty list on a blip would block any retry for the session.
        val fetched = runCatching { statusMutex.withLock { repoFor(v).trips(v) } }
            .onFailure { e -> AppLog.log("⚠ Trips for ${v.name}: ${e.message ?: "failed"}") }
            .getOrNull()
            ?.filter { (it.distance ?: 0.0) > 0 }
        _state.update {
            it.copy(
                trips = if (fetched != null) it.trips + (v.vin to fetched) else it.trips,
                pending = it.pending - "${v.vin}:trips",
            )
        }
    }
}

// --- Settings / nav --------------------------------------------------

/** Kept in sync by the pager settle effects (see [AppViewModel.onSettingsPageSlot]); a StateFlow skips repeats. */
fun AppViewModel.setOnSettingsPageSlot(value: Boolean) {
    _onSettingsPageSlot.value = value
}

/** Sets or clears the preset the one-tap climate Start runs; restored into [UiState.defaultClimatePresets]. */
fun AppViewModel.setDefaultClimatePreset(vin: String, id: String?) = viewModelScope.launch {
    settingsStore.setDefaultClimatePreset(vin, id)
    // The state write too: UiState.defaultClimatePresets is otherwise populated only once per process in bootstrapDriveSync.
    _state.update {
        it.copy(
            defaultClimatePresets = if (id == null) {
                it.defaultClimatePresets - vin
            } else {
                it.defaultClimatePresets + (vin to id)
            },
        )
    }
}

/** Runs [block] under the app-wide spinner, clearing stale messages first; exceptions become a snackbar. */
internal fun AppViewModel.launchBusy(block: suspend () -> Unit) {
    viewModelScope.launch {
        busyCount.incrementAndGet()
        _state.update { it.copy(loading = true) }
        _message.value = null
        try {
            block()
        } catch (e: Exception) {
            rethrowIfCancellation(e)
            val msg = e.message ?: "Something went wrong"
            reportError(msg)
        } finally {
            // Only the last of overlapping operations lowers the spinner.
            if (busyCount.decrementAndGet() <= 0) _state.update { it.copy(loading = false) }
        }
    }
}
