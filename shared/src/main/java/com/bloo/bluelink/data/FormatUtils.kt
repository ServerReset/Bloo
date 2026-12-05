package com.bloo.bluelink.data

import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * A resolved reverse-geocode result in two lengths:
 *  - [full] -- "123 Main St, San Jose".
 *  - [compact] -- "123 Main St, 95112" (street + ZIP), short enough for narrow pills.
 */
data class GeocodedPlace(val full: String, val compact: String)

/** "123 Main St, San Jose" from a reverse-geocode result (house number + street + locality).
 *  Falls back to "Springfield, IL" without street detail, then to the raw first address line. */
fun formatPlaceName(a: android.location.Address): GeocodedPlace? {
    val street = listOfNotNull(
        a.subThoroughfare?.takeIf { it.isNotBlank() },
        a.thoroughfare?.takeIf { it.isNotBlank() },
    ).joinToString(" ").takeIf { it.isNotBlank() }
    val locality = a.locality ?: a.subAdminArea
    val parts = if (street != null) listOfNotNull(street, locality) else listOfNotNull(locality, a.adminArea)
    val full = parts.distinct().joinToString(", ").ifBlank { a.getAddressLine(0) } ?: return null
    // Street + ZIP when both exist; otherwise `full`.
    val zip = a.postalCode?.takeIf { it.isNotBlank() }
    val compact = if (street != null && zip != null) "$street, $zip" else full
    return GeocodedPlace(full, compact)
}

/** "45 min", "1h 55m", and on the hour "2h" rather than "2h 0m". */
fun fmtMinutes(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h ${min % 60}m"
}

/** °C -> whole-degree °F (rounded), the [ambientF] input for smart-climate calculations. */
fun ambientFahrenheit(tempC: Double): Int = cToF(tempC).roundToInt()

/** The Fahrenheit range every supported car's climate target can be set to. */
val CLIMATE_TEMP_RANGE_F = 62..82

/** The cabin temperature a person is comfortable at: the middle of the band smart climate holds without a change. */
const val COMFORT_F = 70

/** Which way smart climate moves the cabin for an outside temperature: heat it, cool it, or hold it at [COMFORT_F]. */
enum class SmartClimateMode { HEAT, HOLD, COOL }

/** Below this (feels-like °F) the car heats; above [COOL_ABOVE_F] it cools; between them it holds the comfortable temperature. */
private const val HEAT_BELOW_F = 64
private const val COOL_ABOVE_F = 75

fun smartClimateMode(ambientF: Int): SmartClimateMode = when {
    ambientF < HEAT_BELOW_F -> SmartClimateMode.HEAT
    ambientF > COOL_ABOVE_F -> SmartClimateMode.COOL
    else -> SmartClimateMode.HOLD
}

/**
 * The cabin target for a feels-like outside temperature, clamped into [CLIMATE_TEMP_RANGE_F]: [COMFORT_F] in the comfortable
 * band, warmer the colder it is, cooler the hotter (a parked car gains heat fast from the sun).
 */
fun smartClimateTargetF(ambientF: Int): Int {
    val target = when {
        ambientF >= 96 -> 64.0
        ambientF > COOL_ABOVE_F -> COMFORT_F - (ambientF - COOL_ABOVE_F) * 6.0 / 21
        ambientF >= HEAT_BELOW_F -> COMFORT_F.toDouble()
        ambientF > 40 -> COMFORT_F + (HEAT_BELOW_F - ambientF) * 8.0 / 24
        else -> 78 + (40 - ambientF).coerceAtMost(20) * 0.2
    }
    return target.roundToInt().coerceIn(CLIMATE_TEMP_RANGE_F)
}

/** Whether [smartClimateTargetF] cools for [ambientF] (above the comfortable band), as opposed to heating or holding. */
fun smartClimateIsCooling(ambientF: Int): Boolean = smartClimateMode(ambientF) == SmartClimateMode.COOL

/** What smart climate says it will do for [ambientF], in the person's unit: "Cool to 69°", "Heat to 75°" or "Hold at 70°". */
fun smartClimateLabel(ambientF: Int, fahrenheit: Boolean): String =
    smartClimateLabelFor(smartClimateMode(ambientF), smartClimateTargetF(ambientF), fahrenheit)

/** The same words for a plan already made: [mode] and the [targetF] it sends. */
fun smartClimateLabelFor(mode: SmartClimateMode, targetF: Int, fahrenheit: Boolean): String = when (mode) {
    SmartClimateMode.HEAT -> "Heat to "
    SmartClimateMode.COOL -> "Cool to "
    SmartClimateMode.HOLD -> "Hold at "
} + degLabel(targetF.toString(), fahrenheit)

/** The compact smart-climate hint the watch shows under its row: "Cool to 62° · 88° outside". */
fun smartClimateHint(ambientF: Int, fahrenheit: Boolean): String =
    smartClimateHintFor(smartClimateMode(ambientF), smartClimateTargetF(ambientF), ambientF, fahrenheit)

/** [smartClimateHint] for a plan already made: its [mode], the [targetF] it sends, and the outside [ambientF]. */
fun smartClimateHintFor(mode: SmartClimateMode, targetF: Int, ambientF: Int, fahrenheit: Boolean): String =
    smartClimateLabelFor(mode, targetF, fahrenheit) + " · " + degLabel(ambientF.toString(), fahrenheit) + " outside"

/** Just the temperature a saved climate preset sets, as "79°" (the unit is established by context). */
fun climatePresetTemp(req: ClimateRequest, fahrenheit: Boolean): String = "${degValue(req.tempF.toDouble(), fahrenheit)}°"

/** A compact "79° · Defrost · Heat" summary of what a saved climate preset will set; the phone and the watch word it alike. */
fun climatePresetDetail(req: ClimateRequest, fahrenheit: Boolean): String {
    // Bare "°" rather than degLabel's "°F"/"°C": the unit is established by context.
    val parts = mutableListOf(climatePresetTemp(req, fahrenheit))
    if (req.defrost) parts += "Defrost"
    val seats = listOf(req.seatFrontLeft, req.seatFrontRight, req.seatRearLeft, req.seatRearRight)
    if (seats.any { it.isHeat }) parts += "Heat"
    if (seats.any { it.isCool }) parts += "Cool"
    if (req.steeringWheelHeat.isOn) parts += "Wheel"
    return parts.joinToString(" · ")
}

/** Minutes for a remote-start climate run, sent as one command; default is [DEFAULT_CLIMATE_DURATION_MIN]. */
val CLIMATE_DURATION_RANGE: IntRange = 1..20

/** Valid range for a car's AC/DC charge-limit percentage sliders. */
val CHARGE_LIMIT_RANGE = 50..100

/** How long a cached status is trusted before it's treated as stale. */
val STALE_STATUS_MS = 15L * 60 * 1000L

/** How long an available update is snoozed after "Remind me" / "Not now". */
val UPDATE_SNOOZE_MS = 3L * 24 * 60 * 60 * 1000L

/**
 * Whether [stamp] is within [windowMs] before [now], for "skip if recent" throttles. A future stamp (after a clock
 * correction) is not within, so it can't suppress work forever. Half-open.
 */
fun withinWindow(now: Long, stamp: Long, windowMs: Long): Boolean =

    (now - stamp) in 0 until windowMs

/** The climate request used when nothing else is configured: just "turn it on". */
const val DEFAULT_CLIMATE_TEMP_F = 72

const val DEFAULT_CLIMATE_DURATION_MIN = 10

/** Charge-limit targets used until a car's real targets load: 80% AC, 90% DC. Both are sent together. */
const val DEFAULT_AC_CHARGE_LIMIT_PCT = 80

const val DEFAULT_DC_CHARGE_LIMIT_PCT = 90

/**
 * The plug kind the car reports in [EvStatus.batteryPlugin]: 1 = DC fast, 2 = AC. This field says DC or AC only.
 * It carries no Level 1 (120 V) vs Level 2 (240 V) distinction, so an AC plug is never labelled with a level number.
 * Anything else (unplugged, unreported) is null, so no label is shown rather than a wrong one.
 */
enum class PlugKind(val short: String, val long: String) { DC("DC", "DC fast"), AC("AC", "AC") }

fun plugKind(plugin: Int?): PlugKind? = when (plugin) {
    1 -> PlugKind.DC
    2 -> PlugKind.AC
    else -> null
}

/** Charger-plug label for [EvStatus.batteryPlugin], the one wording the phone's status rows share. */
fun chargerLabel(plugin: Int?): String? = plugKind(plugin)?.long

// Per-thread (SimpleDateFormat is costly and not thread-safe); not java.time, whose strict parsing rejects the feed's shapes.
private val tripOutWithWeekday = ThreadLocal.withInitial {
    java.text.SimpleDateFormat("EEE MMM d · h:mm a", java.util.Locale.US)
}

private val tripOutNoWeekday = ThreadLocal.withInitial {
    java.text.SimpleDateFormat("MMM d · h:mm a", java.util.Locale.US)
}

private val tripParsers = ThreadLocal.withInitial {
    arrayOf(
        java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US),
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US),
    )
}

/** "2026-06-01 18:22:31.0" / "2026-06-01T18:22:31" -> "Mon Jun 1 · 6:22 PM" (falls back to trimmed raw text).
 *  The feed uses both 'T' and space separators. */
fun tripDate(raw: String?, includeWeekday: Boolean = true): String {
    if (raw.isNullOrBlank()) return "Trip"
    // Drop any fractional seconds - the feed's precision varies (".0" vs ".000000").
    val trimmed = raw.substringBefore('.').trim()
    val outFormat = if (includeWeekday) tripOutWithWeekday.get()!! else tripOutNoWeekday.get()!!
    for (parser in tripParsers.get()!!) {
        val parsed = runCatching { parser.parse(trimmed) }.getOrNull()
        if (parsed != null) return outFormat.format(parsed)
    }
    // Unexpected shape: truncate and swap 'T' for a space.
    return trimmed.take(16).replace('T', ' ')
}

/** Mask an email for diagnostics: "j***@gmail.com". */
fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    // No '@' (-1) or no local part (0): fully redacted.
    if (at <= 0) return "***"
    return "${email.first()}***${email.substring(at)}"
}

/** Current GMT offset in whole hours (DST included), sent as a header by the brand API clients. */
fun gmtOffsetHours(): String {
    val offsetMs = TimeZone.getDefault().getOffset(System.currentTimeMillis())
    return (offsetMs / 3_600_000).toString()
}

/** "just now" / "x min ago" / "x hr ago" for a wall-clock timestamp in ms. */
fun relativeLabel(ms: Long?): String {
    // No timestamp recorded yet: blank rather than a nonsensical duration.
    if (ms == null || ms <= 0) return ""
    val d = System.currentTimeMillis() - ms
    return when {
        d < 60_000 -> "just now"
        d < 3_600_000 -> "${d / 60_000} min ago"
        d < 86_400_000 -> "${d / 3_600_000} hr ago"
        else -> "${d / 86_400_000} day${if (d / 86_400_000 != 1L) "s" else ""} ago"
    }
}

/**
 * A climate setpoint (the API reports it as a °F string) rendered in the user's
 * chosen unit. Non-numeric values pass through with a bare degree sign.
 */
fun degLabel(valueF: String, fahrenheit: Boolean, sourceUnit: Int? = null): String {
    // Non-numeric values ("LO") keep a bare degree sign, except the API's "OFF", shown as "Off".
    val raw = valueF.toDoubleOrNull()
        ?: return if (valueF.equals("OFF", ignoreCase = true)) "Off" else "$valueF°"

    // [sourceUnit] is the API's unit code for THIS value (0 = Celsius, 1 = Fahrenheit); reading it
    // stops a Celsius car being converted as °F. Null or unrecognised codes assume °F.
    val sourceIsCelsius = sourceUnit == 0
    val valueIsAlreadyTarget = sourceIsCelsius != fahrenheit

    // Only Celsius shown as Celsius keeps its fraction: Canada's setpoints are in half degrees.
    if (valueIsAlreadyTarget) {
        if (fahrenheit) return "${raw.roundToInt()}°F"
        return "${trimTrailingZero(raw)}°C"
    }
    val converted = if (fahrenheit) cToF(raw) else fToC(raw)
    return "${converted.roundToInt()}°${if (fahrenheit) "F" else "C"}"
}

/** "22.5" stays "22.5"; "22.0" becomes "22". */
private fun trimTrailingZero(v: Double): String =

    if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()

/** A °F reading as a rounded whole number in the user's unit (some regions send fractional °F). */
fun degValue(valueF: Double, fahrenheit: Boolean): Int =

    if (fahrenheit) valueF.roundToInt() else fToC(valueF).roundToInt()

/** Whether temperatures render in Fahrenheit; imperial unless the unit system is "metric". */
fun useFahrenheit(unitSystem: String?): Boolean = (unitSystem ?: "imperial") != "metric"

/**
 * Temperature unit with its own override. [tempUnit] is "f", "c", or anything else (normally
 * "auto") to follow the main Units setting.
 */
fun resolveFahrenheit(unitSystem: String?, tempUnit: String?): Boolean = when (tempUnit) {
    "f" -> true
    "c" -> false
    else -> useFahrenheit(unitSystem)
}

/** Distance (mileage, range, trips, speed) unit with its own override: "km", "mi", or follow Units. */
fun resolveMetricDistance(unitSystem: String?, distanceUnit: String?): Boolean = when (distanceUnit) {
    "km" -> true
    "mi" -> false
    else -> (unitSystem ?: "imperial") == "metric"
}
