package com.bloo.bluelink.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.bloo.bluelink.BlooApplication
import java.util.concurrent.TimeUnit

/**
 * Thin wrapper around `WorkManager.getInstance(context)`.
 *
 * The manifest removes WorkManager's startup initializer (it did Room/executor work on main before
 * Application.onCreate); [BlooApplication]'s `Configuration.Provider` initializes it on demand for
 * every caller, WorkManager's own services included.
 */
internal object WorkManagerInit {
    fun of(context: Context): WorkManager = WorkManager.getInstance(context.applicationContext)
}

/** The one constraint every periodic worker here asks for: a connected network. */
internal fun connectedConstraints(): androidx.work.Constraints =
    androidx.work.Constraints.Builder()
        .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
        .build()

/**
 * Schedules the periodic worker [W] under [name], on the connected-network constraint every periodic worker here asks for. [policy]
 * decides what an existing schedule under [name] does: UPDATE replaces it with this one, KEEP leaves it running. [configure] adds anything
 * a worker needs on top (backoff, say).
 */
internal inline fun <reified W : androidx.work.ListenableWorker> enqueuePeriodic(
    context: Context,
    name: String,
    interval: Long,
    unit: TimeUnit,
    policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE,
    configure: PeriodicWorkRequest.Builder.() -> Unit = {},
) {
    val request = PeriodicWorkRequestBuilder<W>(interval, unit)
        .setConstraints(connectedConstraints())
        .apply(configure)
        .build()
    WorkManagerInit.of(context).enqueueUniquePeriodicWork(name, policy, request)
}
