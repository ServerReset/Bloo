package com.bloo.bluelink.ui

/**
 * Bloo deep links (`bloo://...`), declared as a VIEW/BROWSABLE intent filter on MainActivity.
 *
 * Navigation only, deliberately: a link can open a car or the Settings page, never run a car
 * command. Links arrive from outside the app (a browser page, a chat message, another app, a
 * Chromebook shelf link), so anything beyond "show me this" would let another app drive the car
 * through a URL. The car route still goes through the same locked-queue as app shortcuts
 * (see AppViewModel.handleShortcut), so even navigation waits for the app lock like a tap does.
 */
internal sealed interface BlooLink {
    /** `bloo://car/<vin>`: show the garage on the car with this VIN. Unknown VINs are a no-op. */
    data class Car(val vin: String) : BlooLink

    /** `bloo://settings`: travel to the Settings page of the pager. */
    data object Settings : BlooLink
}

/**
 * Parses [raw] as a Bloo link, or null when it is not one this app handles. Pure string work
 * (no android.net.Uri) so it unit-tests on the JVM like the other parsers here. Scheme and host
 * are case-insensitive (as Uri normalises them); query and fragment are ignored, so a link pasted
 * with tracking parameters still routes.
 */
internal fun parseBlooLink(raw: String?): BlooLink? {
    val text = raw?.trim().orEmpty()
    val prefix = "bloo://"
    if (!text.startsWith(prefix, ignoreCase = true)) return null
    val path = text.substring(prefix.length).substringBefore('?').substringBefore('#')
    val segments = path.split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty()) return null
    return when (segments.first().lowercase()) {
        "car" -> {
            val vin = segments.getOrNull(1)?.trim().orEmpty()
            if (vin.isEmpty() || segments.size > 2) null else BlooLink.Car(vin)
        }
        "settings" -> if (segments.size == 1) BlooLink.Settings else null
        else -> null
    }
}
