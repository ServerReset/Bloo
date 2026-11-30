package com.bloo.bluelink.autolock

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.hasPermission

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
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != BluetoothDevice.ACTION_ACL_DISCONNECTED && action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        if (com.bloo.bluelink.data.BootGate.isLocked(context)) {
            // Logged and notified, so a sealed app (see BootGate) is distinguishable from a missed event.
            AppLog.log("AutoLock: ignoring $action - the app is sealed after a restart (BootGate), so no evaluation can run.")
            if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) notifySealed(context, intent)
            return
        }
        @Suppress("DEPRECATION")
        val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        // getAddress() needs BLUETOOTH_CONNECT from API 31; this fires for every Bluetooth device, not just cars.
        val deviceMac = device?.let { runCatching { it.address }.getOrNull() }
        if (deviceMac == null) {
            // Without BLUETOOTH_CONNECT the address is null and nothing can match a car: say so.
            if (!context.hasPermission(android.Manifest.permission.BLUETOOTH_CONNECT, android.os.Build.VERSION_CODES.S)) {
                AppLog.log("⚠ AutoLock: BLUETOOTH_CONNECT is not granted, so a car's Bluetooth disconnect cannot be matched to a car. Grant it from Settings, then AutoLock can see it.")
                Notifications.post(
                    context,
                    id = PERMISSION_NOTIFICATION_ID,
                    title = "AutoLock can't see your car's Bluetooth",
                    text = "Bloo needs the Nearby devices permission to notice when you leave the car. Grant it in Settings.",
                    clears = false,
                    channelId = Notifications.CHANNEL_AUTOLOCK_PROBLEMS,
                )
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

    /** Tells the person that a departure happened while the app is sealed after a restart, so auto-lock could not run. */
    private fun notifySealed(context: Context, intent: Intent) {
        @Suppress("DEPRECATION")
        val device: BluetoothDevice = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) ?: return
        val mac = runCatching { device.address }.getOrNull() ?: return
        val vin = AutoLockAddresses.vinFor(context, mac) ?: return
        Notifications.post(
            context,
            id = AutoLockNotification.notificationId(vin) + 3,
            title = "AutoLock didn't run",
            text = "Your car left, but Bloo has been waiting for you to unlock it since the phone restarted. Open Bloo and unlock it to turn AutoLock back on.",
            clears = false,
            channelId = Notifications.CHANNEL_AUTOLOCK_PROBLEMS,
        )
    }

    internal companion object {
        /** The phone's Bluetooth adapter state, or null when it cannot be read. */
        fun bluetoothState(context: Context): Int? = runCatching {
            context.getSystemService(android.bluetooth.BluetoothManager::class.java)?.adapter?.state
        }.getOrNull()

        /** Fixed, distinct from the per-car ids: a missing permission is about the phone, not one car. */
        private const val PERMISSION_NOTIFICATION_ID = 90301
    }
}
