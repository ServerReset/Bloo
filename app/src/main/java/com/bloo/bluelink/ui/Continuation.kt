package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen

/**
 * The URI a cross-device continuation (Assistant, ChromeOS "resume", a linked device) should
 * reopen this moment at: the car being looked at, as the verified HTTPS app link (see
 * DeepLinks.kt), so the other device lands on the same car rather than the app's front door.
 *
 * Null when there is nothing worth resuming (login, onboarding, no car) -- the app then opens
 * normally on the other device.
 */
internal fun continueUri(screen: Screen, selectedVin: String?): String? = when (screen) {
    Screen.Garage -> selectedVin?.takeIf { it.isNotBlank() }?.let { carLink(it) }
    else -> null
}
