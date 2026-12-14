package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.hasPermission
import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity

/**
 * Registers Activity Recognition transition updates so a driving -> walking transition can
 * confirm the user actually left the car (a second signal beyond the Bluetooth disconnect).
 * Ported from i5-AutoLock's `ActivityRecognitionManager`. App-wide, not per-VIN; [AutoLockController] starts and stops it around confirmation windows.
 */
object ActivityRecognitionManager {
    private fun pendingIntent(context: Context): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(context, 0, Intent(context, AutoLockActivityReceiver::class.java), flags)
    }

    @SuppressLint("InlinedApi") // The API-29 constant is only compared by hasPermission's own guard.
    internal fun hasPermission(context: Context): Boolean =
        context.hasPermission(Manifest.permission.ACTIVITY_RECOGNITION, Build.VERSION_CODES.Q)

    @SuppressLint("MissingPermission") // Guarded by hasPermission() + runCatching.
    fun start(context: Context) {
        if (!hasPermission(context)) return
        val transitions = listOf(DetectedActivity.WALKING, DetectedActivity.ON_FOOT).map { type ->
            ActivityTransition.Builder()
                .setActivityType(type)
                .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                .build()
        }
        runCatching {
            ActivityRecognition.getClient(context)
                .requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pendingIntent(context))
        }
    }

    @SuppressLint("MissingPermission") // Guarded by hasPermission() + runCatching.
    fun stop(context: Context) {
        if (!hasPermission(context)) return
        runCatching { ActivityRecognition.getClient(context).removeActivityTransitionUpdates(pendingIntent(context)) }
    }
}
