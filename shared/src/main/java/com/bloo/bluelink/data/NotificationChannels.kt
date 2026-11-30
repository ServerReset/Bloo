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

/** Creates a notification channel only when missing (minSdk 26, so no version guard). */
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
    if (manager.getNotificationChannel(id) != null) return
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
