package com.bloo.uicommon

/** Pure functions of (Vehicle, status, and the few resolved facts they read). */

import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.data.rangeMiFor
import java.util.Locale

fun summaryPrompt(
    v: Vehicle, status: VehicleStatus?, hasBattery: Boolean, hasFuel: Boolean, drivingLabel: String?, place: String?,
): String = "${v.name} vehicle status:\n" + carText(v, status, hasBattery, hasFuel, drivingLabel, place)

    fun carText(
        v: Vehicle, status: VehicleStatus?, hasBattery: Boolean, hasFuel: Boolean, drivingLabel: String?, place: String?,
    ): String {
        val parts = mutableListOf<String>()
        parts += "Vehicle: ${v.name} (${v.model})."
        if (status == null) {
            parts += "No live status has been fetched yet for this car."
            return parts.joinToString(" ")
        }
        // Priority 1 - doors.
        status.doorLock?.let { parts += "The doors are ${if (it) "locked" else "unlocked"}." }
        // Priority 2 - charging + time to full (EV/PHEV only).
        if (hasBattery) {
            if (status.evStatus?.batteryCharge == true) {
                val mins = status.evStatus?.minutesToFull
                parts += if (mins != null) {
                    "It is charging, with about ${fmtTimeToFull(mins)} until fully charged."
                } else {
                    "It is charging."
                }
            } else {
                parts += "It is not charging."
            }
        }
        // Priority 3 - driving / parked.
        drivingLabel?.let { parts += "The car is ${it.lowercase(Locale.US)}." }
        status.engine?.let { parts += "The engine is ${if (it) "on" else "off"}." }
        // Remaining status, most useful first.
        if (hasBattery) status.evStatus?.batteryStatus?.let { parts += "The drive battery is at $it%." }
        if (hasFuel) status.fuelLevel?.let { parts += "Fuel is at $it%." }
        status.rangeMiFor(hasBattery)?.let { parts += "Estimated driving range is ${kotlin.math.round(it).toInt()} miles." }
        status.airCtrlOn?.let { parts += "Climate is ${if (it) "on" else "off"}." }
        status.battery?.level?.let { parts += "The 12V starter battery is at $it%." }
        v.odometer?.trim()?.takeIf { it.isNotBlank() }?.let { parts += "The odometer reads $it miles." }
        place?.let { parts += "Last known location: $it." }
        // Warnings.
        if (status.tirePressureLamp?.hasWarning == true) parts += "There is a tire pressure warning."
        if (status.washerFluidStatus == true) parts += "The washer fluid is low."
        if (status.breakOilStatus == true) parts += "The brake fluid needs attention."
        if (status.smartKeyBatteryWarning == true) parts += "The key fob battery is low."
        return parts.joinToString(" ")
    }

    fun fmtTimeToFull(minutes: Int): String {
        if (minutes < 60) return minuteWords(minutes)
        val h = minutes / 60
        val m = minutes % 60
        val hStr = if (h == 1) "1 hour" else "$h hours"
        return if (m == 0) hStr else "$hStr ${minuteWords(m)}"
    }

    /** "1 minute", "2 minutes": a count never prints a bare plural. */
    private fun minuteWords(n: Int) = if (n == 1) "1 minute" else "$n minutes"
