package com.bloo.bluelink.data

/** The glance text for a car, shared by the widget, the watch and its tile so they never drift apart. */

/** The one value a glance should show: charge/fuel %, else the lock state, else null -- a caller may know something better to show. */
fun VehicleSnapshot.bigValueOrNull(): String? =
    percent?.let { "$it%" } ?: locked?.let { if (it) "Locked" else "Unlocked" }

/** [bigValueOrNull], with a dash when the car has said nothing. */
fun VehicleSnapshot.bigValue(): String = bigValueOrNull() ?: "-"

/** The car's range in the person's unit ("263 km" or "163 mi"), or null when it reports none. */
fun VehicleSnapshot.rangeLabel(metric: Boolean): String? = (rangeMiExact ?: rangeMi?.toDouble())?.let { formatDistance(it, metric) }

/** Lock state, charging and range, whichever are reported, or null when none (so the line can be left out). */
fun VehicleSnapshot.stateLine(metric: Boolean = false, withLock: Boolean = true): String? = listOfNotNull(
    locked?.let { if (it) "Locked" else "Unlocked" }.takeIf { withLock && percent != null },
    if (charging == true) "Charging" else null,
    chargeLeftLabel()?.let { "$it left" },
    rangeLabel(metric),
).joinToString(" · ").ifBlank { null }

/** "1h 55m" while the car charges and reports time left; null otherwise. */
fun VehicleSnapshot.chargeLeftLabel(): String? =
    chargeMinutes?.takeIf { charging == true && it > 0 }?.let { fmtMinutes(it) }

/** [stateLine], never blank: "Parked" when the car reports nothing (for a surface with a fixed slot). */
fun VehicleSnapshot.stateLineOrParked(metric: Boolean = false, withLock: Boolean = true): String = stateLine(metric, withLock) ?: "Parked"

/** How old this car's last fresh reading is before a glance should doubt it: half an hour. */
private const val STALE_GLANCE_MS = 30L * 60_000L

/** [relativeLabel] for this car's last reading, or null when it has never had one. */
fun VehicleSnapshot.updatedLabel(): String? = relativeLabel(fetchedAt).takeIf { it.isNotBlank() }

/** "12 min ago" when the last reading is [isStale], else null. */
fun VehicleSnapshot.staleLabel(now: Long = System.currentTimeMillis()): String? = if (isStale(now)) updatedLabel() else null

/** What the car is doing, in a few words (the watch face's centre, the tile): running or parked, locked or not, the climate on. */
fun VehicleSnapshot.carStateLine(): String = listOfNotNull(
    // A car on charge is parked, and charging is the news: the watch said "Parked" under a blue charging ring.
    if (charging == true) CHARGING_WORD else engineLabel(engineOn),
    doorLockLabel(locked),
    if (climateOn == true) climateLabel(true) else null,
).joinToString(" · ")

/** Whether the last reading is old enough to doubt: over half an hour. */
fun VehicleSnapshot.isStale(now: Long = System.currentTimeMillis()): Boolean =
    fetchedAt > 0L && now - fetchedAt > STALE_GLANCE_MS
