package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.WatchAlert
import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.ioScope
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

/**
 * Sends a car alert to the watch the moment the phone raises it (a message, not a synced item: it is for now, and a watch that is out
 * of reach would only get it late). The watch raises it as its own notification, with its action run from the watch, and does not
 * show the phone's bridged copy, so a wrist gets one alert it can act on rather than two.
 */
object WatchAlerts {
    /** Whether alerts go to the watch app instead of being bridged: only when the watch has Bloo to raise them. */
    fun sendsToWatch(context: Context): Boolean = WatchPresence.appInstalled(context)

    fun send(context: Context, alert: WatchAlert) {
        if (!sendsToWatch(context)) return
        val app = context.applicationContext
        val bytes = Json.encodeToString(WatchAlert.serializer(), alert).encodeToByteArray()
        ioScope().launch {
            runCatching {
                val nodes = Wearable.getNodeClient(app).connectedNodes.await()
                nodes.forEach { Wearable.getMessageClient(app).sendMessage(it.id, WatchSyncProtocol.PATH_ALERT, bytes).await() }
            }
        }
    }
}
