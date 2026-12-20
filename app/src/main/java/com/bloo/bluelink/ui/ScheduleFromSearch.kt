package com.bloo.bluelink.ui

import android.content.Context
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.formatMinuteOfDay
import com.bloo.bluelink.work.ScheduledCommands

/**
 * Carries out a search command that names a clock time, and returns what to tell the person, or null when the command has no time.
 * Only locks and unlocks are timed: each is set as an exact alarm for that time.
 */
internal fun scheduleFromSearch(context: Context, vehicle: Vehicle, command: ParsedVehicleCommand, strings: com.bloo.bluelink.ui.strings.BlooStrings): String? {
    val at = command.atMinute ?: return null
    val exact = ScheduledCommands.schedule(context, vehicle.vin, command.cmd, command.climateTarget, at)
    val title = if (command.cmd == "open_app") strings.openingAppForLabel
        else commandCatalog(strings).firstOrNull { it.id == command.cmd }?.title ?: command.label
    val scheduled = strings.scheduledAtTpl.replace("%1\$s", title).replace("%2\$s", vehicle.name).replace("%3\$s", formatMinuteOfDay(at))
    return if (exact) scheduled else scheduled + strings.scheduledLateSuffix
}
