package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.hasPermission
import androidx.core.net.toUri
import com.bloo.bluelink.data.ChannelOnce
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
 * The lasting notification AutoLock posts when it ACTS: "Locked <car>" after a real lock, or
 * "Would have locked <car>" in dry-run. Distinct from [AutoLockNotification]'s in-flight
 * progress notification, which is low-importance, silent, and torn down a few seconds after
 * the evaluation ends -- that one is a live status readout, this one is the record of what
 * happened, and it is the only feedback a dry-run user gets at all.
 *
 * Its own channel, with its own sound: the car-door-lock clip in `res/raw`, so an AutoLock
 * event is recognisable by ear without looking at the phone. That channel is deliberately
 * separate from the in-flight one so the user can silence the running commentary without
 * silencing the outcome (and vice versa), and separate from car alerts/events so "my car
 * locked itself" never rides the same channel as "your door is open".
 */
object AutoLockEventNotifier {
    /**
     * Versioned: a notification channel's sound and importance are fixed when the channel is
     * first created -- Android silently ignores any later change to an existing channel -- so
     * changing the clip or the importance for EXISTING installs requires a new id. The suffix
     * is what makes that possible without asking the user to clear app data.
     */
    private const val CHANNEL_ID = "bloo_autolock_events_v1"

    private val channel = ChannelOnce()

    /** The bundled car-door-lock clip as a notification-sound URI. */
    fun carLockSound(context: Context): Uri =
        "android.resource://${context.packageName}/${R.raw.car_door_lock}".toUri()

    private fun ensureChannel(context: Context) = channel.ensure {
        ensureNotificationChannel(
            context,
            id = CHANNEL_ID,
            name = "AutoLock events",
            importance = NotificationManager.IMPORTANCE_DEFAULT,
            description = "Your car was locked automatically (or, in testing mode, would have been)",
            showBadge = true,
            sound = carLockSound(context),
        )
    }

    /** A notification id per car, in a range of its own (0x42...) so it can never collide
     *  with the in-flight notification (0x41...) or with the per-alert ids. */
    fun notificationId(vin: String): Int = 0x42_0000 or (vin.hashCode() and 0xFFFF)

    /**
     * Posts the outcome for [vin]. [dryRun] changes the wording AND the promise being made:
     * a dry-run notification must not read like something happened to the car, because
     * nothing did.
     */
    fun notifyLocked(context: Context, vin: String, carName: String, dryRun: Boolean) {
        // Same three-way permission gate every other notification path uses (runtime grant,
        // notifications enabled, channel not blocked). Without it a user who has blocked this
        // channel would still see the in-flight notification's own teardown happen, which
        // reads as a glitch.
        if (!Notifications.hasPermission(context, CHANNEL_ID)) return
        ensureChannel(context)

        val title = if (dryRun) "Would have locked $carName" else "Locked $carName"
        // Both wordings name the COMMAND explicitly: a real lock says the lock command was
        // sent, and testing mode says it WOULD have been sent (and that nothing was). Reported
        // directly -- the outcome notification should say what AutoLock actually did with the
        // car, not just the resulting state.
        val text = if (dryRun) {
            "Testing mode: AutoLock would have sent the lock command, but nothing was sent."
        } else {
            "AutoLock sent the lock command after you walked away."
        }

        val contentIntent = Shortcuts.openCardPendingIntent(context, vin, requestCode = notificationId(vin))

        val builder = Notifications.baseBuilder(context, CHANNEL_ID, title, text)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            // Said outright: shown on a paired watch as well as the phone (Wear OS bridges every notification that is not
            // local-only), so "my car locked itself" reaches the wrist. The watch's own AutoLock raises the same kind of
            // alert for itself (WearNotifier.autoLockResult), under the one "Auto lock" switch both devices share.
            // On the watch as its own alert when it has Bloo (see WatchAlerts), else bridged.
            .setLocalOnly(WatchAlerts.sendsToWatch(context))
            // So an old "locked" is not mistaken for the latest one.
            .clearsAfterAWhile()
        builder.setContentIntent(contentIntent)
        // Lock on this one too, so every AutoLock notification carries it: in testing mode nothing was sent, and otherwise a second
        // lock is a quick way to be sure.
        builder.addAction(Notifications.commandAction(context, notificationId(vin), 0, Notifications.Action("Lock", vin, CarAction.LOCK)))

        if (postBuilt(context, notificationId(vin), builder)) {
            WatchAlerts.send(context, WatchAlert(notificationId(vin), title, text, vin = vin, action = CarAction.LOCK, actionLabel = "Lock"))
        }
    }

    fun cancel(context: Context, vin: String) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(vin)) }
    }
}
