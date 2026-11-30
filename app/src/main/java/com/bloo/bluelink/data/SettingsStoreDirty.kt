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
internal suspend fun SettingsStore.editTracked(mutate: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
    context.settingsDataStore.edit { prefs ->
        val before = HashMap(prefs.asMap())
        mutate(prefs)
        val after = prefs.asMap()
        val touched = mutableSetOf<String>()
        after.forEach { (k, v) -> if (before[k] != v) touched += k.name }
        // Value-identical.
        val afterNames = HashSet<String>(after.size)
        after.keys.forEach { afterNames += it.name }
        before.keys.forEach { k -> if (k.name !in afterNames) touched += k.name }
        // Device-local keys and prefixes never go dirty, or every alert tick would trigger a Drive round-trip.
        touched.removeAll { SyncMerge.isDeviceLocal(it) }
        if (touched.isNotEmpty()) {
            val dirtyKey = stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS)
            val existing = prefs.dirtyKeySet()
            prefs[dirtyKey] = (existing + touched).joinToString(",")
        }
    }
}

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
    .map { prefs ->
        val keys = prefs.dirtyKeySet()
        // One name -> value map, not a scan per dirty key. Tombstoned keys are absent from
        // prefs and biometric as null, so a delete and a later restore of the same key are
        // correctly distinct.
        val byName = prefs.toNameMap()
        // NUL separator below, and written as the ESCAPE rather than the character.
        keys to keys.sorted().joinToString("\u0000") { "$it=${byName[it]}" }.hashCode()
    }
    .distinctUntilChanged()
    .map { it.first }
    // The whole-store map, sort and hash above run off the main thread: its collector is on Main.immediate,
    // and this re-fires after every tracked write, including the one a car swipe makes.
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
