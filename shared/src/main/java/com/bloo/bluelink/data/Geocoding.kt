package com.bloo.bluelink.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long the API 33+ async geocoder gets before raw coordinates are shown instead. */
const val GEOCODE_TIMEOUT_MS = 6_000L

/** Coordinates as a place name ([GeocodedPlace]), or null; the one implementation, also used on a user-awaited Locate tap. */
suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): GeocodedPlace? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.getDefault())
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                // Out-of-range coordinates throw here: no name, not a crash.
                try {
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (cont.isActive) cont.resume(addresses.firstOrNull()?.let { formatPlaceName(it) })
                        }

                        override fun onError(message: String?) {
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                } catch (e: IllegalArgumentException) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    } else {
        // The same cap as the async path. The blocking geocoder cannot be interrupted, but the
        // timeout frees the caller instead of letting a stalled lookup hold it for good.
        withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching {
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()?.let { formatPlaceName(it) }
                }.getOrNull()
            }
        }
    }
}
