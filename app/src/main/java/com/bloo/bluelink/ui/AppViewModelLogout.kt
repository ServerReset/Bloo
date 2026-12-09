package com.bloo.bluelink.ui

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.aiEnabled
import com.bloo.bluelink.data.autoLockConfiguredVins
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.clearAllAutoLockConfigs
import com.bloo.bluelink.data.lastSyncMs
import com.bloo.bluelink.data.settingsMode
import com.bloo.bluelink.data.syncDeviceName
import com.bloo.bluelink.data.syncUri
import com.bloo.bluelink.data.syncWifiOnly
import kotlinx.coroutines.flow.update
import com.bloo.bluelink.autolock.AutoLockAddresses
import com.bloo.bluelink.autolock.AutoLockController
import com.bloo.bluelink.data.forgetRepository
import kotlinx.coroutines.launch

// --- Sign-out --

/**
 * Signs out of one brand. Server logout is best-effort; credentials and the cached [VehicleRepository] are always
 * dropped. The last account resets [UiState] to login; otherwise the garage reloads.
 */
fun AppViewModel.logout(brand: Brand) {
    viewModelScope.launch {
        runCatching { repoFor(brand).logout() }
        credentialStore.clear(brand)
        repos.remove(brand)
        forgetRepository(brand)
        AppLog.log("Signed out of ${brand.label}")
        val remaining = credentialStore.loadAll()
        if (remaining.isEmpty()) {
            // Full sign-out wipes account-derived telemetry (car GPS, lock, charge, place names) kept as plaintext JSON, so it
            // cannot reload on the next cold start.
            runCatching { statusCache.clear() }
            runCatching { snapshotStore.saveVehicles(emptyList()) }
            // AutoLock config is keyed by VIN; leaving it would make every Bluetooth event check a car that is gone.
            runCatching {
                val autoLockVins = settingsStore.autoLockConfiguredVins()
                AutoLockController.forgetAll(autoLockVins)
                settingsStore.clearAllAutoLockConfigs()
                // The receiver's mirror must go too, or a disconnect would still start an evaluation for a gone car.
                runCatching { AutoLockAddresses.write(getApplication(), emptyMap()) }
            }
            // [ensureStatus] skips any VIN in the add-only `sessionFetched`, so it is cleared with the account.
            sessionFetched.clear()
            // Keep non-account state across the reset: capability probes, Drive sync fields (push gates on `syncUri`) and
            // `settingsMode`. defaultClimatePresets is per VIN, so it is account state.
            val keep = _state.value
            _state.value = UiState(
                screen = Screen.Login, aiSupported = keep.aiSupported, aiEnabled = keep.aiEnabled,
                aiAutoSummarize = keep.aiAutoSummarize, aiAvailability = keep.aiAvailability,
                shizukuAvailable = keep.shizukuAvailable, settingsMode = keep.settingsMode, syncUri = keep.syncUri,
                lastSyncMs = keep.lastSyncMs, syncWifiOnly = keep.syncWifiOnly, syncError = keep.syncError,
                syncDevices = keep.syncDevices, syncPrimaryId = keep.syncPrimaryId, thisDeviceId = keep.thisDeviceId,
                syncDeviceName = keep.syncDeviceName,
            )
            // The slices that live outside UiState are account state too: clearing only the
            // aggregate would leave the last account's cars, statuses and photos readable.
            _vehicles.value = emptyList()
            _statuses.value = emptyMap()
            _locations.value = emptyMap()
            _imageUrls.value = emptyMap()
            _climateSync.value = emptyMap()
            _pending.value = emptySet()
            _awaitingCar.value = emptySet()
            _lastFetched.value = emptyMap()
            _placeNames.value = emptyMap()
            _placeZips.value = emptyMap()
            _weather.value = WeatherSlices()
            _updateAvailable.value = null
            _collapsedPebbles.value = emptySet()
            _seatConfigs.value = emptyMap()
            _remoteActionHistory.value = emptyMap()
            _learned.value = LearnedModels()
            _climatePresets.value = emptyMap()
            _defaultClimatePresets.value = emptyMap()
            _powertrains.value = emptyMap()
            _message.value = null
            _refreshing.value = false
            _deviceLocation.value = null
        } else {
            _state.update { it.copy(accounts = remaining) }
            loadGarage()
        }
    }
}
