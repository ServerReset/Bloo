package com.bloo.bluelink.bluelink

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.bloo.bluelink.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Reads the official Blue Link apps' notifications, once the user grants notification access to Bloo in Android's settings. It only
 * mirrors (see [BlueLinkRelay.shouldMirror]); it never reads or changes anything else on the phone.
 */
class BlueLinkNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val groupSummary = (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
        scope.launch {
            val on = runCatching { SettingsStore(applicationContext).appearance.first().mirrorBlueLink }.getOrDefault(false)
            if (!BlueLinkRelay.shouldMirror(sbn.packageName, packageName, on, sbn.isOngoing, groupSummary, title, text)) return@launch
            BlueLinkRelay.post(applicationContext, sbn.packageName, title, text, BlueLinkRelay.notificationId(sbn.key))
        }
    }
}
