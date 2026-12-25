package com.bloo.bluelink.wear

import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.privatePrefs

/**
 * This install's own mark on the launches it prepares for tiles and complications. The system must be able to start the watch app, so
 * any app on the watch can; only a launch carrying this key may bring an action with it (unlock, climate), anything else just opens Bloo.
 */
internal object WearLaunchKey {
    const val EXTRA = "bloo_key"

    fun of(context: Context): String {
        val prefs = context.privatePrefs("launch")
        return prefs.getString(EXTRA, null)
            ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString(EXTRA, it).apply() }
    }

    fun isOn(context: Context, intent: Intent): Boolean = intent.getStringExtra(EXTRA) == of(context)
}
