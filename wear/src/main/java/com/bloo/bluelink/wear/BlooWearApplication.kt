package com.bloo.bluelink.wear

import android.app.Application

/**
 * The watch app's process. It only warms the settings the watch reads before its first frame (its look, theme and presets): each lives
 * in a preferences file that is read from disk by whoever opens it first, and on a watch's slow storage those reads held the first
 * frame back on the main thread.
 */
class BlooWearApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val app = applicationContext
        Thread({
            runCatching {
                WearLook.reduceEffects(app)
                WearPresets.ensureLoaded(app)
                WearAccent.load(app)
                WearGlass.load(app)
                WearType.load(app)
                WearClimateChoices.load(app)
            }
        }, "bloo-wear-warmup").apply { priority = Thread.NORM_PRIORITY }.start()
    }
}
