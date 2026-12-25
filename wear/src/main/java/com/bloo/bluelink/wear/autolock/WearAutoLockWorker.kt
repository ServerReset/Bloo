package com.bloo.bluelink.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.bloo.bluelink.autolock.LockPolicy
import com.bloo.bluelink.autolock.LockRetry
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.suspendRunCatching

/**
 * Runs the watch's AutoLock after its grace alarm fired ([WearAutoLockReceiver]): refreshes the
 * saved snapshot, then locks the known cars that aren't locked. As work, so the broadcast that
 * fired the alarm returns at once -- the refresh and the lock retries can outlive its timeout.
 */
class WearAutoLockWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        // A fresh read first: the saved snapshot can be older than the car.
        runCatching { WearCredentialSync.refresh(app) }
        val vehicles = runCatching { SnapshotStore(app).current().vehicles }.getOrDefault(emptyList())
        for (vin in LockPolicy.targets(vehicles)) {
            val outcome = lockWithRetry(app, vin)
            // A lock already on its way (the wearer's own tap) reports itself.
            if (outcome == CommandOutcome.DUPLICATE) continue
            // What it did is said on the wrist (and the phone's own Auto lock says the same on the phone).
            val name = vehicles.firstOrNull { it.vin == vin }?.name ?: wearStringsResolved(app.resources.configuration.locales[0]?.language).yourCarWord
            val locked = when (outcome) {
                CommandOutcome.CONFIRMED -> true
                CommandOutcome.FAILED -> false
                else -> null
            }
            runCatching { WearNotifier.autoLockResult(app, vin, name, locked) }
        }
        return Result.success()
    }

    /**
     * One lock under the phone's retry rule (com.bloo.bluelink.autolock.LockRetry): again after 2.5 s and 5 s with no
     * answer, but not at the daily limit or while already sending. Without a session it hands off to the phone exactly
     * once. TIMED_OUT means the phone has it and has not answered.
     */
    private suspend fun lockWithRetry(app: Context, vin: String): CommandOutcome {
        val link = watchLink(app)
        val retrying = object : CommandLink by link {
            override suspend fun onWatch(vin: String, action: String, climate: ClimateRequest?) =
                LockRetry.run(stopOnNull = true) { suspendRunCatching { link.onWatch(vin, action, climate) }.getOrNull() }.first
        }
        return WearCommands.run(vin, CarAction.LOCK, retrying)
    }

    companion object {
        internal const val NAME = "bloo_wear_autolock"

        /** Queues this run; KEEP, so a re-fired alarm joins the run already going. */
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<WearAutoLockWorker>()
                // An exact alarm is a user-set time, so an expedited start is allowed; past the quota it runs normally.
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}
