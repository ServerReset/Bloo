package com.bloo.bluelink.ui

import androidx.lifecycle.viewModelScope
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.allAutoLockConfigs
import com.bloo.bluelink.data.autoLockConfig
import com.bloo.bluelink.data.setAutoLockConfig
import com.bloo.bluelink.autolock.AutoLockConfig
import com.bloo.bluelink.autolock.AutoLockController
import com.bloo.bluelink.autolock.AutoLockTrigger
import com.bloo.bluelink.autolock.BluetoothDevices
import com.bloo.bluelink.autolock.PairedDevice
import kotlinx.coroutines.launch
import com.bloo.bluelink.suspendRunCatching

// --- AutoLock config, watcher and simulation --

suspend fun AppViewModel.autoLockConfig(vin: String): AutoLockConfig =
    settingsStore.autoLockConfig(vin)

fun AppViewModel.setAutoLockConfig(vin: String, config: AutoLockConfig) {
    viewModelScope.launch {
        settingsStore.setAutoLockConfig(vin, config)
        refreshAutoLockAddresses()
        // Turning AutoLock off must also cancel an in-flight evaluation; the config read at its start only guards new ones.
        if (!config.enabled) {
            runCatching { AutoLockController.cancel(vin) }
        }
        val anyEnabled = settingsStore.allAutoLockConfigs().values.any { it.enabled }
        if (anyEnabled) {
            // Through AutoLockService.start, not startForegroundService: that funnel refuses when sealed or unpermitted, which
            // otherwise crashes the app (see AutoLockService.promoteThenStop).
            com.bloo.bluelink.autolock.AutoLockService.start(getApplication(), vin, com.bloo.bluelink.autolock.AutoLockService.ACTION_START_WATCH)
        } else {
            // Stopped, not started-to-stop: see AutoLockService.stopWatch.
            com.bloo.bluelink.autolock.AutoLockService.stopWatch(getApplication())
        }
    }
}

/**
 * Whether any other car already has AutoLock configured. The setup prerequisites are app-wide, so they are asked only
 * on the first car.
 */
suspend fun AppViewModel.autoLockConfiguredElsewhere(vin: String): Boolean =
    settingsStore.allAutoLockConfigs().any { (other, config) -> other != vin && config.isUsable }

/**
 * Rebuilds the synchronous address mirror the Bluetooth receiver reads (see AutoLockAddresses). Written on config
 * writes and every foreground, since the receiver may run with no store open and no time to open one.
 */
suspend fun AppViewModel.refreshAutoLockAddresses() {
    val entries = settingsStore.allAutoLockConfigs()
        .mapNotNull { (vin, config) ->
            config.deviceAddress?.takeIf { config.enabled }?.let { it to vin }
        }
        .toMap()
    suspendRunCatching { com.bloo.bluelink.autolock.AutoLockAddresses.write(getApplication(), entries) }
}

/** Re-attaches the low-power Bluetooth watcher when the app returns to the foreground. */
fun AppViewModel.ensureAutoLockWatcher() {
    viewModelScope.launch {
        // Every foreground: cheap, and it repairs a missing mirror after an upgrade.
        refreshAutoLockAddresses()
        val entry = settingsStore.allAutoLockConfigs().entries.firstOrNull { it.value.enabled }
            ?: return@launch
        // Through the funnel, like every other caller -- see the note in setAutoLockConfig.
        com.bloo.bluelink.autolock.AutoLockService.start(
            getApplication(),
            entry.key,
            com.bloo.bluelink.autolock.AutoLockService.ACTION_START_WATCH,
        )
    }
}

/**
 * Bonded (paired) Bluetooth devices, for the "which one is your car" picker. Empty without
 * BLUETOOTH_CONNECT granted -- the Settings section prompts for it first.
 */
fun AppViewModel.pairedBluetoothDevices(): List<PairedDevice> =
    BluetoothDevices.bondedDevices(getApplication())

/** "Simulate leaving": runs the same evaluation a real Bluetooth disconnect would. */
fun AppViewModel.simulateAutoLockLeaving(v: Vehicle) {
    viewModelScope.launch {
        val config = settingsStore.autoLockConfig(v.vin)
        AutoLockTrigger.onCarDisconnected(getApplication(), v.vin, log = false)
        AppLog.log("AutoLock: simulated leaving ${v.name}.")
    }
}
