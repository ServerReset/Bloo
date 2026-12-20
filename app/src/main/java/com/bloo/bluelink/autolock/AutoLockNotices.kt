package com.bloo.bluelink.autolock

import android.content.Context
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.Notifications

/**
 * AutoLock's problem notices: each says why a car was not locked, stays until dealt with, and offers to lock it from the notice
 * (see Notifications.commandAction: the lock command alone, no walk or countdown). Each kind has its own id beside the progress
 * notification's, so the next evaluation cannot replace it.
 */
internal object AutoLockNotices {
    /** AutoLock did not lock a car when it should have been able to, with the reason. */
    fun notDetected(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings, vin: String, carName: String, text: String) =
        post(context, strings, vin, 3, strings.autolockDidntLockTpl.replace("%1\$s", carName), text)

    /** An evaluation failed before it could lock. */
    fun couldNotLock(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings, vin: String, message: String) =
        post(context, strings, vin, 2, strings.autolockCouldntLockCar, message)

    /** The automatic lock was sent and failed; [reason] is the server's message, checked for the daily-limit wording. */
    fun lockFailed(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings, vin: String, carName: String, reason: String?, mayBeRunning: Boolean = false) {
        val s = strings
        val text = if (LockRetry.isLimit(reason)) {
            s.autolockLimitTextTpl.replace("%1\$s", carName)
        } else {
            s.autolockFailedTextTpl.replace("%1\$s", carName).replace("%2\$s", reason?.let { " ($it)" } ?: "") +
                if (mayBeRunning) " " + s.mayBeRunningHint else ""
        }
        post(context, strings, vin, 1, s.carDidntLockTitleTpl.replace("%1\$s", carName), text)
    }

    /**
     * AutoLock is on but the Nearby devices permission is missing: nothing can see the car's Bluetooth,
     * so no departure is ever noticed -- the most common reason AutoLock "silently does nothing". One id
     * for the whole phone (it is not about one car), replaced each time, so it never piles up.
     */
    fun permissionMissing(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings) {
        Notifications.post(
            context,
            id = PERMISSION_NOTIFICATION_ID,
            title = strings.autolockNoBluetoothTitle,
            text = strings.autolockNoBluetoothText,
            clears = false,
            channelId = Notifications.CHANNEL_AUTOLOCK_PROBLEMS,
            strings = strings,
        )
    }

    /** Fixed, distinct from the per-car ids: a missing permission is about the phone, not one car. */
    private const val PERMISSION_NOTIFICATION_ID = 90301

    private fun post(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings, vin: String, idOffset: Int, title: String, text: String) {
        Notifications.post(
            context,
            id = AutoLockNotification.notificationId(vin) + idOffset,
            title = title,
            text = text,
            clears = false,
            channelId = Notifications.CHANNEL_AUTOLOCK_PROBLEMS,
            actions = listOf(Notifications.Action(strings.lockAction, vin, CarAction.LOCK)),
            strings = strings,
        )
    }
}
