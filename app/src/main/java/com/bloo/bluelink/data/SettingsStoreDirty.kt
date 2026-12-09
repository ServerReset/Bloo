package com.bloo.bluelink.data

import kotlinx.coroutines.flow.flowOn
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// --- Drive-sync dirty tracking: the portable keys this device changed since its last sync ---

/**
 * Wraps a settings mutation, recording the keys it changed in the "dirty" set, which
 * [performMainToMainSync] protects so an un-uploaded local edit is never lost.
 */
/**
 * [touchedKeys] is the exact set a mutator writes, when it is cheap to know: passing it skips the
 * before/after copy and full-map diff below. Only pass a set that really is every key the block
 * can change, or a change goes unrecorded and never syncs.
 */
internal suspend fun SettingsStore.editTracked(
    touchedKeys: Set<String>? = null,
    mutate: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
) {
    context.settingsDataStore.edit { prefs ->
        val touched: MutableSet<String>
        if (touchedKeys != null) {
            mutate(prefs)
            touched = HashSet(touchedKeys)
        } else {
            val before = HashMap(prefs.asMap())
            mutate(prefs)
            val after = prefs.asMap()
            touched = mutableSetOf()
            after.forEach { (k, v) -> if (before[k] != v) touched += k.name }
            // Value-identical.
            val afterNames = HashSet<String>(after.size)
            after.keys.forEach { afterNames += it.name }
            before.keys.forEach { k -> if (k.name !in afterNames) touched += k.name }
        }
        // Device-local keys and prefixes never go dirty, or every alert tick would trigger a Drive round-trip.
        touched.removeAll { SyncMerge.isDeviceLocal(it) }
        if (touched.isNotEmpty()) {
            val dirtyKey = stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS)
            val existing = prefs.dirtyKeySet()
            prefs[dirtyKey] = (existing + touched).joinToString(",")
            // A cheap change signal for dirtyKeysFlow: editing the SAME key again leaves the key set
            // unchanged, and hashing every value in the store to notice it was the expensive part.
            prefs[DirtyRev] = (prefs[DirtyRev] ?: 0) + 1
        }
    }
}

/** Bumped by every tracked write that touched a portable key; see [dirtyKeysFlow]. */
private val DirtyRev = androidx.datastore.preferences.core.intPreferencesKey("sync_dirty_rev")

/**
 * Decode the CSV-encoded "sync_dirty_keys" pref into a Set, dropping blanks (an unset/empty
 * value → empty set).
 */
internal fun Preferences.dirtyKeySet(): Set<String> =
    this[stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS)]?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

internal suspend fun SettingsStore.dirtyKeys(): Set<String> =
    context.settingsDataStore.data.first().dirtyKeySet()

/**
 * Reactive view of the dirty set - emits whenever a tracked setting changes (every
 * [editTracked] that touches a portable key appends to it).
 */
val SettingsStore.dirtyKeysFlow: Flow<Set<String>> get() = context.settingsDataStore.data
    // The revision is bumped by every tracked write, so an edit to an already-dirty key still
    // emits, and no per-value hash of the whole store is needed to notice it.
    .map { prefs -> (prefs[DirtyRev] ?: 0) to prefs.dirtyKeySet() }
    .distinctUntilChanged()
    .map { it.second }
    // The map above runs off the main thread: its collector is on Main.immediate, and this
    // re-fires after every tracked write, including the one a car swipe makes.
    .flowOn(kotlinx.coroutines.Dispatchers.Default)

/** Clears [keys] from the dirty set in one edit, leaving keys dirtied after the upload's snapshot. */
internal suspend fun SettingsStore.clearDirtyKeys(keys: Set<String>) {
    context.settingsDataStore.edit { prefs ->
        val dirtyKey = stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS)
        val remaining = prefs.dirtyKeySet() - keys
        if (remaining.isEmpty()) prefs.remove(dirtyKey) else prefs[dirtyKey] = remaining.joinToString(",")
    }
}

/** Stores [value] under [key], or removes [key] when [value] is null or blank. */
internal fun MutablePreferences.putNonBlank(key: Preferences.Key<String>, value: String?) {
    if (value.isNullOrBlank()) remove(key) else this[key] = value
}

/** Stores [value] as text under [key], or removes [key] when [value] is null. */
internal fun MutablePreferences.putOrRemove(key: Preferences.Key<String>, value: Any?) {
    if (value == null) remove(key) else this[key] = value.toString()
}
