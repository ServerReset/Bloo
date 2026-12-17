package com.bloo.bluelink.work

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters

/**
 * Runs one scheduled command after its alarm's broadcast has already returned (see
 * [ScheduledCommandReceiver]): the alarm used to hold the broadcast open for the whole car call,
 * which can outlive the broadcast's timeout and be ANR'd. As work it is bounded by the command's
 * own timeout instead.
 */
class ScheduledCommandWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    override suspend fun run(): Result {
        val vin = inputData.getString(KEY_VIN) ?: return Result.failure()
        val cmd = inputData.getString(KEY_CMD) ?: return Result.failure()
        val target = inputData.getString(KEY_TARGET) ?: "default"
        ScheduledCommands.execute(applicationContext, vin, cmd, target)
        return Result.success()
    }

    companion object {
        internal const val KEY_VIN = "vin"
        internal const val KEY_CMD = "cmd"
        internal const val KEY_TARGET = "target"

        /** One name per (car, command): a re-fired alarm for the same command joins the work already running. */
        internal fun workName(vin: String, cmd: String): String = "bloo_scheduled_${vin}_$cmd"

        /** Hands the fired alarm's command to WorkManager; called from the broadcast, which then returns. */
        fun enqueue(context: Context, vin: String, cmd: String, target: String) {
            val request = OneTimeWorkRequestBuilder<ScheduledCommandWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_VIN, vin)
                        .putString(KEY_CMD, cmd)
                        .putString(KEY_TARGET, target)
                        .build(),
                )
                // An exact alarm is a user-set time, so an expedited start is allowed; past the quota it runs normally.
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManagerInit.of(context).enqueueUniqueWork(workName(vin, cmd), ExistingWorkPolicy.KEEP, request)
        }
    }
}
