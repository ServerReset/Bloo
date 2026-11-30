package com.bloo.bluelink.data

/**
 * Retired setting keys, so removed settings don't live on in every store and the Drive file. To retire one, add its key
 * (or per-car prefix) and bump [VERSION]; new settings need no registration.
 */
object SyncSchema {
    /** Bumped whenever keys are retired or a migration is added. */
    const val VERSION = 3

    /** Exact keys of settings that no longer exist. */
    val DEPRECATED_KEYS: Set<String> = setOf(
        "show_search",                      // the search bubble is always on now
        "cover_settings_hint_dismissed",    // the flip-cover screen is gone
        "pebble_outline",                   // pebbles always have their outline now
        "aurora_motion",                    // the aurora always moves, and stands still under battery saver
    )

    /** Per-car (VIN-suffixed) key families that no longer exist. */
    val DEPRECATED_PREFIXES: List<String> = listOf(
        // AutoLock behaviours that are now always-on or removed.
        "autolock_use_activity_",
        "autolock_dont_lock_if_open_",
        "autolock_use_bt_",
        "autolock_use_geofence_",
        "autolock_geofence_radius_",
    )

    fun isDeprecated(name: String): Boolean =
        name in DEPRECATED_KEYS || DEPRECATED_PREFIXES.any { name.startsWith(it) }
}
