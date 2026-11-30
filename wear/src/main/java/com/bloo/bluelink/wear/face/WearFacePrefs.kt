package com.bloo.bluelink.wear

import android.content.Context
import androidx.core.content.edit
import com.bloo.bluelink.data.privatePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Which control sits in each quarter of the watch face (top-left, top-right, bottom-left, bottom-right), kept on
 * the watch in plain prefs. A control the car cannot do leaves its quarter quiet.
 */
object WearFacePrefs {
    val positions = listOf("Top left", "Top right", "Bottom left", "Bottom right")

    private fun prefs(context: Context) =
        context.privatePrefs("bloo_watch_face")

    fun load(context: Context): List<String> = parse(prefs(context).getString("slots", null))

    /** Whether the wearer (or the phone) has ever chosen the four controls, as opposed to the defaults showing. */
    fun hasSaved(context: Context): Boolean = prefs(context).contains("slots")

    private var live: MutableStateFlow<List<String>>? = null

    /**
     * The choice as one live flow shared by every car's page: the pager keeps neighbours composed, so a per-page read
     * would leave other cars on stale controls. Updated by [save].
     */
    fun flow(context: Context): StateFlow<List<String>> =
        live ?: synchronized(this) { live ?: MutableStateFlow(load(context)).also { live = it } }

    /** The four stored choices, or the defaults when nothing is stored or what is stored is not four known keys. */
    internal fun parse(saved: String?): List<String> {
        val slots = saved?.split(",")
        val valid = slots != null && slots.size == 4 && slots.all { it == WearFaceControls.NONE || WearFaceControls.byKey(it) != null }
        return if (valid) slots else WearFaceControls.defaults
    }

    fun save(context: Context, slots: List<String>) {
        prefs(context).edit { putString("slots", slots.joinToString(",")) }
        live?.value = slots
    }
}
