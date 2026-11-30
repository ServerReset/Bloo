package com.bloo.bluelink.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.SnapshotStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.bloo.bluelink.suspendRunCatching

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
        val result = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // A fresh read first: the saved snapshot can be older than the car.
                runCatching { WearCredentialSync.refresh(app) }
                val vehicles = runCatching { SnapshotStore(app).current().vehicles }.getOrDefault(emptyList())
                for (vin in com.bloo.bluelink.autolock.LockPolicy.targets(vehicles)) {
                    val locked = lockWithRetry(app, vin)
                    // What it did is said on the wrist (and the phone's own Auto lock says the same on the phone).
                    val name = vehicles.firstOrNull { it.vin == vin }?.name ?: "your car"
                    runCatching { WearNotifier.autoLockResult(app, vin, name, locked) }
                }
            } finally {
                result.finish()
            }
        }
    }

    /**
     * One lock under the phone's retry rule (com.bloo.bluelink.autolock.LockRetry): again after 2.5 s and 5 s with no
     * answer, but not at the daily limit or while already sending. Without a session it hands off to the phone exactly
     * once. Returns true locked, false failed, null handed to the phone.
     */
    private suspend fun lockWithRetry(app: Context, vin: String): Boolean? {
        val (result, _) = com.bloo.bluelink.autolock.LockRetry.run(stopOnNull = true) {
            suspendRunCatching { WearCredentialSync.runLocally(app, vin, CarAction.LOCK, null) }.getOrNull()
        }
        if (result == null) {
            WearDataLayerSync.sendCommand(app, vin, CarAction.LOCK, null)
            return null
        }
        return result.ok
    }
}
