package com.bloo.bluelink.data

import android.os.Build
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import com.bloo.uicommon.content
import com.bloo.bluelink.suspendRunCatching

// --- Sync identity, device registry, and shortcut selection --

/** Enabled shortcut ids ("cmd_vin"); null = never customised (show all). */
suspend fun SettingsStore.enabledShortcuts(): Set<String>? = enabledShortcuts(context.settingsDataStore.data.first())

fun SettingsStore.enabledShortcuts(p: Preferences): Set<String>? {
    val raw = p[stringPreferencesKey(PrefKeys.ENABLED_SHORTCUTS)] ?: return null
    return raw.split(",").filter { it.isNotBlank() }.toSet()
}

suspend fun SettingsStore.setEnabledShortcuts(ids: Set<String>) {
    editTracked { it[stringPreferencesKey(PrefKeys.ENABLED_SHORTCUTS)] = ids.joinToString(",") }
}

/** Drive URI for auto-backup; null when not configured. */
suspend fun SettingsStore.syncUri(): String? = syncUri(context.settingsDataStore.data.first())

fun SettingsStore.syncUri(p: Preferences): String? =
    p[stringPreferencesKey(PrefKeys.SYNC_URI)]?.takeIf { it.isNotBlank() }

/** A short code for the Drive file this device syncs to, so two devices can check they're on the
 *  same file (Drive allows duplicate names). Null when sync isn't set up. */
suspend fun SettingsStore.syncFileFingerprint(): String? = syncFileFingerprint(context.settingsDataStore.data.first())

fun SettingsStore.syncFileFingerprint(p: Preferences): String? {
    if (syncUri(p) == null) return null
    // The content-based `_fileId`, not the URI: SAF URIs differ per device for the same file.
    val id = p[stringPreferencesKey(PrefKeys.SYNC_FILE_ID)] ?: return null
    // First 6 hex of a SHA-256 of the id: comparable at a glance without showing the UUID.
    val hash = java.security.MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
    return hash.take(3).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

/** The content-based file id this device has cached, or null (see [performMainToMainSync]). */
internal suspend fun SettingsStore.syncFileId(): String? =
    context.settingsDataStore.data.first()[stringPreferencesKey(PrefKeys.SYNC_FILE_ID)]?.takeIf { it.isNotBlank() }

internal suspend fun SettingsStore.setSyncFileId(id: String) {
    context.settingsDataStore.edit { it[stringPreferencesKey(PrefKeys.SYNC_FILE_ID)] = id }
}

suspend fun SettingsStore.setSyncUri(uri: String?) {
    editTracked {
        val key = stringPreferencesKey(PrefKeys.SYNC_URI)
        it.putNonBlank(key, uri)
    }
}

/** Timestamp (ms) of the last successful bidirectional sync. */
suspend fun SettingsStore.lastSyncMs(): Long = lastSyncMs(context.settingsDataStore.data.first())

fun SettingsStore.lastSyncMs(p: Preferences): Long =
    p[stringPreferencesKey(PrefKeys.SYNC_LAST_MS)]?.toLongOrNull() ?: 0L

suspend fun SettingsStore.setLastSyncMs(ms: Long) {
    editTracked { it[stringPreferencesKey(PrefKeys.SYNC_LAST_MS)] = ms.toString() }
}

/** Persisted so a background worker's failure still shows in Settings next time. */
suspend fun SettingsStore.lastSyncError(): String? = lastSyncError(context.settingsDataStore.data.first())

fun SettingsStore.lastSyncError(p: Preferences): String? = p[stringPreferencesKey(PrefKeys.SYNC_LAST_ERROR)]

suspend fun SettingsStore.setLastSyncError(error: String?) {
    editTracked { if (error == null) it.remove(stringPreferencesKey(PrefKeys.SYNC_LAST_ERROR)) else it[stringPreferencesKey(PrefKeys.SYNC_LAST_ERROR)] = error }
}

/** Wi-Fi only sync (true) or any network (false). */
suspend fun SettingsStore.syncWifiOnly(): Boolean = syncWifiOnly(context.settingsDataStore.data.first())

fun SettingsStore.syncWifiOnly(p: Preferences): Boolean =
    p.flag(stringPreferencesKey(PrefKeys.SYNC_WIFI), true)

suspend fun SettingsStore.setSyncWifiOnly(value: Boolean) {
    editTracked { it[stringPreferencesKey(PrefKeys.SYNC_WIFI)] = value.toString() }
}

/** A stable per-install random id in the sync registry, minted lazily; no hardware id, for privacy. */
suspend fun SettingsStore.syncDeviceId(): String {
    val existing = context.settingsDataStore.data.first()[stringPreferencesKey(PrefKeys.SYNC_DEVICE_ID)]
    if (!existing.isNullOrBlank()) return existing
    val fresh = java.util.UUID.randomUUID().toString()
    context.settingsDataStore.edit { it[stringPreferencesKey(PrefKeys.SYNC_DEVICE_ID)] = fresh }
    return fresh
}

/** The id from a snapshot, without minting; null before it exists. No DataStore round trip. */
fun SettingsStore.syncDeviceId(p: Preferences): String? = p[stringPreferencesKey(PrefKeys.SYNC_DEVICE_ID)]?.takeIf { it.isNotBlank() }

/** Name in the "your devices" list; the hardware model until renamed. */
suspend fun SettingsStore.syncDeviceName(): String = syncDeviceName(context.settingsDataStore.data.first())

fun SettingsStore.syncDeviceName(p: Preferences): String =
    p[stringPreferencesKey(PrefKeys.SYNC_DEVICE_NAME)]?.takeIf { it.isNotBlank() } ?: Build.MODEL ?: "This device"

suspend fun SettingsStore.setSyncDeviceName(name: String) {
    context.settingsDataStore.edit {
        val k = stringPreferencesKey(PrefKeys.SYNC_DEVICE_NAME)
        if (name.isBlank()) it.remove(k) else it[k] = name.trim()
    }
}

/** Hash of the portable content this device last saw or wrote (the change gate). */
suspend fun SettingsStore.syncLastHash(): String? = syncLastHash(context.settingsDataStore.data.first())

fun SettingsStore.syncLastHash(p: Preferences): String? = p[stringPreferencesKey(PrefKeys.SYNC_LAST_HASH)]?.takeIf { it.isNotBlank() }

suspend fun SettingsStore.setSyncLastHash(hash: String?) {
    context.settingsDataStore.edit {
        val k = stringPreferencesKey(PrefKeys.SYNC_LAST_HASH)
        it.putNonBlank(k, hash)
    }
}

/** Whether this device has ever completed a sync of the CURRENT file. False →
 *  the next pass full-adopts (join-adopt). Reset to false on a file switch. */
suspend fun SettingsStore.syncSyncedEver(): Boolean =
    context.settingsDataStore.data.first()[booleanPreferencesKey(PrefKeys.SYNC_SYNCED_EVER)] ?: false

suspend fun SettingsStore.setSyncSyncedEver(value: Boolean) {
    context.settingsDataStore.edit {
        if (value) it[booleanPreferencesKey(PrefKeys.SYNC_SYNCED_EVER)] = true
        else it.remove(booleanPreferencesKey(PrefKeys.SYNC_SYNCED_EVER))
    }
}

/** One-shot flag: the next sync pass force-adopts the file (used by
 *  "Pull from primary now"). Cleared by the pass that consumes it. */
suspend fun SettingsStore.syncPullPrimary(): Boolean =
    context.settingsDataStore.data.first()[booleanPreferencesKey(PrefKeys.SYNC_PULL_PRIMARY)] ?: false

suspend fun SettingsStore.setSyncPullPrimary(value: Boolean) {
    context.settingsDataStore.edit {
        if (value) it[booleanPreferencesKey(PrefKeys.SYNC_PULL_PRIMARY)] = true
        else it.remove(booleanPreferencesKey(PrefKeys.SYNC_PULL_PRIMARY))
    }
}

/** Cached copy of the last-merged `devices` registry, for offline display in
 *  Settings (the file may not be reachable when Settings opens). */
suspend fun SettingsStore.syncedDevices(): List<SyncMerge.SyncDevice> = syncedDevices(context.settingsDataStore.data.first())

fun SettingsStore.syncedDevices(p: Preferences): List<SyncMerge.SyncDevice> {
    val raw = p[stringPreferencesKey(PrefKeys.SYNC_DEVICES_CACHE)] ?: return emptyList()
    return runCatching { devicesJson.decodeFromString(deviceListSerializer, raw) }.getOrElse { emptyList() }
}

internal suspend fun SettingsStore.setSyncedDevicesCache(devices: List<SyncMerge.SyncDevice>) {
    context.settingsDataStore.edit {
        it[stringPreferencesKey(PrefKeys.SYNC_DEVICES_CACHE)] = devicesJson.encodeToString(deviceListSerializer, devices)
    }
}

/** The primary device id (source of truth), cached device-local for display and
 *  written into the file on the next upload. Null = no primary chosen. */
suspend fun SettingsStore.syncPrimaryDeviceId(): String? = syncPrimaryDeviceId(context.settingsDataStore.data.first())

fun SettingsStore.syncPrimaryDeviceId(p: Preferences): String? =
    p[stringPreferencesKey(PrefKeys.SYNC_PRIMARY_CACHE)]?.takeIf { it.isNotBlank() }

internal suspend fun SettingsStore.setSyncPrimaryCache(id: String?) {
    context.settingsDataStore.edit {
        val k = stringPreferencesKey(PrefKeys.SYNC_PRIMARY_CACHE)
        it.putNonBlank(k, id)
    }
}

/** A primary designation made on THIS device, not yet uploaded. Separate from [syncPrimaryDeviceId],
 *  which caches what the file says; conflating the two stops the primary from changing. */
internal suspend fun SettingsStore.syncPrimaryPending(): String? =
    context.settingsDataStore.data.first()[stringPreferencesKey(PrefKeys.SYNC_PRIMARY_PENDING)]?.takeIf { it.isNotBlank() }

internal suspend fun SettingsStore.setSyncPrimaryPending(id: String?) {
    context.settingsDataStore.edit {
        val k = stringPreferencesKey(PrefKeys.SYNC_PRIMARY_PENDING)
        it.putNonBlank(k, id)
    }
}

/** Designate the primary device; recorded as a pending intent for the next upload and in the display cache. */
suspend fun SettingsStore.setPrimaryDevice(id: String) {
    setSyncPrimaryPending(id)
    setSyncPrimaryCache(id)
}

/** Arm a one-shot force-adopt from the file (the "Pull from primary now" lever). */
suspend fun SettingsStore.requestPullFromPrimary() {
    setSyncPullPrimary(true)
}

/** Device ids queued for removal, not yet uploaded; persisted so a kick survives a restart. */
suspend fun SettingsStore.syncPendingRemovedDeviceIds(): Set<String> {
    val raw = context.settingsDataStore.data.first()[stringPreferencesKey(PrefKeys.SYNC_PENDING_REMOVED_DEVICE_IDS)]
    return raw?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
}

internal suspend fun SettingsStore.setSyncPendingRemovedDeviceIds(ids: Set<String>) {
    context.settingsDataStore.edit {
        val k = stringPreferencesKey(PrefKeys.SYNC_PENDING_REMOVED_DEVICE_IDS)
        if (ids.isEmpty()) it.remove(k) else it[k] = ids.joinToString(",")
    }
}

/**
 * Removes a device from the synced-devices list. Not a ban: a device that syncs again reappears,
 * so a mistaken kick can't lock out one in use. Recorded as a pending intent and stripped from the cache.
 */
suspend fun SettingsStore.removeSyncedDevice(id: String) {
    if (id.isBlank() || id == syncDeviceId()) return
    setSyncPendingRemovedDeviceIds(syncPendingRemovedDeviceIds() + id)
    setSyncedDevicesCache(syncedDevices().filterNot { it.id == id })
}

/** This device's own registry entry, freshly stamped. [appVersion] is best-effort. */
internal suspend fun SettingsStore.selfSyncDevice(nowMs: Long): SyncMerge.SyncDevice {
    val appVersion = suspendRunCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    }.getOrDefault("")
    return SyncMerge.SyncDevice(
        id = syncDeviceId(),
        name = syncDeviceName(),
        model = Build.MODEL ?: "",
        appVersion = appVersion,
        lastSeenMs = nowMs,
        // A watch shares the registry but must never be a primary candidate; FEATURE_WATCH identifies it.
        kind = if (context.packageManager.hasSystemFeature(
                android.content.pm.PackageManager.FEATURE_WATCH,
            )
        ) SyncMerge.KIND_WATCH else SyncMerge.KIND_PHONE,
    )
}
