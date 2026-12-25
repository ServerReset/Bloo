package com.bloo.bluelink.ui

/**
 * Bloo deep links (`bloo://...` and the verified HTTPS app link), declared as VIEW/BROWSABLE
 * intent filters on MainActivity. The HTTPS form (https://lordreset.duckdns.org/bloo/...) is
 * autoVerify-verified against the assetlinks.json served from that domain (canonical copy:
 * docs/assetlinks.json in this repo; it lists the upload-key fingerprint plus both Play
 * app-signing fingerprints — classical and post-quantum — read from Play Console, so sideload
 * and Play-distributed builds alike verify the link).
 *
 * Navigation only, deliberately: a link can open a car or the Settings page, never run a car
 * command. Links arrive from outside the app (a browser page, a chat message, another app, a
 * Chromebook shelf link), so anything beyond "show me this" would let another app drive the car
 * through a URL. The car route still goes through the same locked-queue as app shortcuts
 * (see AppViewModel.handleShortcut), so even navigation waits for the app lock like a tap does.
 */
internal sealed interface BlooLink {
    /** `bloo://car/<id>`: show the garage on this car, by its [carLinkId] or (inside the app, and in older links) its VIN. Unknown is a no-op. */
    data class Car(val id: String) : BlooLink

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
    // Two accepted spellings of the same routes: bloo://car/<vin> and the verified HTTPS app
    // link https://lordreset.duckdns.org/bloo/car/<vin> (the manifest limits the HTTPS filter
    // to that host and /bloo/ prefix; the parser checks both itself, since intent data can in
    // principle arrive by other routes).
    val rest = when {
        text.startsWith("bloo://", ignoreCase = true) -> text.substring("bloo://".length)
        text.startsWith("https://", ignoreCase = true) -> {
            val afterScheme = text.substring("https://".length)
            val hostAndPath = "lordreset.duckdns.org/bloo/"
            if (!afterScheme.startsWith(hostAndPath, ignoreCase = true)) return null
            afterScheme.substring(hostAndPath.length)
        }
        else -> return null
    }
    val path = rest.substringBefore('?').substringBefore('#')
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

/**
 * A car's name in links that leave the phone: a chat message, another device, the address bar of a browser that opens one. Never the
 * VIN, which identifies the car and its owner to anyone who reads the link. A fingerprint of it instead, the same on every device that
 * has the car, and deliberately short: 25 bits tell the few cars of a garage apart but fit hundreds of possible VINs each, so the VIN
 * cannot be worked back out by trying them all.
 */
internal fun carLinkId(vin: String): String {
    val hash = java.security.MessageDigest.getInstance("SHA-256").digest("bloo-car-link:${vin.trim().uppercase()}".toByteArray())
    val bits = (0..3).fold(0L) { acc, i -> (acc shl 8) or (hash[i].toLong() and 0xFF) }
    return (0 until 5).map { "abcdefghijklmnopqrstuvwxyz234567"[((bits shr (27 - 5 * it)) and 31).toInt()] }.joinToString("")
}

/** Whether a link's [id] means the car with this [vin]. */
internal fun linkMeans(id: String, vin: String): Boolean = id.equals(vin, ignoreCase = true) || id.equals(carLinkId(vin), ignoreCase = true)

/** The extra an Assistant App Action (res/xml/shortcuts.xml) passes the requested feature in. */
internal const val APP_ACTION_FEATURE = "feature"

/**
 * The link a Gemini/Assistant App Action asked for, read as a bloo:// path ("settings",
 * "car/<vin>"). Anything else is null. Navigation only, exactly like every other link.
 */
internal fun appActionLink(feature: String?): BlooLink? {
    val text = feature?.trim().orEmpty()
    if (text.isEmpty()) return null
    return parseBlooLink("bloo://$text")
}

/**
 * The Bloo link inside shared text (a chat message, a note), or null. Only the first link-looking
 * token is tried, and trailing punctuation is dropped, so "look: https://.../car/ABC123." still
 * routes. Pure string work, like [parseBlooLink], so it unit-tests on the JVM.
 */
internal fun sharedTextLink(text: String?): BlooLink? {
    val raw = text?.trim().orEmpty()
    if (raw.isEmpty()) return null
    val starts = listOf("bloo://", "https://lordreset.duckdns.org/bloo/")
    val at = starts
        .mapNotNull { start -> raw.indexOf(start, ignoreCase = true).takeIf { it >= 0 } }
        .minOrNull() ?: return null
    val token = raw.substring(at)
        .takeWhile { !it.isWhitespace() }
        .trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')
    return parseBlooLink(token)
}
