package com.bloo.bluelink.ui

import com.bloo.bluelink.data.settingsMode

/** Which settings the current mode shows in search; in simple mode, advanced-only settings are unreachable from search. */

/** Settings visible only in advanced mode. Per-car ones have the car name appended, so they match by prefix. */
internal val ADVANCED_ONLY_SETTINGS = setOf(
    // Per-car settings in Advanced mode only
    "Temperature unit", // Units group - per-measurement override
    "Distance unit", // Units group - per-measurement override
    "Car-running alerts", // Notifications card - advanced-only
    "Car-started alerts", // Notifications card - advanced-only
    "Left-unlocked alert delay", // Notifications card - advanced-only minutes field
    "Door-open alert delay", // Notifications card - advanced-only minutes field
    "Car-running alert delay", // Notifications card - advanced-only minutes field

    // Identity paperwork (Advanced only), car-name suffixed. Service fields are not here: the card shows them in Simple too.
    "Licence plate · ", // Prefix for "Licence plate · <car name>"
    "VIN · ", // Prefix for "VIN · <car name>"
)

/** Whether a setting is available in the current mode. */
internal fun isSettingAvailableInMode(settingTitle: String, settingsMode: String): Boolean {
    if (settingsMode == "advanced") return true
    // Check for exact match or prefix match (for per-car settings with car names)
    return !ADVANCED_ONLY_SETTINGS.any { prefix ->
        settingTitle == prefix || settingTitle.startsWith(prefix)
    }
}
