package com.bloo.bluelink.data

import android.content.Context
import com.bloo.bluelink.suspendRunCatching

/**
 * A climate start that brings no settings of its own (the widget's Climate button, the watch's, a quick tile) runs the car's
 * "Default start" (Settings, the car, Default start), as the app's own Start does: the chosen preset, or smart climate. Before, those
 * starts used the built-in defaults whatever was chosen (GitHub issue #18). A command with its own settings, a stop, or anything that
 * cannot be resolved (no weather for smart, a deleted preset) goes as it came.
 */
suspend fun CarCommand.withDefaultStart(context: Context): CarCommand {
    if (action != CarAction.TOGGLE_CLIMATE && action != CarAction.CLIMATE_ON) return this
    if (this != CarCommand(vin, action)) return this
    val store = SettingsStore(context)
    val presetId = suspendRunCatching { store.defaultClimatePreset(vin) }.getOrNull()
    val request = if (presetId != null) {
        suspendRunCatching { store.climatePresets(vin).firstOrNull { it.id == presetId }?.request }.getOrNull()
    } else {
        // Null while the climate is already on (a toggle then stops it), so no weather is fetched for a stop.
        suspendRunCatching { smartClimateRequestFor(context, vin) }.getOrNull()
    }
    return request?.let { withClimate(it) } ?: this
}
