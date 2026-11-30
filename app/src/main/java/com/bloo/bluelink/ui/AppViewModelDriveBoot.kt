package com.bloo.bluelink.ui

import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import com.bloo.bluelink.data.syncFileChangedRemotely
import android.app.Application
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.dirtyKeysFlow
import com.bloo.bluelink.data.lastSyncError
import com.bloo.bluelink.data.lastSyncMs
import com.bloo.bluelink.data.migrateSchema
import com.bloo.bluelink.data.pruneOrphanPhotos
import com.bloo.bluelink.data.setLastSyncError
import com.bloo.bluelink.data.settingsMode
import com.bloo.bluelink.data.snapshot
import com.bloo.bluelink.data.syncDeviceId
import com.bloo.bluelink.data.syncDeviceName
import com.bloo.bluelink.data.syncFileFingerprint
import com.bloo.bluelink.data.syncPrimaryDeviceId
import com.bloo.bluelink.data.syncUri
import com.bloo.bluelink.data.syncWifiOnly
import com.bloo.bluelink.data.syncedDevices
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// --- Cold-start Drive sync bootstrap --

internal fun AppViewModel.bootstrapDriveSync() {
    if (!driveSyncBootstrapped.compareAndSet(false, true)) return
    StartupTrace.markIfStarting(StartupLabels.BOOTSTRAP_DRIVE_SYNC_ENTERED)
    // Restore auto-sync Drive URI and last sync timestamp from preferences.
    viewModelScope.launch {
        val snap = settingsStore.snapshot()
        StartupTrace.markIfStarting(StartupLabels.BOOTSTRAP_DRIVE_SYNC_PREFS_READ)
        val uri = settingsStore.syncUri(snap)
        val lastSync = settingsStore.lastSyncMs(snap)
        // Restores a failure the background worker hit while the app was closed, so Settings shows it on launch.
        var lastError = settingsStore.lastSyncError(snap)
        if (uri != null) {
            val stillGranted = runCatching {
                getApplication<android.app.Application>().contentResolver.persistedUriPermissions.any {
                    it.uri.toString() == uri && it.isReadPermission && it.isWritePermission
                }
            }.getOrDefault(true)
            if (!stillGranted) {
                lastError = "Lost access to the Drive file. Set up sync again"
                settingsStore.setLastSyncError(lastError)
            }
        }
        val wifiOnly = settingsStore.syncWifiOnly(snap)
        val settingsMode = settingsStore.settingsMode(snap)
        // Restores the cached device registry, so Settings shows "your devices" before the first live sync.
        val cachedDevices = settingsStore.syncedDevices(snap)
        val cachedPrimary = settingsStore.syncPrimaryDeviceId(snap)
        // The suspend, id-minting overload only when no device id has ever been written.
        val myDeviceId = settingsStore.syncDeviceId(snap) ?: settingsStore.syncDeviceId()
        val myDeviceName = settingsStore.syncDeviceName(snap)
        val fileFingerprint = settingsStore.syncFileFingerprint(snap)
        StartupTrace.markIfStarting(StartupLabels.SEED_CLIMATE_PRESETS_STARTING)
        seedDefaultClimatePresets()
        StartupTrace.markIfStarting(StartupLabels.SEED_CLIMATE_PRESETS_DONE)
        _state.update {
            it.copy(
                syncUri = uri, lastSyncMs = lastSync, syncError = lastError, syncWifiOnly = wifiOnly,
                // defaultClimatePresets is set per garage load (see seedDefaultClimatePresets); this block runs once per process.
                settingsMode = settingsMode,
                syncDevices = cachedDevices, syncPrimaryId = cachedPrimary,
                thisDeviceId = myDeviceId, syncDeviceName = myDeviceName,
                syncFileFingerprint = fileFingerprint,
            )
        }
    }
    // Bidirectional auto-sync on refresh: pull newer settings from Drive, then push ours.
    viewModelScope.launch {
        // True only for the launch-time bootstrap pass; a real refresh later still syncs immediately.
        var firstPass = true
        _state.map { it.refreshing }.distinctUntilChanged().collect { wasRefreshing ->
            // The single sync path, so an imported remote is folded into UiState (refreshLocalCarConfig), as in setSyncUri/syncNow.
            if (!wasRefreshing) {
                if (firstPass) {
                    firstPass = false
                    // Only this bootstrap pass is delayed, so it does not compete with the first seconds of a cold start.
                    delay(DRIVE_SYNC_COLD_START_DELAY_MS)
                }
                runDriveSyncNow()
            }
        }
    }
    // Auto-push on any tracked change: every editTracked() of a portable pref adds to the dirty set.
    viewModelScope.launch {
        var pushJob: kotlinx.coroutines.Job? = null
        // No .distinctUntilChanged(): dirtyKeysFlow already dedupes on keys and their values; deduping on the bare set would
        // drop the retry after a failed push.
        settingsStore.dirtyKeysFlow
            .collect { dirty ->
                // Empty = nothing pending: cancel any scheduled push and wait for the next change.
                if (dirty.isEmpty() || _state.value.syncUri == null) {
                    pushJob?.cancel()
                    return@collect
                }
                pushJob?.cancel()
                // viewModelScope.launch: collect{}'s receiver is FlowCollector, not a CoroutineScope.
                pushJob = viewModelScope.launch {
                    kotlinx.coroutines.delay(AUTO_PUSH_DEBOUNCE_MS)
                    runDriveSyncNow()
                }
            }
    }

    // Near-real-time pull: while on screen, check every few seconds for another device's write; foreground checks at once.
    viewModelScope.launch {
        appForeground.collectLatest { foreground ->
            if (!foreground) return@collectLatest
            while (true) {
                if (_state.value.syncUri != null && !_state.value.refreshing &&
                    runCatching { settingsStore.syncFileChangedRemotely() }.getOrDefault(false)
                ) {
                    runDriveSyncNow()
                }
                delay(FOREGROUND_SYNC_POLL_MS)
            }
        }
    }

    // Sweep car photos no pref points at, once per launch: each re-crop writes a new file and strands the old one.
    viewModelScope.launch {
        kotlinx.coroutines.delay(PHOTO_SWEEP_DELAY_MS)
        runCatching { settingsStore.migrateSchema() }
        runCatching { settingsStore.pruneOrphanPhotos() }
    }
}
