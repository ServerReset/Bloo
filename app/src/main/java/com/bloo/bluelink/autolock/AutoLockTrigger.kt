package com.bloo.bluelink.autolock

import android.content.Context
import com.bloo.bluelink.data.AppLog

/**
 * What happens when a car's Bluetooth link goes away (and when it comes back), shared by the
 * manifest [AutoLockBluetoothReceiver], the watcher service's own dynamic receiver, and the
 * debug-only trigger.
 *
 * As in the i5-AutoLock reference, the evaluation runs in-process in the controller's own scope. The foreground service is started
 * best-effort, only for the progress notification; a blocked background start is harmless.
 *
 * Both calls are SYNCHRONOUS with no I/O, so the receiver's background-start exemption still
 * applies; the controller re-reads the config itself.
 */
internal object AutoLockTrigger {
    /** A car's Bluetooth just disconnected: start an evaluation. */
    fun onCarDisconnected(context: Context, vin: String, log: Boolean = true) {
        val ctx = context.applicationContext
        // Best-effort notification wrapper -- see this object's own doc for why nothing depends
        // on it succeeding.
        AutoLockService.start(ctx, vin)
        // The evaluation itself, in-process and independent of the service.
        AutoLockController.onTriggerFired(ctx, vin)
        if (log) AppLog.log("AutoLock: car Bluetooth disconnected for $vin - evaluating.")
    }

    /** The car reconnected (the user got back in): abort whatever is pending for it. */
    fun onCarConnected(context: Context, vin: String) {
        // Back in the car: forget the departure on disk too, or a walk later could resume it (see AutoLockPending).
        AutoLockPending.clear(context.applicationContext, vin)
        AutoLockController.cancel(vin)
    }
}
