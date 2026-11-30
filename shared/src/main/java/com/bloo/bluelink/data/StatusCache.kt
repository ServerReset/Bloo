package com.bloo.bluelink.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import com.bloo.bluelink.suspendRunCatching

// Corruption handler: a damaged file resets to empty instead of throwing from the cold-start read.
private val Context.statusCacheStore by safePreferencesDataStore("bloo_status_cache")

// One JSON blob under one key, maps keyed by VIN; fields default to empty so partial payloads parse.
@Serializable
private data class CachePayload(
    val statuses: Map<String, VehicleStatus> = emptyMap(),
    val locations: Map<String, GeoLocation> = emptyMap(),
    val placeNames: Map<String, String> = emptyMap(), // reverse-geocoded label per VIN, cached to avoid re-geocoding
    val fetched: Map<String, Long> = emptyMap(), // epoch-millis timestamp of when each VIN's data was fetched
)

/**
 * On-disk cache of the last fetched status/location per VIN, so the UI can show
 * stale-but-useful data (locks, parked/driving, last location) immediately on a
 * cold start, until a command is sent or the user refreshes.
 */
class StatusCache(private val context: Context) {
    // encodeDefaults so an older app version (after a rollback) still finds every key.
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val key = stringPreferencesKey(PrefKeys.PAYLOAD)

    data class Cached(
        val statuses: Map<String, VehicleStatus>,
        val locations: Map<String, GeoLocation>,
        val placeNames: Map<String, String>,
        val fetched: Map<String, Long>,
    )

    /** Forces the first DataStore read on the warm-up thread, out of the first frames' budget. */
    suspend fun warmUp() {
        suspendRunCatching { context.statusCacheStore.data.first() }
    }

    /** One-shot read; absent or corrupt data yields an empty cache, so it never blocks startup. */
    suspend fun load(): Cached = withContext(Dispatchers.IO) {
        StartupTrace.markIfStarting(StartupLabels.STATUS_CACHE_LOAD_BEGIN)
        // IO: callers are on Main.immediate, and this decode is the largest CPU cost at startup.
        val raw = context.statusCacheStore.data.first()[key]
        val p = raw?.let { runCatching { json.decodeFromString(CachePayload.serializer(), it) }.getOrNull() }
            ?: CachePayload()
        Cached(p.statuses, p.locations, p.placeNames, p.fetched)
    }

    /** Replaces the whole cache atomically; callers pass the full merged state. */
    suspend fun save(
        statuses: Map<String, VehicleStatus>,
        locations: Map<String, GeoLocation>,
        placeNames: Map<String, String>,
        fetched: Map<String, Long>,
    ) {
        // IO, as in load(): it encodes every car's data and runs once per car at cold start.
        withContext(Dispatchers.IO) {
            context.statusCacheStore.edit {
                it[key] = json.encodeToString(
                    CachePayload.serializer(),
                    CachePayload(statuses, locations, placeNames, fetched),
                )
            }
        }
    }

    /** Wipes the cache on sign-out: account telemetry (GPS, lock state, places) is plaintext and must not survive logout. */
    suspend fun clear() {
        withContext(Dispatchers.IO) {
            context.statusCacheStore.edit { it.remove(key) }
        }
    }
}
