package com.bloo.bluelink.hooks

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Remote control for the build under test, sideload builds only (the Play build has none of this). Everything an engineer would do
 * with a finger can be done from the shell, so the screen can stay black while the app is measured and updated:
 *
 *   adb shell am broadcast -a com.bloo.bluelink.HOOK -n com.bloo.bluelink/.hooks.HooksReceiver --es cmd ui
 *   adb shell cat /sdcard/Android/data/com.bloo.bluelink/files/hook-out.txt
 *
 * Only the shell or the system can send it (the manifest requires DUMP). It never reads or enters a PIN and never gets past the app
 * lock: the lock screen is a person's to open. See [Hooks] for the commands.
 */
class HooksReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val extras: Bundle = intent.extras ?: return
        val app = context.applicationContext
        // A download (update) or a report (perf) outlasts the ten seconds a broadcast may take, and holding it open made Android put up
        // "Bloo isn't responding". They return at once and finish on their own; the sender reads the reply file when it is written.
        if (extras.getString("cmd") in LONG_RUNNING) {
            scope.launch { Hooks.handle(app, extras) }
            return
        }
        val pending = goAsync()
        scope.launch {
            try {
                Hooks.handle(app, extras)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val LONG_RUNNING = setOf("update", "perf")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
