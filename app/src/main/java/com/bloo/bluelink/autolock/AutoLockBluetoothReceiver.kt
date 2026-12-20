package com.bloo.bluelink.autolock

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.hasPermission
import com.bloo.bluelink.data.notificationStringsPref
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The "left the car" trigger: fires when the phone disconnects from a car's paired Bluetooth device
 * (its head unit / hands-free profile). Also cancels a pending lock on reconnect (the user got back
 * in).
 *
 * Deliberately SYNCHRONOUS: Android's background FGS-start exemption after a Bluetooth broadcast
 * only holds while the broadcast is still being processed, so there is no suspension point between
 * it and the service start (the lookup is [AutoLockAddresses], a SharedPreferences read).
 */
class AutoLockBluetoothReceiver : BroadcastReceiver() {
    @Suppress("UnsafeProtectedBroadcastReceiver") // The action is checked first: anything but a Bluetooth connect/disconnect returns.
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != BluetoothDevice.ACTION_ACL_DISCONNECTED && action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        if (com.bloo.bluelink.data.BootGate.isLocked(context)) {
            // Logged and notified, so a sealed app (see BootGate) is distinguishable from a missed event.
            AppLog.log("AutoLock: ignoring $action - the app is sealed after a restart (BootGate), so no evaluation can run.")
            if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) notifySealed(context, intent)
            return
        }
        // The generic getParcelableExtra; its typed overload only exists from API 33.
        @Suppress("DEPRECATION")
        val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        // getAddress() needs BLUETOOTH_CONNECT from API 31; this fires for every Bluetooth device, not just cars.
        val deviceMac = device?.let { runCatching { it.address }.getOrNull() }
        if (deviceMac == null) {
            // Without BLUETOOTH_CONNECT the address is null and nothing can match a car: say so, and tell the person.
            if (!context.hasPermission(android.Manifest.permission.BLUETOOTH_CONNECT, android.os.Build.VERSION_CODES.S)) {
                AppLog.log("⚠ AutoLock: BLUETOOTH_CONNECT is not granted, so a car's Bluetooth disconnect cannot be matched to a car. Grant it from Settings, then AutoLock can see it.")
                postPermissionMissing(context)
            }
            return
        }
        // ONE synchronous lookup, returning for anything not a car, so the service start lands inside the broadcast.
        val vin = AutoLockAddresses.vinFor(context, deviceMac) ?: return
        val ctx = context.applicationContext
        if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED && !AutoLockEvents.disconnectMeansLeaving(bluetoothState(context))) {
            AppLog.log("AutoLock: $vin disconnected because the phone's Bluetooth is turning off, not because you left; ignored.")
            return
        }
        if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
            AutoLockTrigger.onCarDisconnected(ctx, vin)
        } else {
            AutoLockTrigger.onCarConnected(ctx, vin)
        }
    }

    /** Terminal notice path (no service start follows), so holding the broadcast open for a settings read is safe. */
    private fun postPermissionMissing(context: Context) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AutoLockNotices.permissionMissing(app, notificationStringsPref(app, SettingsStore(app)))
            } finally {
                pending.finish()
            }
        }
    }

    /** Tells the person that a departure happened while the app is sealed after a restart, so auto-lock could not run. */
    private fun notifySealed(context: Context, intent: Intent) {
        // The generic getParcelableExtra; its typed overload only exists from API 33.
        @Suppress("DEPRECATION")
        val device: BluetoothDevice = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) ?: return
        val mac = runCatching { device.address }.getOrNull() ?: return
        val vin = AutoLockAddresses.vinFor(context, mac) ?: return
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val s = notificationStringsPref(app, SettingsStore(app))
                Notifications.post(
                    app,
                    id = AutoLockNotification.notificationId(vin) + 3,
                    title = s.autolockSealedTitle,
                    text = s.autolockSealedText,
                    clears = false,
                    channelId = Notifications.CHANNEL_AUTOLOCK_PROBLEMS,
                    strings = s,
                )
            } finally {
                pending.finish()
            }
        }
    }

    internal companion object {
        /** The phone's Bluetooth adapter state, or null when it cannot be read. */
        fun bluetoothState(context: Context): Int? = runCatching {
            context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.state
        }.getOrNull()
    }
}
