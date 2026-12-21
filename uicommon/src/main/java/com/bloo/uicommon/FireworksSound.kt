package com.bloo.uicommon

import android.content.Context
import android.media.MediaPlayer
import android.media.RingtoneManager

/**
 * Plays a short celebratory sound for the first-run confetti: an optional bundled `res/raw/celebrate` clip, else the
 * default notification sound. No audio is synthesized.
 */
object Fireworks {
    fun playSound(context: Context) {
        val ctx = context.applicationContext
        runCatching {
            // getIdentifier by name: `celebrate` is an optional drop-in, so a compile-time R.raw reference would fail builds without it.
            @Suppress("DiscouragedApi")
            val resId = ctx.resources.getIdentifier("celebrate", "raw", ctx.packageName)
            if (resId != 0) {
                MediaPlayer.create(ctx, resId)?.apply {
                    setOnCompletionListener { it.release() }
                    start()
                }
            } else {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(ctx, uri)?.play()
            }
        }
    }
}
