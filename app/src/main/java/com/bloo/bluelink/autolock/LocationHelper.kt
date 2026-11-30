package com.bloo.bluelink.autolock

import com.bloo.bluelink.data.hasPermission
import android.content.Context
import com.bloo.bluelink.data.hasLocationPermission
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import com.bloo.bluelink.data.DeviceStatus
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * A single best-effort current-location read (the phone's own last-known position), and a
 * continuous stream of the same for surfaces that want it live.
 */
object LocationHelper {
    /** How often the live stream asks for a fix, and the fastest it will accept one. */
    const val LIVE_INTERVAL_MS = 10_000L
    const val LIVE_MIN_INTERVAL_MS = 5_000L

    fun hasPermission(context: Context): Boolean = context.hasLocationPermission()

    /**
     * One best-effort current-location read: a fresh high-accuracy fix, else the last known one (a
     * fresh read routinely times out indoors).
     */
    suspend fun currentLocation(context: Context): android.location.Location? {
        if (!hasPermission(context)) return null
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val fresh = try {
            suspendCancellableCoroutine<android.location.Location?> { cont ->
                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } catch (_: SecurityException) {
            null
        }
        if (fresh != null) return fresh
        return try {
            suspendCancellableCoroutine<android.location.Location?> { cont ->
                fused.lastLocation
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } catch (_: SecurityException) {
            null
        }
    }

    /**
     * A continuous stream of fused location fixes, for surfaces that want the device's own position
     * to track in real time (the car map's "you are here" dot, weather's distance-to-car).
     *
     * With no permission the flow CLOSES at once, so the collector's job completes and can be
     * replaced after a later grant (see AppViewModel.ensureLiveDeviceLocation).
     */
    fun liveUpdates(
        context: Context,
        intervalMs: Long = LIVE_INTERVAL_MS,
        minUpdateMs: Long = LIVE_MIN_INTERVAL_MS,
        // Balanced, not GPS-grade: a "you are here" dot on a street map and a distance to the car need a
        // fix within a few tens of metres, which Wi-Fi and cell give, at a fraction of the battery.
        priority: Int? = null,
    ): Flow<android.location.Location> = callbackFlow {
        val policy = DeviceStatus.policy(context)
        // Lean (see PowerPolicy): low-power fixes, a third as often.
        val effectivePriority = priority ?: if (policy.highAccuracyLocation) Priority.PRIORITY_BALANCED_POWER_ACCURACY else Priority.PRIORITY_LOW_POWER
        if (!hasPermission(context)) {
            close()
            return@callbackFlow
        }
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(effectivePriority, intervalMs * policy.pollIntervalMultiplier)
            .setMinUpdateIntervalMillis(minUpdateMs)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        try {
            fused.requestLocationUpdates(request, callback, null)
        } catch (_: SecurityException) {
            close()
            return@callbackFlow
        }
        awaitClose { fused.removeLocationUpdates(callback) }
    }
}
