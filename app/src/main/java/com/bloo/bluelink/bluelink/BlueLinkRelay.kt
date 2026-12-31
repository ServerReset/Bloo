package com.bloo.bluelink.bluelink

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.bloo.bluelink.R
import com.bloo.bluelink.data.Notifications
import com.bloo.bluelink.data.ensureNotificationChannel

/**
 * Mirrors the official Blue Link apps' notifications (a climate that is about to finish, a door, a charge) as Bloo's own, so they
 * show up even when Bloo misses one. What it can show depends on Android's own permissions: with Bloo's notifications off, nothing
 * can be posted, so each mirrored item is also kept in Bloo's feed ([BlueLinkFeed]) to be read when the app is opened.
 */
object BlueLinkRelay {
    /** The official apps Bloo knows of (Brand.kt): Hyundai, Genesis and Kia, US/Canada and Europe. */
    val OFFICIAL_PACKAGES: Set<String> = setOf(
        "com.stationdm.bluelink", "com.stationdm.genesis", "com.myuvo.link",
        "com.hyundai.bluelink.eu", "com.genesis.oneapp.eu", "com.kia.oneapp.eu",
    )

    const val CHANNEL_ID = "bloo_bluelink_mirror_v1"

    /** Whether a notification posted by [fromPackage] is mirrored: only the official apps', only while the switch is on, and never
     *  Bloo's own or a standing one (a progress or group summary that would repeat). */
    fun shouldMirror(
        fromPackage: String,
        ownPackage: String,
        mirrorOn: Boolean,
        ongoing: Boolean,
        groupSummary: Boolean,
        title: String?,
        text: String?,
    ): Boolean = mirrorOn &&
        fromPackage in OFFICIAL_PACKAGES &&
        fromPackage != ownPackage &&
        !ongoing &&
        !groupSummary &&
        (!title.isNullOrBlank() || !text.isNullOrBlank())

    /** A notification id in a range of its own, from the official notification's key. */
    fun notificationId(key: String): Int = 0x44_0000 or (key.hashCode() and 0xFFFF)

    /** Shows the mirrored notification as Bloo's, opening the official app when tapped. The feed keeps it either way. */
    fun post(context: Context, fromPackage: String, title: String?, text: String?, id: Int) {
        BlueLinkFeed.add(context, fromPackage, title, text)
        if (!Notifications.hasPermission(context, CHANNEL_ID)) return
        ensureNotificationChannel(
            context,
            id = CHANNEL_ID,
            name = "Blue Link (mirrored)",
            importance = NotificationManager.IMPORTANCE_DEFAULT,
            description = "Notifications from the official Blue Link app, shown by Bloo.",
            showBadge = true,
            sound = null,
        )
        val open = context.packageManager.getLaunchIntentForPackage(fromPackage)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val tap = open?.let { PendingIntent.getActivity(context, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bloo)
            .setContentTitle(title ?: text.orEmpty())
            .setContentText(text.orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.orEmpty()))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_STATUS)
            .also { if (tap != null) it.setContentIntent(tap) }
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }
}
