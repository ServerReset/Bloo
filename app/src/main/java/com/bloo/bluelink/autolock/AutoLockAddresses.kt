package com.bloo.bluelink.autolock

import android.content.Context
import androidx.core.content.edit
import com.bloo.bluelink.data.privatePrefs

/**
 * A synchronous answer to "is this Bluetooth address one of our cars, and which one?".
 *
 * A SharedPreferences mirror of address -> VIN for [AutoLockBluetoothReceiver]: synchronous, since the
 * background FGS-start exemption lasts only while the broadcast is processed, and cheap, since it fires
 * for every device. DataStore stays authoritative; a stale mirror can only mean "skip".
 */
object AutoLockAddresses {
    private const val PREFS = "bloo_autolock_addresses"

    private fun prefs(context: Context) = context.privatePrefs(PREFS)

    /**
     * Replace the mirror. Addresses are the keys, VINs the values; an empty map clears it. Called with
     * only the ENABLED cars that have a device chosen -- an entry here is exactly "a car AutoLock can
     * fire for".
     */
    fun write(context: Context, entries: Map<String, String>) {
        val upper = entries.entries.associate { (address, vin) -> address.uppercase() to vin }
        val prefs = prefs(context)
        // Called on every foreground; rewriting an unchanged mirror is a disk write and a
        // listener wake-up for nothing.
        if (prefs.all == upper) return
        prefs.edit {
            clear()
            upper.forEach { (address, vin) -> putString(address, vin) }
        }
    }

    /** The VIN of the car whose AutoLock is on and whose device is [address], or null. */
    fun vinFor(context: Context, address: String): String? =
        runCatching { prefs(context).getString(address.uppercase(), null) }.getOrNull()

    /**
     * Any VIN the mirror knows. For the watcher's restart-with-no-intent case, where all that is
     * needed is a car to hang the foreground notification on (see AutoLockService).
     */
    fun anyVin(context: Context): String? =
        runCatching { prefs(context).all.values.firstOrNull() as? String }.getOrNull()
}
