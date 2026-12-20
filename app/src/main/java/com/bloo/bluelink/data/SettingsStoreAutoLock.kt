package com.bloo.bluelink.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bloo.bluelink.autolock.AutoLockConfig
import com.bloo.bluelink.autolock.AutoLockBluetoothReceiver
import com.bloo.bluelink.ui.AppViewModel

// --- AutoLock: per-car config, the "cars with AutoLock" registry, and sign-out cleanup ---
// Ported from i5-AutoLock (github.com/Vel-San/i5-AutoLock): locks a car when the phone disconnects from
// its Bluetooth, confirmed by a walk, after a grace period, and only when safe (see app/.../autolock/).

suspend fun SettingsStore.autoLockConfig(vin: String): AutoLockConfig =

    autoLockConfig(vin, SettingsSnapshot.read(context))

/** [Preferences]-taking overload: the Bluetooth receiver checks every registered VIN per event, from one snapshot. */
fun SettingsStore.autoLockConfig(vin: String, p: Preferences): AutoLockConfig = autoLockConfigFrom(vin, p)

/** [autoLockConfig]'s body, readable without a store so the decode defaults are pinned by a plain test. */
fun autoLockConfigFrom(vin: String, p: Preferences): AutoLockConfig {
    fun b(key: String, default: Boolean) = p[booleanPreferencesKey(key)] ?: default
    fun s(key: String) = p[stringPreferencesKey(key)]
    fun i(key: String, default: Int) = s(key)?.toIntOrNull() ?: default
    return AutoLockConfig(
        enabled = b("autolock_enabled_$vin", false), deviceAddress = s("autolock_device_addr_$vin"),
        deviceName = s("autolock_device_name_$vin"), graceSeconds = i("autolock_grace_$vin", 30),
        dryRun = b("autolock_dry_run_$vin", false),
        requireWalk = b("autolock_require_walk_$vin", true),
    )
}

/** Every DataStore key one car's [AutoLockConfig] occupies, named once so writes and sign-out
 *  removal can't drift. Includes retired keys so sign-out still clears values older builds wrote. */
private fun SettingsStore.autoLockKeys(vin: String) = listOf(
    booleanPreferencesKey("autolock_enabled_$vin"),
    stringPreferencesKey("autolock_device_addr_$vin"),
    stringPreferencesKey("autolock_device_name_$vin"),
    booleanPreferencesKey("autolock_use_bt_$vin"),
    stringPreferencesKey("autolock_grace_$vin"),
    booleanPreferencesKey("autolock_use_activity_$vin"),
    booleanPreferencesKey("autolock_use_geofence_$vin"),
    stringPreferencesKey("autolock_geofence_radius_$vin"),
    booleanPreferencesKey("autolock_dont_lock_if_open_$vin"),
    booleanPreferencesKey("autolock_dry_run_$vin"),
    booleanPreferencesKey("autolock_require_walk_$vin"),
)

suspend fun SettingsStore.setAutoLockConfig(vin: String, config: AutoLockConfig) {
    editTracked {
        it[booleanPreferencesKey("autolock_enabled_$vin")] = config.enabled
        val addrKey = stringPreferencesKey("autolock_device_addr_$vin")
        if (config.deviceAddress == null) it.remove(addrKey) else it[addrKey] = config.deviceAddress
        val nameKey = stringPreferencesKey("autolock_device_name_$vin")
        if (config.deviceName == null) it.remove(nameKey) else it[nameKey] = config.deviceName
        it[stringPreferencesKey("autolock_grace_$vin")] = config.graceSeconds.toString()
        it[booleanPreferencesKey("autolock_dry_run_$vin")] = config.dryRun
        it[booleanPreferencesKey("autolock_require_walk_$vin")] = config.requireWalk
    }
    // The "cars with AutoLock" registry, which the Bluetooth receiver enumerates per event.
    editTracked {
        val key = stringPreferencesKey(PrefKeys.AUTOLOCK_VINS)
        val current = (it[key] ?: "").split(',').filter { s -> s.isNotBlank() }.toMutableSet()
        if (config.enabled) current += vin else current -= vin
        it[key] = current.joinToString(",")
    }
}

/** Every VIN that has had AutoLock enabled, for [AutoLockBluetoothReceiver] to match a device against. */
suspend fun SettingsStore.autoLockConfiguredVins(): List<String> =

    autoLockConfiguredVins(SettingsSnapshot.read(context))

fun SettingsStore.autoLockConfiguredVins(p: Preferences): List<String> = autoLockConfiguredVinsFrom(p)

/** [autoLockConfiguredVins]'s body, readable without a store so the registry parsing is pinned by a plain test. */
fun autoLockConfiguredVinsFrom(p: Preferences): List<String> =

    (p[stringPreferencesKey(PrefKeys.AUTOLOCK_VINS)] ?: "").split(',').filter { it.isNotBlank() }

/** Forgets AutoLock for every registered car on sign-out (see [AppViewModel.logout]). */
suspend fun SettingsStore.clearAllAutoLockConfigs() {
    val vins = autoLockConfiguredVins()
    if (vins.isEmpty()) return
    editTracked {
        it.remove(stringPreferencesKey(PrefKeys.AUTOLOCK_VINS))
        // remove<T> can't infer T from Key<*>; pinned to Any (safe: remove() only uses the key's identity).
        @Suppress("UNCHECKED_CAST")
        vins.forEach { vin -> autoLockKeys(vin).forEach { key -> it.remove(key as Preferences.Key<Any>) } }
    }
}

/** One DataStore read for every registered car's [AutoLockConfig], as the Bluetooth receiver needs. */
suspend fun SettingsStore.allAutoLockConfigs(): Map<String, AutoLockConfig> {
    val p = SettingsSnapshot.read(context)
    return autoLockConfiguredVins(p).associateWith { autoLockConfig(it, p) }
}
