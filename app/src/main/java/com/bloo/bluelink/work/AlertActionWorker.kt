package com.bloo.bluelink.work

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkerParameters
import com.bloo.bluelink.data.CarCommand
import com.bloo.bluelink.data.CarCommandResult
import com.bloo.bluelink.data.CarCommandRunner
import com.bloo.bluelink.data.Notifications

/**
 * Runs the command behind an alert notification's action button ("Lock", ...) after the tap's
 * broadcast has already returned. [com.bloo.bluelink.data.AlertActionReceiver] used to hold the
 * broadcast open (goAsync) for the whole car call, and a call can outlive the broadcast's own
 * timeout -- the shared command gate may hold it for minutes -- which the system answers with an
 * ANR. As work it is bounded by the command's own timeout instead.
 */
class AlertActionWorker(context: Context, params: WorkerParameters) : BlooWorker(context, params) {
    override suspend fun run(): Result {
        val vin = inputData.getString(KEY_VIN) ?: return Result.failure()
        val action = inputData.getString(KEY_ACTION) ?: return Result.failure()
        val notifId = inputData.getInt(KEY_NOTIF_ID, -1)
        val confirmId = inputData.getInt(KEY_CONFIRM_ID, notifId)
        val label = inputData.getString(KEY_LABEL) ?: "Command"
        // Cleared first so the tap feels responsive, as it did when this ran in the receiver.
        if (notifId != -1) runCatching { NotificationManagerCompat.from(applicationContext).cancel(notifId) }
        val result = runCatching { CarCommandRunner.execute(applicationContext, CarCommand(vin, action)) }.getOrNull()
        val strings = com.bloo.bluelink.data.notificationStringsPref(applicationContext, com.bloo.bluelink.data.SettingsStore(applicationContext))
        val (title, text) = alertConfirmation(label, result, strings) ?: return Result.success()
        if (confirmId != -1) Notifications.post(applicationContext, confirmId, title, text, strings = strings)
        return Result.success()
    }

    companion object {
        internal const val KEY_VIN = "vin"
        internal const val KEY_ACTION = "action"
        internal const val KEY_NOTIF_ID = "notif_id"
        internal const val KEY_CONFIRM_ID = "confirm_notif_id"
        internal const val KEY_LABEL = "label"

        /** One name per notification button, so a double tap is one command: the second enqueue is a KEEP. */
        internal fun workName(notifId: Int, action: String): String = "bloo_alert_action_${notifId}_$action"

        /** Hands the tapped button's command to WorkManager; called from the broadcast, which then returns. */
        fun enqueue(context: Context, vin: String, action: String, notifId: Int, confirmId: Int, label: String) {
            val request = OneTimeWorkRequestBuilder<AlertActionWorker>()
                .setInputData(
                    Data.Builder()
                        .putString(KEY_VIN, vin)
                        .putString(KEY_ACTION, action)
                        .putInt(KEY_NOTIF_ID, notifId)
                        .putInt(KEY_CONFIRM_ID, confirmId)
                        .putString(KEY_LABEL, label)
                        .build(),
                )
                // A notification tap is a user action, so an expedited start is allowed; past the quota it runs normally.
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManagerInit.of(context).enqueueUniqueWork(workName(notifId, action), ExistingWorkPolicy.KEEP, request)
        }
    }
}

/**
 * The title and text replacing the alert after its button ran, or null when there is nothing to
 * say: a refused tap sent nothing, and the command already in flight is the one that reports.
 * Pure, pinned by test.
 */
internal fun alertConfirmation(label: String, result: CarCommandResult?, strings: com.bloo.bluelink.ui.strings.BlooStrings): Pair<String, String>? {
    if (result?.refused == true) return null
    val ok = result?.ok == true
    val title = if (ok) strings.commandSentTitleTpl.replace("%1\$s", label) else strings.commandFailedTitleTpl.replace("%1\$s", label)
    val text = if (ok) {
        strings.commandSentText
    } else {
        result?.message ?: strings.couldntReachCarText
    }
    return title to text
}
