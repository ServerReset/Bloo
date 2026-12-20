package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.doorLockLabel
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.isDriving
import com.bloo.bluelink.data.formatDistanceGrouped
import com.bloo.bluelink.data.parseOdometerMiles
import com.bloo.bluelink.data.serviceCountdown
import com.bloo.bluelink.data.serviceDue

/**
 * What the details page says about a car as label/value pairs: a "status" group and a "care" group, each row only
 * when the car reports it. Pure, so it is testable.
 */
internal object WearCarFacts {
    // Labels stay canonical keys (the pebbles look facts up by them); values are localized.
    fun status(v: VehicleSnapshot, metric: Boolean = com.bloo.bluelink.wear.WearPresets.metricDistance, strings: WearStrings = WearStringsEn): List<Pair<String, String>> = buildList {
        if (v.hasBattery) v.percent?.let { add("Battery" to "$it%") }
        v.rangeLabel(metric)?.let { add("Range" to it) }
        (when (v.locked) { true -> strings.lockedWord; false -> strings.unlockedWord; null -> null })?.let { add("Doors" to it) }
        v.climateOn?.let { add("Climate" to (if (it) strings.onWord else strings.offWord)) }
        if (v.hasBattery) {
            v.charging?.let { add("Charging" to (if (it) strings.yesWord else strings.noWord)) }
            v.chargeLimitPct?.let { add("Charge limit" to "$it%") }
        } else {
            v.engineOn?.let { add("Engine" to (if (it) strings.runningWord else strings.offWord)) }
        }
        // Only when the car has said how fast it is going: a missing speed is "unknown", not "parked".
        if (v.speedMph != null) add("Moving" to (if (v.isDriving) strings.drivingWord else strings.parkedWord))
    }

    fun care(v: VehicleSnapshot, metric: Boolean = WearPresets.metricDistance, strings: WearStrings = WearStringsEn): List<Pair<String, String>> = buildList {
        odometerLabel(v.odometer, metric)?.let { add("Odometer" to it) }
        serviceLine(v, metric, strings)?.let { add("Service" to it) }
        v.licensePlate?.takeIf { it.isNotBlank() }?.let { add("Plate" to it) }
    }

    /**
     * The odometer in the wearer's unit: the car's own string, converted only when it is written in miles and the wearer
     * reads kilometres -- a car that already reports km keeps its figure, and one with no unit is left alone.
     */
    fun odometerLabel(odometer: String?, metric: Boolean): String? {
        val text = odometer?.takeIf { it.isNotBlank() } ?: return null
        if (!metric || !text.contains("mi", ignoreCase = true)) return text
        val miles = parseOdometerMiles(text) ?: return text
        return formatDistanceGrouped(miles, metric = true)
    }

    /** "Due in 2,500 mi" or "Overdue by 300 mi", from the last service, its interval and the odometer (the shared arithmetic). */
    fun serviceLine(v: VehicleSnapshot, metric: Boolean = WearPresets.metricDistance, strings: WearStrings = WearStringsEn): String? {
        val interval = v.serviceIntervalMiles?.takeIf { it > 0 } ?: return null
        val left = serviceDue(parseOdometerMiles(v.odometer), v.lastServiceMiles, interval) ?: return null
        val distance = formatDistanceGrouped(if (left >= 0) left else -left, metric)
        return if (left >= 0) strings.dueInTpl.replace("%1\$s", distance) else strings.overdueByTpl.replace("%1\$s", distance)
    }
}
