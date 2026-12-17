package com.bloo.bluelink.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * After the grace period: lock the known cars that aren't locked ([WearAutoLock.targets]). Reads the PERSISTED snapshot,
 * since it may run cold from the alarm. Sends LOCK, never a toggle: the snapshot can be stale, and a toggle on a car
 * locked meanwhile would UNLOCK it.
 */
class WearAutoLockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WearAutoLock.ACTION_CANCEL) {
            WearAutoLock.cancelPending(context)
            return
        }
        if (!WearAutoLock.isEnabled(context)) return
        val app = context.applicationContext
        // Ran: the countdown comes down, and the cooldown starts, so the rest of this walk does not lock again.
        WearNotifier.clearAutoLockCountdown(app)
        WearAutoLock.markRun(app)
        // The refresh and the lock retries run as work, not in this broadcast: they can outlive its timeout (see the worker).
        WearAutoLockWorker.enqueue(app)
    }
}
