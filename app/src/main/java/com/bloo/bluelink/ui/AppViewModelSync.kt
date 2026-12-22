package com.bloo.bluelink.ui

import com.bloo.uicommon.ToastKind

import com.bloo.bluelink.data.readUriText
import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.SyncMerge
import com.bloo.bluelink.data.exportSettingsJson
import com.bloo.bluelink.data.importSettingsJson
import com.bloo.bluelink.data.performMainToMainSync
import com.bloo.bluelink.data.removeSyncedDevice
import com.bloo.bluelink.data.requestPullFromPrimary
import com.bloo.bluelink.data.resetSyncStateForNewFile
import com.bloo.bluelink.data.setLastSyncError
import com.bloo.bluelink.data.setPrimaryDevice
import com.bloo.bluelink.data.setSyncDeviceName
import com.bloo.bluelink.data.setSyncUri
import com.bloo.bluelink.data.setSyncWifiOnly
import com.bloo.bluelink.data.syncFileFingerprint
import com.bloo.bluelink.data.testSyncRoundTrip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.bloo.uicommon.content
import com.bloo.bluelink.wear.PhoneWatchSyncService
import com.bloo.bluelink.wear.WatchPresence
import androidx.core.content.FileProvider

// --- Settings export/import and Drive auto-sync --

/**
 * Shares a full settings backup as a real file, not EXTRA_TEXT, which most file-saving targets (Drive, Files, email)
 * do not accept.
 */
fun AppViewModel.exportSettings(context: android.content.Context) = viewModelScope.launch {
    val json = settingsStore.exportSettingsJson()
    val uri = withContext(Dispatchers.IO) {
        runCatching {
            val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
            val file = java.io.File(dir, "bloo_settings_backup.json")
            file.writeText(json)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    }
    if (uri == null) {
        postMessage(strings().backupPrepareFailed)
        return@launch
    }
    runCatching {
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            // The grant travels with ClipData; EXTRA_STREAM alone is not enough for every target.
            clipData = android.content.ClipData.newRawUri(strings().blooSettingsBackupSubject, uri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, strings().blooSettingsBackupSubject)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            android.content.Intent.createChooser(intent, strings().exportSettingsChooser)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        AppLog.log("Settings exported")
    }.onFailure { postMessage(strings().shareSheetFailed) }
}

/** Restore a full settings backup from a user-picked JSON file. */
fun AppViewModel.importSettings(context: android.content.Context, uri: android.net.Uri) = viewModelScope.launch {
    val json = withContext(Dispatchers.IO) {
        context.readUriText(uri)
    }
    if (json == null) {
        postMessage(strings().couldntReadFile)
        AppLog.log("⚠ Settings import: could not read file")
        return@launch
    }
    val error = settingsStore.importSettingsJson(json)
    AppLog.log(if (error == null) "Settings imported from backup" else "⚠ Settings import: $error")
    postMessage(error ?: strings().settingsRestored, if (error == null) ToastKind.SUCCESS else ToastKind.ERROR)
    if (error == null) {
        // Refresh loaded cars' local config so the restore shows immediately.
        refreshLocalCarConfig()
    }
}

/**
 * Takes a persisted grant on the sync file; without one access is lost when the process dies and every sync fails, so
 * sync is refused with a message instead.
 */
private fun AppViewModel.persistSyncUriOrReport(uri: android.net.Uri): Boolean {
    val granted = runCatching {
        getApplication<android.app.Application>().contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
    }.isSuccess
    if (!granted) {
        AppLog.log("⚠ Drive sync: couldn't get persistent access to that file")
        showError(strings().couldntKeepAccess)
    }
    return granted
}

/** Set up auto-sync: store a Drive URI for automatic backup on each refresh. */
fun AppViewModel.setSyncUri(uri: android.net.Uri) = viewModelScope.launch {
    if (!persistSyncUriOrReport(uri)) return@launch
    AppLog.log("Drive auto-sync enabled")
    // Reset per-file sync gate state first: stale hash/synced-ever/lastSync/dirty would block adoption. Re-arms join-adopt.
    settingsStore.resetSyncStateForNewFile()
    settingsStore.setSyncUri(uri.toString())
    _syncStatus.update { cur -> cur.copy(uri = uri.toString()) }
    // Push right away rather than waiting for the next refresh; see runDriveSyncNow.
    runDriveSyncNow()
}

/** Disable auto-sync. */
fun AppViewModel.clearSyncUri() = viewModelScope.launch {
    settingsStore.setSyncUri(null)
    // Also drop any stale error (in-memory and persisted) so re-enabling doesn't flash it.
    settingsStore.setLastSyncError(null)
    _syncStatus.update { cur -> cur.copy(uri = null, error = null) }
    AppLog.log("Drive auto-sync disabled")
}

/** Joins an existing Drive sync file: confirm it is readable, take a persisted grant, reset gate state, run one pass. */
fun AppViewModel.importSettingsAndSync(context: android.content.Context, uri: android.net.Uri) = viewModelScope.launch {
    importSettingsAndSyncSuspend(context, uri)
}

/**
 * Suspending body of [importSettingsAndSync], so [restoreFromSyncThenContinue] can await it. Returns whether the join
 * succeeded, not whether there was anything to adopt.
 */
internal suspend fun AppViewModel.importSettingsAndSyncSuspend(context: android.content.Context, uri: android.net.Uri): Boolean {
    // Read once only to confirm the file is reachable; do NOT import it here.
    val readable = withContext(Dispatchers.IO) {
        context.readUriText(uri) != null
    }
    if (!readable) AppLog.log("⚠ Drive sync: couldn't read the picked file (will still try to enable sync)")
    if (!persistSyncUriOrReport(uri)) return false
    // Reset per-file gate state (synced_ever cleared) so join-adopt arms, then point sync at it.
    settingsStore.resetSyncStateForNewFile()
    settingsStore.setSyncUri(uri.toString())
    _syncStatus.update { cur -> cur.copy(uri = uri.toString()) }
    postMessage(strings().autoSyncEnabledMsg, ToastKind.SUCCESS)
    runDriveSyncNow()
    if (_syncStatus.value.error == null) refreshLocalCarConfig()
    return true
}

/** Set Wi-Fi only vs any network for auto-sync. */
fun AppViewModel.setSyncWifiOnly(wifiOnly: Boolean) = viewModelScope.launch {
    AppLog.log("Drive sync: ${if (wifiOnly) "Wi-Fi only" else "any network"}")
    settingsStore.setSyncWifiOnly(wifiOnly)
    _syncStatus.update { cur -> cur.copy(wifiOnly = wifiOnly) }
}

/** Surfaces the outcome as a snackbar. */
fun AppViewModel.syncNow() {
    if (_syncStatus.value.uri == null) return
    viewModelScope.launch {
        runDriveSyncNow()
        val err = _syncStatus.value.error
        if (err == null) reportInfo(strings().syncedWithDrive) else reportError(strings().syncFailedTpl.replace("%1\$s", err))
    }
}

/** Makes [id] the primary device (source of truth and tiebreaker); written to Drive on the next pass. */
fun AppViewModel.setPrimaryDevice(id: String) {
    viewModelScope.launch {
        settingsStore.setPrimaryDevice(id)
        // Shown at once in the new order (the device on top, the old primary just under it); the next pass writes the same order.
        _syncDevices.value = SyncMerge.orderDevices(_syncDevices.value, id)
        _syncIdentity.update { cur -> cur.copy(primaryId = id) }
        runDriveSyncNow()
    }
}

fun AppViewModel.pullFromPrimary() {
    if (_syncStatus.value.uri == null) return
    viewModelScope.launch {
        settingsStore.requestPullFromPrimary()
        runDriveSyncNow()
        val err = _syncStatus.value.error
        if (err == null) reportInfo(strings().pulledLatestSettings) else reportError(strings().couldntPullTpl.replace("%1\$s", err))
    }
}

/** Renames this device in the sync registry; republished on the next pass. */
fun AppViewModel.renameThisDevice(name: String) {
    val trimmed = name.trim()
    viewModelScope.launch {
        settingsStore.setSyncDeviceName(name)
        // Rows draw names from the device entries, so rename the entry too or the row lags until the next pass.
        _syncDevices.value = _syncDevices.value.map { if (it.id == _syncIdentity.value.deviceId) it.copy(name = trimmed) else it }
        _syncIdentity.update { cur -> cur.copy(deviceName = trimmed) }
        runDriveSyncNow()
    }
}

/** Removes [id] from the synced devices: a courtesy prune, not a ban (see [SettingsStore.removeSyncedDevice]). */
fun AppViewModel.removeSyncedDevice(id: String) {
    viewModelScope.launch {
        settingsStore.removeSyncedDevice(id)
        _syncDevices.value = _syncDevices.value.filterNot { d -> d.id == id }
        runDriveSyncNow()
    }
}

/** "Test sync": a non-destructive permission/read/write/verify round-trip on the real Drive file, reported as a snackbar. */
fun AppViewModel.testSync() {
    viewModelScope.launch {
        val result = withContext(Dispatchers.IO) { settingsStore.testSyncRoundTrip() }
        if (result.ok) reportInfo(result.message) else reportError(result.message)
    }
}

/** Run right after enabling sync, so it pushes/pulls at once instead of waiting for the refresh collector. */
internal suspend fun AppViewModel.runDriveSyncNow() {
    val watch = WatchPresence.watch.value
    val outcome = withContext(Dispatchers.IO) {
        settingsStore.performMainToMainSync(connectedWatchId = watch?.id, connectedWatchName = watch?.name)
    }
    // Recompute the file biometric each pass; it is derived purely from the persisted URI.
    val fingerprint = withContext(Dispatchers.IO) { settingsStore.syncFileFingerprint() }
    if (outcome.ran) {
        if (outcome.imported) {
            refreshLocalCarConfig()
            // Another device may have flipped the AI switches.
            refreshAiSettings()
            // ...or changed what the watch shows (its face controls, effects, climate presets): hand it over now.
            PhoneWatchSyncService.pushNow(getApplication())
        }
        // A transient download failure yields an empty list; keep the last shown one.
        if (outcome.devices.isNotEmpty()) _syncDevices.value = outcome.devices
        _syncIdentity.value = _syncIdentity.value.copy(
            primaryId = outcome.primaryDeviceId ?: _syncIdentity.value.primaryId,
            deviceId = outcome.selfDeviceId ?: _syncIdentity.value.deviceId,
        )
        _state.update {
            it.copy(
                syncFileFingerprint = fingerprint,
            )
        }
    } else {
        _state.update { it.copy(syncFileFingerprint = fingerprint) }
    }
}
