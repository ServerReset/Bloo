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
        val pending = goAsync()
        val app = context.applicationContext
        scope.launch {
            try {
                Hooks.handle(app, extras)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
