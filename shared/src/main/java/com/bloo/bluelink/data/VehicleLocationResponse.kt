package com.bloo.bluelink.data

import kotlinx.serialization.Serializable

// --- Location -------------------------------------------------------------

/** The rate-limited findMyCar response: [VehicleLocation] plus [head] (compass heading, degrees). */
@Serializable
data class VehicleLocationResponse(
    val coord: Coord? = null,
    val head: Double? = null,
    val speed: Speed? = null,
)

/** Location embedded in the vehicleStatus payload (free, not rate-limited). */
@Serializable
data class VehicleLocation(
    val coord: Coord? = null,
    val time: String? = null,
    val speed: Speed? = null,
)

/** Raw GPS coordinate. */
@Serializable
data class Coord(
    val lat: Double? = null,
    val lon: Double? = null,
)

@Serializable
data class Speed(
    val value: Double? = null,
    val unit: Int? = null,
)

/** UI-facing location result. */
@Serializable
data class GeoLocation(
    val latitude: Double,
    val longitude: Double,
    val speed: Double? = null,
)

/** Great-circle distance to [other], in miles. */
fun GeoLocation.distanceMilesTo(other: GeoLocation): Double {
    val earthRadiusMi = 3958.8
    val lat1 = Math.toRadians(latitude)
    val lat2 = Math.toRadians(other.latitude)
    val dLat = Math.toRadians(other.latitude - latitude)
    val dLon = Math.toRadians(other.longitude - longitude)
    val a = kotlin.math.sin(dLat / 2).let { it * it } +
        kotlin.math.cos(lat1) * kotlin.math.cos(lat2) * kotlin.math.sin(dLon / 2).let { it * it }
    // Clamped: rounding can push a near-antipodal pair a hair past 1, and the square root of the negative remainder is NaN.
    val h = a.coerceIn(0.0, 1.0)
    val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(h), kotlin.math.sqrt(1 - h))
    return earthRadiusMi * c
}

// --- Shared status helpers (used across UI, snapshots, cache, AI) ---------

/** The headline charge/fuel percentage for this car. */
fun VehicleStatus.percentFor(hasBattery: Boolean): Int? =

    if (hasBattery) evStatus?.batteryStatus else fuelLevel

/**
 * Headline range in miles (battery for EVs, else distance-to-empty), unrounded: km cars arrive converted, and truncating
 * showed 263 km as 262. Round only where shown ([formatDistance]) or stored.
 */
fun VehicleStatus.rangeMiFor(hasBattery: Boolean): Double? {
    val batteryRange = evStatus?.drvDistance?.firstOrNull()?.rangeByFuel?.totalAvailableRange?.value
    // No range at all with charge or fuel to spare is a server with nothing to say, not a car that cannot move.
    val has = (percentFor(hasBattery) ?: 0) >= EmptyPercent
    fun real(miles: Double?) = miles?.takeIf { it > 0.0 || !has }
    return (if (hasBattery) real(batteryRange) else null) ?: real(dte?.value)
}

/** Below this much charge or fuel a range of nothing is believable. */
private const val EmptyPercent = 5

/** This reading with [held]'s range where it came without a believable one of its own (see [rangeMiFor]). */
fun VehicleStatus.keepingRangeOf(held: VehicleStatus?, hasBattery: Boolean): VehicleStatus {
    if (held == null || rangeMiFor(hasBattery) != null || held.rangeMiFor(hasBattery) == null) return this
    return copy(dte = held.dte, evStatus = evStatus?.copy(drvDistance = held.evStatus?.drvDistance ?: emptyList()))
}

/** A fix only when both lat and lon are present, so a fresh lat is never paired with a stale lon. */
fun VehicleStatus?.toGeoLocation(): GeoLocation? {
    val c = this?.vehicleLocation?.coord ?: return null
    val lat = c.lat
    val lon = c.lon
    return if (lat != null && lon != null) {
        GeoLocation(lat, lon, this.vehicleLocation.speed?.value)
    } else {
        null
    }
}

/** The charge-limit target for the *currently connected* charger, or null if unplugged. */
fun EvStatus.targetForCurrentPlug(): Int? = when (batteryPlugin) {
    1 -> reservChargeInfos?.level(0) // DC fast
    2 -> reservChargeInfos?.level(1) // AC
    else -> null
}

/** The current plug's limit, else AC's: every car has an AC target, while DC is often only reported when connected. */
fun EvStatus.displayChargeLimit(): Int? = targetForCurrentPlug() ?: reservChargeInfos?.level(1)

/** True when any charger is connected (non-zero [EvStatus.batteryPlugin]); missing means unplugged. */
val EvStatus.isPluggedIn: Boolean get() = (batteryPlugin ?: 0) != 0

/** True when a charger is connected OR the car is actively charging. */
val EvStatus?.isPluggedOrCharging: Boolean
    get() = this != null && (isPluggedIn || batteryCharge == true)

/** The names of the open positions (1 = open) for doors or windows. */
private fun openPositions(fl: Int?, fr: Int?, bl: Int?, br: Int?): List<String> = listOfNotNull(
    if (fl == 1) "front-left" else null,
    if (fr == 1) "front-right" else null,
    if (bl == 1) "rear-left" else null,
    if (br == 1) "rear-right" else null,
)

/** Human-readable list of which doors are currently open (empty if all closed/unknown). */
fun DoorOpen.openLabels(): List<String> = openPositions(frontLeft, frontRight, backLeft, backRight)

/** Human-readable list of which windows are currently open (empty if all closed/unknown). */
fun WindowOpen.openLabels(): List<String> = openPositions(frontLeft, frontRight, backLeft, backRight)

/** "lat, lon" to [decimals] places in Locale.ROOT (the default locale could use decimal commas). */
fun coordString(lat: Double, lon: Double, decimals: Int = 5): String =

    String.format(java.util.Locale.ROOT, "%.${decimals}f, %.${decimals}f", lat, lon)

/** [coordString] for a [GeoLocation]. */
fun GeoLocation.coordString(decimals: Int = 5): String = coordString(latitude, longitude, decimals)

// --- EV trip history (Hyundai/Genesis US evTripDetails) --------------------

/** A {value, unit} pair used throughout the trip-details payload. */
@Serializable
data class TripMeasure(
    val value: Double? = null,
    val unit: Int? = null,
)

/** One drive from evTripDetails (EVs only): energy in Wh, times in seconds, speeds in mph; paths per hyundai_kia_connect_api. */
@Serializable
data class EvTrip(
    val startdate: String? = null,
    val distance: Double? = null,
    val totalused: Double? = null,
    val drivetrain: Double? = null,
    val climate: Double? = null,
    val regen: Double? = null,
    val odometer: TripMeasure? = null,
    val mileagetime: TripMeasure? = null,
    val duration: TripMeasure? = null,
    val avgspeed: TripMeasure? = null,
    val maxspeed: TripMeasure? = null,
) {
    /** Whole minutes driving (truncated). */
    val driveMinutes: Int? get() = mileagetime?.value?.let { (it / 60).toInt() }

    /** Minutes stopped-but-on: total duration minus driving time. */
    val idleMinutes: Int?
        get() {
            val total = duration?.value ?: return null
            val driving = mileagetime?.value ?: return null
            return ((total - driving) / 60).toInt().coerceAtLeast(0)
        }

    /** Energy used in kWh, to one decimal. */
    val usedKwh: Double? get() = totalused?.let { Math.round(it / 100.0) / 10.0 }

    /** Regenerated energy in kWh, to one decimal. */
    val regenKwh: Double? get() = regen?.let { Math.round(it / 100.0) / 10.0 }
}

@Serializable
data class EvTripDetailsResponse(
    val tripdetails: List<EvTrip> = emptyList(),
)
