package com.bloo.bluelink.ui

import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.bloo.bluelink.data.GeoLocation

// --- Service & links: the one place each external launch goes through ---

/** The one safe Activity launch; true when something launched, so callers can react rather than leave a dead button. */
internal fun Context.tryStart(intent: Intent): Boolean = runCatching {
    if (this !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}.isSuccess

/** Opens the system's settings page for this app's notification channel [channelId] (to hide or re-style that notification). */
internal fun Context.openChannelSettings(channelId: String): Boolean = tryStart(
    Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
        putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
        putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, channelId)
    },
)

/**
 * Opens the car's location in the default Maps app via a `geo:` intent (not hardcoded Google Maps). Shared by
 * [LocationPebble] and [CarMapFullScreenDialog] so the URI format cannot drift.
 */
internal fun openInExternalMaps(context: Context, location: GeoLocation, label: String) {
    val uri = (
        "geo:${location.latitude},${location.longitude}" +
            "?q=${location.latitude},${location.longitude}($label)"
    ).toUri()
    context.tryStart(Intent(Intent.ACTION_VIEW, uri))
}

/** Shares the car's location through the share sheet as a Google Maps link any app can resolve. */
internal fun shareLocation(context: Context, location: GeoLocation, label: String) {
    val text = "$label: https://maps.google.com/?q=${location.latitude},${location.longitude}"
    context.tryStart(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            },
            "Share location",
        ),
    )
}

/** Where Bloo's verified HTTPS links live. */
private const val LINK_BASE = "https://lordreset.duckdns.org/bloo"

/** The verified HTTPS deep link for a car: the form other devices and apps can open. Carries the car's [carLinkId], never its VIN. */
internal fun carLink(vin: String): String = "$LINK_BASE/car/${carLinkId(vin)}"

/** The verified HTTPS deep link for the Settings page. */
internal const val SETTINGS_LINK = "$LINK_BASE/settings"

/** Shares a car's link through the share sheet, so another device can open the same car. */
internal fun shareCarLink(context: Context, vin: String, name: String) {
    context.tryStart(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, name)
                putExtra(Intent.EXTRA_TEXT, carLink(vin))
            },
            "Share link",
        ),
    )
}

/** Opens [url] in the device's own browser app. Returns false when there is none to open it, so a caller can say so. */
internal fun Context.openExternalUrl(url: String): Boolean = tryStart(Intent(Intent.ACTION_VIEW, url.toUri()))

internal fun openUrl(context: Context, url: String) {
    val uri = url.toUri()
    runCatching { CustomTabsIntent.Builder().build().launchUrl(context, uri) }
        .onFailure { context.openExternalUrl(url) }
}

internal fun openApp(context: Context, packages: List<String>, fallbackUrl: String) {
    for (p in packages) {
        context.packageManager.getLaunchIntentForPackage(p)?.let {
            if (context.tryStart(it)) return
        }
    }
    openUrl(context, fallbackUrl)
}

internal fun dial(context: Context, number: String) {
    context.tryStart(Intent(Intent.ACTION_DIAL, "tel:$number".toUri()))
}
