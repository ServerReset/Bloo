package com.bloo.bluelink.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.performMainToMainSync
import com.bloo.bluelink.data.syncUri
import java.util.concurrent.TimeUnit
import com.bloo.bluelink.suspendRunCatching

/**
 * Runs the Drive auto-sync periodically, so another device's changes arrive even while the app is
 * closed. A no-op when sync isn't configured; the Wi-Fi-only preference is re-checked each run.
 */
class MainToMainSyncWorker(ctx: Context, params: WorkerParameters) : BlooWorker(ctx, params) {
    /** One periodic tick: runs the sync, retrying (bounded) on a throw or a reported error. */
    override suspend fun run(): Result {
        if (skipWhenLean(applicationContext, "sync", 2 * 60 * 60_000L)) return Result.success()

        val ctx = applicationContext
        val store = SettingsStore(ctx)
        if (store.syncUri() == null) return Result.success()
        val result = suspendRunCatching { store.performMainToMainSync() }
        val outcome = result.getOrElse { t ->
            // Never swallowed into a silent success.
            AppLog.log("⚠ Background Drive sync threw: $t")
            return retryWhileAttemptsRemain()
        }
        if (outcome.error != null) {
            AppLog.log("⚠ Background Drive sync: ${outcome.error}")
            // Most failures are transient, so retry within minutes. Bounded: WorkManager never gives up on
            // retry() itself, so a revoked grant would otherwise retry forever.
            return retryWhileAttemptsRemain()
        }
        return Result.success()
    }

    /** [Result.retry] while attempts remain, else success: failure would cancel the periodic chain for good. */
    private fun retryWhileAttemptsRemain(): Result =
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()

    companion object {
        // Unique name, so calling schedule() on every start doesn't stack duplicate jobs.
        private const val NAME = "bloo_drive_sync"

        /** How many consecutive failures to retry before standing down and waiting for
         *  the next periodic tick. Matches LiveChargePollWorker.MAX_RETRIES. */
        private const val MAX_RETRIES = 3

        /** Every 2 hours: changes propagate within a day without the cost of anything tighter. */
        // KEEP, so calling schedule() on every launch doesn't reset the timer or cancel a run in flight.
        fun schedule(context: Context) = enqueuePeriodic<MainToMainSyncWorker>(context, NAME, 2, TimeUnit.HOURS, ExistingPeriodicWorkPolicy.KEEP) {
            // Any network here; Wi-Fi-only is re-checked per run. Explicit backoff so the first retry comes within a minute.
            setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
        }
    }
}
