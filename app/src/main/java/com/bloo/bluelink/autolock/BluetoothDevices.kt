package com.bloo.bluelink.autolock

import android.annotation.SuppressLint

import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context

data class PairedDevice(val name: String, val address: String)

/** Lists bonded (paired) Bluetooth devices, so Settings can offer a picker for "which
 *  paired device is my car". Ported from i5-AutoLock's `BluetoothDevices`. */
object BluetoothDevices {
    @SuppressLint("InlinedApi") // The API-31 constant is only compared by hasPermission's own guard.
    fun hasPermission(context: Context): Boolean =
        context.hasPermission(Manifest.permission.BLUETOOTH_CONNECT, android.os.Build.VERSION_CODES.S)

    fun bondedDevices(context: Context): List<PairedDevice> {
        if (!hasPermission(context)) return emptyList()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty()
                .map { PairedDevice(it.name ?: "Unknown device", it.address) }
                .sortedBy { it.name.lowercase() }
        } catch (_: SecurityException) {
            emptyList()
        }
    }
}
