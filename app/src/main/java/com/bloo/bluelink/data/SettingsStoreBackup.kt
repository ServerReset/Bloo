package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import com.bloo.uicommon.content
import androidx.datastore.preferences.core.MutablePreferences
import com.bloo.bluelink.suspendRunCatching

// --- Settings backup export/import/merge --

/**
 * Exports every app preference as one portable JSON backup, keeping value types (string or
 * boolean). Credentials live elsewhere and are never included. Car photos ([encodeSyncPhotos])
 * go in a separate "photos" object, since a local `img_$vin` path means nothing on another device.
 */
suspend fun SettingsStore.exportSettingsJson(): String {
    val prefs = SettingsSnapshot.read(context)
    // Key/tombstone selection and typing live in the pure [SyncMerge.buildExport]; this only snapshots
    // Preferences into a map and base64-encodes photos (needs Bitmap).
    val prefsMap: Map<String, Any> = prefs.toNameMap()
    val photos = SyncPhotos.encode(prefs).mapValues { it.value.content }
    return SyncMerge.buildExport(prefsMap, prefs.dirtyKeySet(), photos)
}

/**
 * Why [json] is not a settings backup this build can restore, or null when it is one. Shared by the import and by the share
 * sheet, so a file is judged the same way whichever way it arrives.
 */
internal fun SettingsStore.settingsBackupProblem(json: String): String? = settingsBackupProblemFrom(json)

/** [settingsBackupProblem]'s body, readable without a store so the import gate is pinned by a plain test. */
internal fun settingsBackupProblemFrom(json: String): String? {
    // The store's backupJson/BACKUP_VERSION members are these very values, referenced directly
    // here because a receiver-free function cannot reach the class's members.
    val root = runCatching { BlooBackupJson.parseToJsonElement(json).jsonObject }
        .getOrElse { return "Invalid settings file" }
    // `as?` casts, never `?.jsonPrimitive`: those accessors throw on a wrong kind, and these guards
    // vet a hand-editable file whose `_format`/`prefs` may be the wrong type.
    if ((root["_format"] as? JsonPrimitive)?.contentOrNull != "bloo-settings") return "Not a Bloo settings backup"
    val version = (root["_version"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 1
    if (version > SyncMerge.BACKUP_VERSION) return "This backup was made with a newer version of Bloo. Update the app first."
    if ((root["prefs"] as? JsonObject) == null) return "Settings file has no data"
    if (SyncMerge.parseBackup(json) == null) return "Settings file has no data"
    return null
}

/**
 * Restores settings from a backup produced by [exportSettingsJson], overwriting matching keys.
 * Returns an error message, or null on success. Uses [editTracked] so restored values are pushed
 * by the next Drive sync; photo paths join the same mutation.
 */
suspend fun SettingsStore.importSettingsJson(json: String): String? {
    settingsBackupProblem(json)?.let { return it }
    val root = backupJson.parseToJsonElement(json).jsonObject
    // Key typing and tombstones come from [SyncMerge.parseBackup] (device-local keys excluded); non-null after the check above.
    val plan = SyncMerge.parseBackup(json) ?: return "Settings file has no data"
    val photoPaths = SyncPhotos.apply(context, root["photos"] as? JsonObject)
    editTracked { mut ->
        mut.putTyped(plan.stringPuts, plan.boolPuts)
        photoPaths.forEach { (vin, path) -> mut[stringPreferencesKey("img_$vin")] = path }
        // Propagate tombstones (both key types share names) so a deletion converges.
        mut.removeNamed(plan.removes)
    }
    return null
}

/**
 * Deletes car photos on disk that no preference points at any more (each re-crop writes a fresh
 * `cars/car_<vin>_<millis>.<ext>` and only the `img_$vin` pref is overwritten).
 *
 * `img_$vin` is the only pref holding a local photo path, so an unreferenced file is unreachable;
 * deciding by that set (not by the vehicle list) cannot destroy data when a brand's fetch fails.
 * [MIN_ORPHAN_AGE_MS] guards a file written just before its pref lands.
 */
suspend fun SettingsStore.pruneOrphanPhotos(): Int = withContext(Dispatchers.IO) {
    val dir = java.io.File(context.filesDir, "cars")
    if (!dir.isDirectory) return@withContext 0
    val referenced = SettingsSnapshot.read(context).asMap()
        .filterKeys { it.name.startsWith("img_") }
        .values.filterIsInstance<String>()
        .filter { it.startsWith("/") }
        .toSet()
    val cutoff = System.currentTimeMillis() - MIN_ORPHAN_AGE_MS
    var freed = 0
    dir.listFiles()?.forEach { f ->
        if (!f.isFile || f.absolutePath in referenced || f.lastModified() > cutoff) return@forEach
        if (suspendRunCatching { f.delete() }.getOrDefault(false)) freed++
    }
    if (freed > 0) AppLog.log("Cleaned up $freed orphaned car photo(s)")
    freed
}

/**
 * Merges a Drive-downloaded settings file into local prefs for the automatic bidirectional sync:
 * keys in [protect] (changed locally since the last sync, not yet uploaded) keep their local value,
 * all others come from remote. Unlike [importSettingsJson] it skips [editTracked] so accepted remote
 * values are not re-marked as local changes. Returns whether anything was applied.
 */
internal suspend fun SettingsStore.mergeSettingsJson(json: String, protect: Set<String>): Boolean {
    // Validate up front: a bad remote file returns false (the upload half still proceeds); a newer format skips the import half
    // this round and waits for an update.
    val root = readableBackup(json, "import") ?: return false
    // Also protect photos this device chose itself, or a peer's lossy transport copy would overwrite the
    // original; synced-filename photos still take peer updates.
    val ownPhotoKeys = SettingsSnapshot.read(context).asMap()
        .filterKeys { it.name.startsWith("img_") }
        .filterValues { v ->
            (v as? String)?.let { it.startsWith("/") && !it.endsWith("_synced.jpg") } == true
        }
        .keys.map { it.name }.toSet()
    val photoPaths = SyncPhotos.apply(context, root["photos"] as? JsonObject, protect + ownPhotoKeys)
    editRaw { mut ->
        // Re-read the dirty set from this transaction's live prefs: a local edit between the snapshot and
        // this block (setters hold no sync mutex) must not be clobbered. Live-dirty keys are treated like `protect`.
        val liveDirty = mut.dirtyKeySet()
        val guarded = protect + liveDirty
        // Non-null after the guards above; the return is defensive.
        val plan = SyncMerge.mergePlan(json, guarded) ?: return@editRaw
        mut.putTyped(plan.stringPuts, plan.boolPuts)
        // Same race as `liveDirty`, for setImageUrl.
        photoPaths.forEach { (vin, path) ->
            if ("img_$vin" !in guarded) mut[stringPreferencesKey("img_$vin")] = path
        }
        // Remote deletions (mergePlan already spared protected and device-local keys); both key types.
        mut.removeNamed(plan.removes)
    }
    return true
}

/**
 * Full-adopt: applies EVERY portable key unguarded (the file wins, even over the local dirty set)
 * and clears the dirty set, for a device joining a sync or an explicit "pull from primary". Local car
 * photos stay protected so a join does not replace the user's own. Clearing the dirty set stops
 * adopted values being re-uploaded as local changes.
 */
internal suspend fun SettingsStore.adoptSettingsJson(json: String): Boolean {
    val root = readableBackup(json, "adopt") ?: return false
    // Protect the user's own local car photos across a join-adopt.
    val localImgKeys = SettingsSnapshot.read(context).asMap().keys
        .map { it.name }.filter { it.startsWith("img_") }.toSet()
    val photoPaths = SyncPhotos.apply(context, root["photos"] as? JsonObject, protect = localImgKeys)
    // Unguarded plan: the file wins for every portable pref/tombstone.
    val plan = SyncMerge.parseBackup(json) ?: return false
    editRaw { mut ->
        mut.putTyped(plan.stringPuts, plan.boolPuts)
        photoPaths.forEach { (vin, path) -> mut[stringPreferencesKey("img_$vin")] = path }
        mut.removeNamed(plan.removes)
        // Clear the dirty set in the same transaction: adopted values aren't local edits.
        mut.remove(stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS))
    }
    return true
}

/**
 * Applies a file's values, but never one of a different TYPE than the setting already holds: a wrong-typed
 * value would throw ClassCastException on every read and crash-loop the app.
 */
internal fun MutablePreferences.putTyped(strings: Map<String, String>, bools: Map<String, Boolean>) {
    val held = asMap().mapKeys { it.key.name }
    strings.forEach { (name, value) ->
        val now = held[name]
        if (now == null || now is String) this[stringPreferencesKey(name)] = value
    }
    bools.forEach { (name, value) ->
        val now = held[name]
        if (now == null || now is Boolean) this[booleanPreferencesKey(name)] = value
    }
}

/** The parsed backup when [json] is a settings file this build can read, else null (a newer format is logged as skipping [what]). */
private fun SettingsStore.readableBackup(json: String, what: String): JsonObject? = readableBackupFrom(json, what)

/** [readableBackup]'s body, readable without a store so the gate is pinned by a plain test. */
internal fun readableBackupFrom(json: String, what: String): JsonObject? {
    // The store's backupJson/BACKUP_VERSION members are these very values, referenced directly
    // here because a receiver-free function cannot reach the class's members.
    val root = runCatching { BlooBackupJson.parseToJsonElement(json).jsonObject }.getOrNull() ?: return null
    if ((root["_format"] as? JsonPrimitive)?.contentOrNull != "bloo-settings") return null
    val version = (root["_version"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 1
    if (version > SyncMerge.BACKUP_VERSION) {
        AppLog.log("⚠ Drive sync: remote backup is a newer format ($version > ${SyncMerge.BACKUP_VERSION}), skipping $what")
        return null
    }
    return root.takeIf { it["prefs"] is JsonObject }
}

/** Drops each named setting whichever type it is stored as (names are shared between the string and boolean keys). */
internal fun MutablePreferences.removeNamed(names: Collection<String>) {
    names.forEach { remove(stringPreferencesKey(it)); remove(booleanPreferencesKey(it)) }
}
