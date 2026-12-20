package com.bloo.bluelink.data

import android.content.Context
import com.bloo.bluelink.R
import com.bloo.bluelink.Shortcuts
import androidx.core.app.NotificationCompat

/**
 * The one notification that is allowed to appear while the app is sealed after a restart (see
 * [BootGate]): it asks the user to open the app and sign in, so alerts and AutoLock can resume.
 */
object BootReauthNotice {
    private const val ID = 4107

    fun post(context: Context, strings: com.bloo.bluelink.ui.strings.BlooStrings) = postSealedNotice(
        context,
        channelId = "bloo_reauth",
        channelName = strings.reauthChannelName,
        channelDescription = strings.reauthChannelDesc,
        id = ID,
        smallIcon = R.drawable.ic_stat_bloo,
        title = strings.reauthTitle,
        text = strings.reauthText,
        bigText = strings.reauthText,
        category = NotificationCompat.CATEGORY_STATUS,
        contentIntent = Shortcuts.openCardPendingIntent(context.applicationContext, vin = null),
    )

    fun cancel(context: Context) = cancelNotice(context, ID)
}
