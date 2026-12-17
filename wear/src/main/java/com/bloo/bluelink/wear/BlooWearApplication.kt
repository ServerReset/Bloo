package com.bloo.bluelink.wear

import android.app.Application
import androidx.work.Configuration

/**
 * The watch app's process. It only warms the settings the watch reads before its first frame (its look, theme and presets): each lives
 * in a preferences file that is read from disk by whoever opens it first, and on a watch's slow storage those reads held the first
 * frame back on the main thread.
 *
 * Also implements [Configuration.Provider] for WorkManager on-demand initialization: the manifest removes the default initializer, so
 * WorkManager costs nothing at startup -- it is set up when a notification action or AutoLock actually enqueues work.
 */
class BlooWearApplication : Application(), Configuration.Provider {
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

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
