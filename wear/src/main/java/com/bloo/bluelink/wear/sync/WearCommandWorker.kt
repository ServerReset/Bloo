package com.bloo.bluelink.wear

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters

/**
 * Runs the action behind a watch notification's button ([WearActionReceiver]) after that
 * broadcast has returned. Running the car call inside the receiver held the broadcast open for as
 * long as the call took, which the system answers with an ANR once it outlives the broadcast's
 * timeout. Also mirrors the outcome back into the notification, as the receiver did.
 */
class WearCommandWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val vin = inputData.getString(KEY_VIN) ?: return Result.failure()
        val action = inputData.getString(KEY_ACTION) ?: return Result.failure()
        val notifId = inputData.getInt(KEY_NOTIF_ID, 0).takeIf { inputData.getBoolean(KEY_HAS_NOTIF, false) }
        val label = inputData.getString(KEY_LABEL)
        fun say(ok: Boolean?) {
            if (notifId != null) WearNotifier.actionResult(applicationContext, notifId, action, label, ok)
        }
        // No answer in time leaves the "sent to phone" line standing; a duplicate is reported by the first send.
        when (WearCommands.run(vin, action, watchLink(applicationContext), onSent = { say(null) })) {
            CommandOutcome.CONFIRMED -> say(true)
            CommandOutcome.FAILED -> say(false)
            // Accepted but not seen in the car: said as sent, never as done.
            CommandOutcome.UNVERIFIED -> say(null)
            CommandOutcome.TIMED_OUT, CommandOutcome.DUPLICATE -> Unit
        }
        return Result.success()
    }

    companion object {
        internal const val KEY_VIN = "vin"
        internal const val KEY_ACTION = "action"
        internal const val KEY_NOTIF_ID = "notif_id"
        internal const val KEY_HAS_NOTIF = "has_notif_id"
        internal const val KEY_LABEL = "label"

        /** One name per notification button, so a double tap is one command (the second enqueue is a KEEP). */
        internal fun workName(notifId: Int?, action: String): String = "bloo_wear_cmd_${notifId ?: 0}_$action"

        /** Hands a tapped button's command to WorkManager; called from the broadcast, which then returns. */
        fun enqueue(context: Context, vin: String, action: String, notifId: Int?, label: String?) {
            val data = Data.Builder()
                .putString(KEY_VIN, vin)
                .putString(KEY_ACTION, action)
                .putString(KEY_LABEL, label)
            if (notifId != null) {
                data.putInt(KEY_NOTIF_ID, notifId)
                data.putBoolean(KEY_HAS_NOTIF, true)
            }
            val request = OneTimeWorkRequestBuilder<WearCommandWorker>()
                .setInputData(data.build())
                // A notification tap is a user action, so an expedited start is allowed; past the quota it runs normally.
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(workName(notifId, action), ExistingWorkPolicy.KEEP, request)
        }
    }
}
