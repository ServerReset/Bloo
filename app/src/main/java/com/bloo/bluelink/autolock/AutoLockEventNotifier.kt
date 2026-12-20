package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.hasPermission
import androidx.core.net.toUri
import com.bloo.bluelink.data.clearsAfterAWhile
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bloo.bluelink.R
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.WatchAlert
import com.bloo.bluelink.wear.WatchAlerts
import com.bloo.bluelink.data.ensureNotificationChannel
import com.bloo.bluelink.Shortcuts
import com.bloo.bluelink.data.postBuilt

/**
 * The lasting notification AutoLock posts when it ACTS ("Locked" or, in dry-run, "Would have
 * locked"), unlike [AutoLockNotification]'s in-flight progress. Its own channel and lock sound, so
 * it can be silenced separately from progress and car alerts.
 */
object AutoLockEventNotifier {
    /** Versioned: Android ignores sound/importance changes to an existing channel, so a change needs a new id. */
    private const val CHANNEL_ID = "bloo_autolock_events_v1"

    /** The bundled car-door-lock clip as a notification-sound URI. */
    fun carLockSound(context: Context): Uri =
        "android.resource://${context.packageName}/${R.raw.car_door_lock}".toUri()

    // No ChannelOnce: the channel label follows the in-app language, so it is re-ensured (and
    // renamed when it moved) on every post; ensureNotificationChannel is a cheap check otherwise.
    private fun ensureChannel(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings) = ensureNotificationChannel(
        context,
        id = CHANNEL_ID,
        name = strings.autolockEventsChannelName,
        importance = NotificationManager.IMPORTANCE_DEFAULT,
        description = strings.autolockEventsChannelDesc,
        showBadge = true,
        sound = carLockSound(context),
    )

    /** A notification id per car, in a range of its own (0x42...) so it can never collide
     *  with the in-flight notification (0x41...) or with the per-alert ids. */
    fun notificationId(vin: String): Int = 0x42_0000 or (vin.hashCode() and 0xFFFF)

    /** Posts the outcome for [vin]; a [dryRun] notice must not read as if anything happened to the car. */
    fun notifyLocked(context: Context, vin: String, carName: String, dryRun: Boolean, strings: com.bloo.bluelink.ui.strings.BlooStrings) {
        // The usual three-way permission gate (grant, app enabled, channel not blocked).
        if (!Notifications.hasPermission(context, CHANNEL_ID)) return
        ensureChannel(context, strings)

        val title = if (dryRun) strings.autolockWouldLockTitleTpl.replace("%1\$s", carName) else strings.autolockLockedTitleTpl.replace("%1\$s", carName)
        // Both wordings name the command: sent, or would have been sent (and nothing was).
        val text = if (dryRun) strings.autolockDryRunText else strings.autolockLockedText

        val contentIntent = Shortcuts.openCardPendingIntent(context, vin, requestCode = notificationId(vin))

        val builder = Notifications.baseBuilder(context, CHANNEL_ID, title, text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            // On the watch as its own alert when it has Bloo (see WatchAlerts), else bridged.
            .setLocalOnly(WatchAlerts.sendsToWatch(context))
            // So an old "locked" is not mistaken for the latest one.
            .clearsAfterAWhile()
        builder.setContentIntent(contentIntent)
        // Lock on this one too, so every AutoLock notification carries it: in testing mode nothing was sent, and otherwise a second
        // lock is a quick way to be sure.
        builder.addAction(Notifications.commandAction(context, notificationId(vin), 0, Notifications.Action(strings.lockAction, vin, CarAction.LOCK)))

        if (postBuilt(context, notificationId(vin), builder)) {
            WatchAlerts.send(context, WatchAlert(notificationId(vin), title, text, vin = vin, action = CarAction.LOCK, actionLabel = strings.lockAction))
        }
    }

    fun cancel(context: Context, vin: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(vin)) }
    }
}
