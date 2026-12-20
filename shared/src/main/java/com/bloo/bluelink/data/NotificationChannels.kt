package com.bloo.bluelink.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import androidx.core.app.NotificationCompat

/** How long a notice about something that happened stays in the shade untouched before the system takes it down. */
const val NOTICE_CLEAR_AFTER_MS = 30 * 60 * 1000L

/** Has the system time this notification out, so a stale "car locked" doesn't read as current (works with the app closed). */
fun NotificationCompat.Builder.clearsAfterAWhile(): NotificationCompat.Builder = setTimeoutAfter(NOTICE_CLEAR_AFTER_MS)

/** Whether a channel's displayed label moved: pure, so the rename rule is unit-testable off-device. */
fun channelLabelsDiffer(existingName: String?, existingDescription: String?, name: String, description: String): Boolean =
    existingName != name || existingDescription != description

/**
 * Creates a notification channel when missing, and refreshes its name/description when they moved
 * (minSdk 26, so no version guard). Android locks importance/sound/badge at first creation but lets
 * name and description change on re-creation, so a later wording — notably a language change —
 * reaches system settings instead of freezing at whatever the first creation used.
 */
fun ensureNotificationChannel(
    context: Context,
    id: String,
    name: String,
    importance: Int,
    description: String,
    showBadge: Boolean = true,
    sound: Uri? = null,
) {
    val manager = context.getSystemService(NotificationManager::class.java)
    val existing = manager.getNotificationChannel(id)
    if (existing != null) {
        if (channelLabelsDiffer(existing.name?.toString(), existing.description, name, description)) {
            manager.createNotificationChannel(
                NotificationChannel(id, name, existing.importance).apply { this.description = description },
            )
        }
        return
    }
    manager.createNotificationChannel(
        NotificationChannel(id, name, importance).apply {
            this.description = description
            setShowBadge(showBadge)
            if (sound != null) {
                setSound(
                    sound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        },
    )
}

/** Posts the one notice allowed while sealed after a restart; failures are swallowed so the boot path never crashes. */
fun postSealedNotice(
    context: Context,
    channelId: String,
    channelName: String,
    id: Int,
    smallIcon: Int,
    title: String,
    text: String,
    contentIntent: PendingIntent,
    channelDescription: String? = null,
    bigText: String? = null,
    category: String? = null,
) {
    val app = context.applicationContext
    val nm = app.getSystemService(NotificationManager::class.java) ?: return
    nm.createNotificationChannel(
        NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
            channelDescription?.let { description = it }
        },
    )
    val n = NotificationCompat.Builder(app, channelId)
        .setSmallIcon(smallIcon)
        .setContentTitle(title)
        .setContentText(text)
        .apply {
            bigText?.let { setStyle(NotificationCompat.BigTextStyle().bigText(it)) }
            category?.let { setCategory(it) }
        }
        .setContentIntent(contentIntent)
        .setAutoCancel(true)
        .build()
    runCatching { nm.notify(id, n) }
}

/** Takes down the notice [id] (see [postSealedNotice]) once the device is unsealed. */
fun cancelNotice(context: Context, id: Int) {
    runCatching { context.getSystemService(NotificationManager::class.java)?.cancel(id) }
}

/** A notification channel created at most once per process ([ensure] is a no-op after the first call). */
class ChannelOnce {
    @Volatile private var done = false

    fun ensure(create: () -> Unit) {
        if (done) return
        synchronized(this) {
            if (!done) {
                create()
                done = true
            }
        }
    }
}
