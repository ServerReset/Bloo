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
    fun status(v: VehicleSnapshot, metric: Boolean = com.bloo.bluelink.wear.WearPresets.metricDistance): List<Pair<String, String>> = buildList {
        if (v.hasBattery) v.percent?.let { add("Battery" to "$it%") }
        v.rangeLabel(metric)?.let { add("Range" to it) }
        doorLockLabel(v.locked)?.let { add("Doors" to it) }
        v.climateOn?.let { add("Climate" to (if (it) "On" else "Off")) }
        if (v.hasBattery) {
            v.charging?.let { add("Charging" to (if (it) "Yes" else "No")) }
            v.chargeLimitPct?.let { add("Charge limit" to "$it%") }
        } else {
            v.engineOn?.let { add("Engine" to (if (it) "Running" else "Off")) }
        }
        // Only when the car has said how fast it is going: a missing speed is "unknown", not "parked".
        if (v.speedMph != null) add("Moving" to (if (v.isDriving) "Driving" else "Parked"))
    }

    fun care(v: VehicleSnapshot, metric: Boolean = WearPresets.metricDistance): List<Pair<String, String>> = buildList {
        odometerLabel(v.odometer, metric)?.let { add("Odometer" to it) }
        serviceLine(v)?.let { add("Service" to it) }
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
    fun serviceLine(v: VehicleSnapshot, metric: Boolean = WearPresets.metricDistance): String? {
        val interval = v.serviceIntervalMiles?.takeIf { it > 0 } ?: return null
        val left = serviceDue(parseOdometerMiles(v.odometer), v.lastServiceMiles, interval) ?: return null
        return serviceCountdown(left) { formatDistanceGrouped(it, metric) }
    }
}
