package com.bloo.bluelink.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles an action button tapped on a Bloo alert notification: runs the command via
 * [CarCommandRunner], dismisses the alert, and posts whether it worked (a car may refuse to lock).
 */
class AlertActionReceiver : BroadcastReceiver() {
    /**
     * Runs the tapped command under [goAsync] (so the process isn't killed mid-request), replacing the
     * alert with the outcome; `pending.finish()` always runs in `finally`.
     */
    override fun onReceive(context: Context, intent: Intent) {
        // Sealed after a phone restart until the user signs in (see BootGate).
        if (BootGate.isLocked(context)) return
        // The live charging bar was swiped away: record it so it isn't reposted this session (see LiveCharge.sync).
        if (intent.action == ACTION_LIVE_CHARGE_DISMISSED) {
            val vin = intent.getStringExtra(EXTRA_VIN) ?: return
            val ctx = context.applicationContext
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runCatching { SettingsStore(ctx).setLiveChargeDismissed(vin, true) }
                } finally {
                    pending.finish()
                }
            }
            return
        }
        if (intent.action != ACTION_RUN) return
        val vin = intent.getStringExtra(EXTRA_VIN) ?: return
        val action = intent.getStringExtra(EXTRA_ACTION) ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
        // Where the confirmation goes: notifId for alerts; the live charging bar passes its own, as it owns its id.
        val confirmId = intent.getIntExtra(EXTRA_CONFIRM_ID, notifId)
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "Command"
        val ctx = context.applicationContext

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Clear the original alert immediately so the tap feels responsive.
                if (notifId != -1) runCatching { NotificationManagerCompat.from(ctx).cancel(notifId) }
                val result = runCatching { CarCommandRunner.execute(ctx, CarCommand(vin, action)) }
                    .getOrNull()
                val ok = result?.ok == true
                val title = if (ok) "$label sent" else "$label failed"
                val text = if (ok) {
                    "Bloo sent the command to your car."
                } else {
                    result?.message ?: "Couldn't reach the car. Try again from the app."
                }
                // Replaces the alert in place; `confirmId` keeps it off the live bar's id, which LiveCharge reposts each poll.
                // A refused tap sent nothing and the command already in flight is the one that reports, so it says nothing here.
                if (confirmId != -1 && result?.refused != true) Notifications.post(ctx, confirmId, title, text)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_RUN = "com.bloo.bluelink.ALERT_ACTION"

        /** Fired by the live charging bar's own deleteIntent when the user dismisses it. */
        const val ACTION_LIVE_CHARGE_DISMISSED = "com.bloo.bluelink.LIVE_CHARGE_DISMISSED"
        const val EXTRA_VIN = IntentExtras.VIN
        const val EXTRA_ACTION = IntentExtras.ACTION
        const val EXTRA_NOTIF_ID = "notif_id"

        /** Optional: id for the "sent"/"failed" confirmation, when it must NOT reuse
         *  [EXTRA_NOTIF_ID]. Absent means reuse, which is what the alerts want. */
        const val EXTRA_CONFIRM_ID = "confirm_notif_id"
        const val EXTRA_LABEL = "label"
    }
}
