package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bloo.bluelink.autolock.AutoLockConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [autoLockConfigFrom] / [autoLockConfiguredVinsFrom]: what a stored AutoLock configuration and
 * the enabled-car registry decode to, defaults included. The decode defaults are deliberately
 * not the data class defaults (a never-written dry-run reads false here, whatever
 * [AutoLockConfig]'s own default says), and that is exactly what these pins record.
 */
class AutoLockDecodeTest {

    private fun prefs(vararg pairs: Pair<String, Any>) = mutablePreferencesOf(
        *pairs.map { (k, v) ->
            when (v) {
                is Boolean -> booleanPreferencesKey(k) to v
                else -> stringPreferencesKey(k) to v.toString()
            }
        }.toTypedArray(),
    )

    @Test fun anUnwrittenConfigDecodesToSafeDefaults() {
        assertEquals(
            AutoLockConfig(
                enabled = false,
                deviceAddress = null,
                deviceName = null,
                graceSeconds = 30,
                dryRun = false,
                requireWalk = true,
            ),
            autoLockConfigFrom("V1", mutablePreferencesOf()),
        )
    }

    @Test fun storedValuesWinAndGarbageGraceFallsBack() {
        val stored = prefs(
            "autolock_enabled_V1" to true,
            "autolock_device_addr_V1" to "AA:BB:CC:DD:EE:FF",
            "autolock_device_name_V1" to "Daisys IONIQ 5",
            "autolock_grace_V1" to "45",
            "autolock_dry_run_V1" to true,
            "autolock_require_walk_V1" to false,
        )
        assertEquals(
            AutoLockConfig(
                enabled = true,
                deviceAddress = "AA:BB:CC:DD:EE:FF",
                deviceName = "Daisys IONIQ 5",
                graceSeconds = 45,
                dryRun = true,
                requireWalk = false,
            ),
            autoLockConfigFrom("V1", stored),
        )
        assertEquals(30, autoLockConfigFrom("V1", prefs("autolock_grace_V1" to "abc")).graceSeconds)
        assertEquals(0, autoLockConfigFrom("V1", prefs("autolock_grace_V1" to "0")).graceSeconds)
    }

    @Test fun oneCarsStoredConfigDoesNotLeakIntoAnothers() {
        val stored = prefs(
            "autolock_enabled_V1" to true,
            "autolock_device_addr_V1" to "AA:BB",
            "autolock_grace_V1" to "9",
        )
        val other = autoLockConfigFrom("V2", stored)
        assertEquals(false, other.enabled)
        assertEquals(null, other.deviceAddress)
        assertEquals(30, other.graceSeconds)
    }

    @Test fun theRegistrySplitsOnCommasAndDropsBlanks() {
        assertEquals(emptyList(), autoLockConfiguredVinsFrom(mutablePreferencesOf()))
        assertEquals(emptyList(), autoLockConfiguredVinsFrom(prefs(PrefKeys.AUTOLOCK_VINS to "")))
        assertEquals(
            listOf("V1", "V2"),
            autoLockConfiguredVinsFrom(prefs(PrefKeys.AUTOLOCK_VINS to "V1,V2")),
        )
        assertEquals(
            listOf("V1", "V2"),
            autoLockConfiguredVinsFrom(prefs(PrefKeys.AUTOLOCK_VINS to "V1,,V2,")),
        )
        // No trimming and no deduplication: segments pass through as written.
        assertEquals(
            listOf(" V1 ", "V1"),
            autoLockConfiguredVinsFrom(prefs(PrefKeys.AUTOLOCK_VINS to " V1 ,V1")),
        )
    }
}
