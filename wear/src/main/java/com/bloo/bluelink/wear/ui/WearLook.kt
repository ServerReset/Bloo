package com.bloo.bluelink.wear

import android.content.Context
import androidx.core.content.edit
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.data.WatchLookPrefs
import com.bloo.bluelink.data.WatchSyncProtocol
import com.bloo.bluelink.data.privatePrefs
import com.bloo.bluelink.ioScope
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json

/**
 * The watch's own settings (face controls, reduced effects, auto lock), stored by the phone with its settings. The
 * phone is the source of truth once it has any: pushes bring them ([applyOrSeed]); local changes go up ([sendToPhone]).
 */
internal object WearLook {
    private fun prefs(context: Context) =
        context.privatePrefs("bloo_watch_look")

    /** The wearer's own "reduce effects" switch (blur, motion and animation off, as under Battery Saver). */
    fun reduceEffects(context: Context): Boolean = prefs(context).getBoolean("reduce_effects", false)

    fun setReduceEffects(context: Context, on: Boolean) {
        prefs(context).edit { putBoolean("reduce_effects", on) }
        DeviceStatus.setManualLean(on)
    }

    fun current(context: Context) = WatchLookPrefs(
        // Only controls somebody chose: the defaults showing are not a choice, and must not overwrite the phone's.
        slots = if (WearFacePrefs.hasSaved(context)) WearFacePrefs.load(context) else emptyList(),
        reduceEffects = reduceEffects(context),
        autoLock = WearAutoLock.isEnabled(context),
    )

    /** Tell the phone about a change made here, so it keeps it (and Drive with it) and the two stay the same. */
    fun sendToPhone(context: Context) = send(context, markDirty = true)

    /**
     * A local change the phone has not confirmed: the phone's older copy must not overwrite it, and it is re-sent with the next push.
     */
    private fun dirty(context: Context) = prefs(context).getBoolean("look_dirty", false)

    private fun send(context: Context, markDirty: Boolean) {
        val app = context.applicationContext
        if (markDirty) prefs(app).edit { putBoolean("look_dirty", true) }
        val bytes = Json.encodeToString(WatchLookPrefs.serializer(), current(app)).encodeToByteArray()
        WearMessages.sendLater(app, WatchSyncProtocol.PATH_LOOK_PREFS, bytes)
    }

    private var seeded = false

    /** The phone's copy if it has one; otherwise offer this watch's own, once, so the phone has something to keep. */
    fun applyOrSeed(context: Context, look: WatchLookPrefs?) {
        val app = context.applicationContext
        if (look == null) {
            if (!seeded) { seeded = true; send(app, markDirty = false) }
            return
        }
        if (dirty(app)) {
            // The phone confirms a change by pushing it back unchanged; until then ours stands, and goes up again.
            val mine = current(app)
            val confirmed = (mine.slots.isEmpty() || mine.slots == look.slots) &&
                mine.reduceEffects == look.reduceEffects && mine.autoLock == look.autoLock
            if (!confirmed) { send(app, markDirty = true); return }
            prefs(app).edit { putBoolean("look_dirty", false) }
        }
        apply(app, look)
    }

    internal fun apply(context: Context, look: WatchLookPrefs) {
        if (look.slots.isNotEmpty()) {
            val slots = WearFacePrefs.parse(look.slots.joinToString(","))
            if (slots != WearFacePrefs.load(context)) {
                WearFacePrefs.save(context, slots)
                WearSurfaces.refresh(context)
            }
        }
        if (look.reduceEffects != reduceEffects(context)) setReduceEffects(context, look.reduceEffects)
        if (look.autoLock != WearAutoLock.isEnabled(context)) WearAutoLock.setEnabled(context, look.autoLock)
    }
}
