package com.bloo.bluelink.work

import android.content.Context
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.postUpdateAvailable
import com.bloo.bluelink.data.UpdateStore
import com.bloo.bluelink.update.UpdateCheckResult
import com.bloo.bluelink.update.UpdateChecker
import java.util.concurrent.TimeUnit

/** The background update check for when the app isn't open: posts a notification instead of the tile. */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    /**
     * One ~6-hour tick: an unforced [UpdateChecker.checkPhone], then one notification per build under
     * the fixed [NOTIF_ID], so a repeat replaces rather than stacks.
     */
    override suspend fun run(): Result {
        if (skipWhenLean(applicationContext, "update", 6 * 60 * 60_000L)) return Result.success()

        val ctx = applicationContext
        val result = UpdateChecker.checkPhone(ctx, force = false)
        if (result !is UpdateCheckResult.Available) return Result.success()
        val run = result.info.run
        val store = UpdateStore(ctx)
        // Only notify once per build.
        if (run.runNumber <= store.lastNotifiedRun()) return Result.success()
        // Recorded only after a post that went out, so a missing permission doesn't burn the announcement.
        val posted = postUpdateAvailable(ctx, NOTIF_ID, run, com.bloo.bluelink.data.notificationStringsPref(ctx, com.bloo.bluelink.data.SettingsStore(ctx)))
        if (posted) store.setLastNotifiedRun(run.runNumber)
        return Result.success()
    }

    companion object {
        private const val NAME = "bloo_update_check"
        private const val NOTIF_ID = 90210 // arbitrary, distinct from per-VIN alert IDs

        /** Every ~6 hours, unmetered network only; KEEP so calling schedule() on every start doesn't reset the timer. */
        fun schedule(context: Context) = enqueuePeriodic<UpdateCheckWorker>(context, NAME, 6, TimeUnit.HOURS) {
            // Wi-Fi only: a build is large, and the check should not spend mobile data in the background.
            setConstraints(
                androidx.work.Constraints.Builder()
                    .setRequiredNetworkType(androidx.work.NetworkType.UNMETERED)
                    .build(),
            )
        }
    }
}
