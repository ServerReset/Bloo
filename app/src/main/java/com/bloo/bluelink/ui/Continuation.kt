package com.bloo.bluelink.ui

import com.bloo.bluelink.data.Screen

/**
 * The link a cross-device continuation (Android's Handoff, Assistant, ChromeOS "resume") should
 * reopen this moment at: the car being looked at or the Settings page, as the verified HTTPS app
 * link (see DeepLinks.kt), so the other device lands in the same place rather than at the app's
 * front door.
 *
 * Null when there is nothing worth resuming (login, onboarding, no car) -- the app then opens
 * normally on the other device.
 */
internal fun continueUri(screen: Screen, selectedVin: String?, onSettings: Boolean = false): String? = when {
    screen != Screen.Garage || selectedVin.isNullOrBlank() -> null
    onSettings -> SETTINGS_LINK
    else -> carLink(selectedVin)
}
