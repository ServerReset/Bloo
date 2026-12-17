package com.bloo.bluelink.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires when a scheduled command's alarm goes off. It only hands the command to
 * [ScheduledCommandWorker]: a car call can outlive the broadcast's own timeout (the shared
 * command gate may hold it for minutes), and a broadcast still running then is ANR'd.
 */
class ScheduledCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val vin = intent.getStringExtra(ScheduledCommands.EXTRA_VIN) ?: return
        val cmd = intent.getStringExtra(ScheduledCommands.EXTRA_CMD) ?: return
        val target = intent.getStringExtra(ScheduledCommands.EXTRA_TARGET) ?: "default"
        // Fired, so it is no longer pending: a reboot must not set it again.
        ScheduledCommands.forget(context, vin, cmd)
        ScheduledCommandWorker.enqueue(context.applicationContext, vin, cmd, target)
    }
}
