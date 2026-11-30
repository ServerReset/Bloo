package com.bloo.bluelink.work

import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.lastKnownStatus
import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlueLinkGate
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.CredentialStore
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.SessionStore
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.notificationPrefs
import com.bloo.bluelink.data.repositoryFor
import java.util.concurrent.TimeUnit
import com.bloo.bluelink.data.DeviceStatus
import kotlinx.coroutines.sync.withLock
import com.bloo.bluelink.suspendRunCatching

/**
 * Keeps [LiveCharge]'s notification moving while a car keeps charging; [AlertWorker]'s 30 minutes is
 * too coarse. A self-rescheduling one-time request, so it stops with no wake-ups once charging ends.
 */
class LiveChargePollWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    /**
     * One tick: push each car's cached status (never a live refresh, to spare the quota) into
     * [LiveCharge]; reschedules only while a car is still charging.
     */
    override suspend fun run(): Result {
        val store = SessionStore(applicationContext)
        val settings = SettingsStore(applicationContext)
        if (!settings.notificationPrefs().charging) return Result.success()
        // Logged like AlertWorker's: this shares the status mutex with the foreground app.
        val workerStartedAt = System.currentTimeMillis()
        AppLog.log("LiveChargePollWorker: starting")

        var anyStillCharging = false
        // "No car is charging" and "couldn't find out" differ; only the first ends the chain.
        var learnedSomething = false
        // Persisted in one merge below, so the app's charge readouts follow the notification.
        val fetched = mutableMapOf<String, VehicleStatus>()
        // Vehicle identity from the snapshot, not repo.vehicles(): saves a fleet fetch every tick.
        val snapshotsByBrand = SnapshotStore(applicationContext).current().vehicles
            .groupBy { it.brand }
        val credentials = CredentialStore(applicationContext)
        for (brand in store.loggedInBrands()) {
            val repo = suspendRunCatching { repositoryFor(brand, store, credentials) }
                .getOrNull() ?: continue
            val vehicles = snapshotsByBrand[brand]?.map { it.toVehicle() } ?: emptyList()
            for (v in vehicles) {
                val status = repo.lastKnownStatus(v)
                if (status != null) learnedSomething = true
                val ev = status?.evStatus
                val charging = ev?.batteryCharge == true
                if (charging) anyStillCharging = true
                // Only a car we heard back about: a failed fetch would read as charging=false and cancel the bar.
                if (status == null) continue
                fetched[v.vin] = status
                suspendRunCatching {
                    LiveCharge.sync(context = applicationContext, settings = settings, v = v, ev = ev)
                }
            }
        }
        // Before every return, the retry included: what this tick learned is kept.
        suspendRunCatching { SnapshotStore(applicationContext).mergeStatuses(fetched) }
        AppLog.log("LiveChargePollWorker: done in ${System.currentTimeMillis() - workerStartedAt}ms, ${fetched.size} status(es)")

        // Nothing came back: transient, so retry with backoff rather than reading it as "charging finished".
        // Bounded; after that AlertWorker re-kicks the chain.
        if (!learnedSomething) return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
        if (anyStillCharging) scheduleNext(applicationContext)
        return Result.success()
    }

    companion object {
        /** How often to re-poll while charging continues. */
        private const val INTERVAL_MINUTES = 5L
        private const val UNIQUE_WORK_NAME = "bloo_live_charge_poll"

        /** How many consecutive all-failed ticks to retry before letting the chain stop
         *  and waiting for AlertWorker to re-kick it. */
        private const val MAX_RETRIES = 3

        /** Needs a network: WorkManager defers the tick, so regaining signal mid-charge resumes the poll. */
        private fun constraints() =
            connectedConstraints()

        /** Starts the poll chain when a car is seen charging. `KEEP` so a chain in flight isn't reset. */
        fun kick(context: Context) {
            val request = OneTimeWorkRequestBuilder<LiveChargePollWorker>()
                .setConstraints(constraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManagerInit.of(context)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }

        /** Queues the next tick [INTERVAL_MINUTES] out. `REPLACE` since this
         *  is the chain rescheduling itself, not a competing start. */
        private fun scheduleNext(context: Context) {
            val request = OneTimeWorkRequestBuilder<LiveChargePollWorker>()
                .setInitialDelay(INTERVAL_MINUTES * DeviceStatus.policy(context).pollIntervalMultiplier, TimeUnit.MINUTES)
                .setConstraints(constraints())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManagerInit.of(context)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        /** Stops the chain: charging ended, or the feature was turned off. */
        fun cancel(context: Context) {
            WorkManagerInit.of(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
