package com.bloo.bluelink.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * When the car reported this status (epoch ms), or null. US: ISO instant; Canada `lastStatusDate`, Kia `syncDate.utc`, Europe
 * `Date`: yyyyMMddHHmmss read as UTC (Canada may be hours off, fine for ordering reports from one backend).
 */
fun VehicleStatus.reportedAtMillis(): Long? = parseReportTime(dateTime)

private val compact = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")

internal fun parseReportTime(raw: String?): Long? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return null
    runCatching { return Instant.parse(s).toEpochMilli() }
    runCatching { return OffsetDateTime.parse(s).toInstant().toEpochMilli() }
    runCatching { return LocalDateTime.parse(s).toInstant(ZoneOffset.UTC).toEpochMilli() }
    val digits = s.takeWhile { it.isDigit() }
    if (digits.length >= 14) {
        runCatching { return LocalDateTime.parse(digits.take(14), compact).toInstant(ZoneOffset.UTC).toEpochMilli() }
    }
    return null
}

/**
 * Which reading to show (issue #13): a plain fetch's cached status can be days older than one held, so the held one stays
 * unless the new one is as new. No readable time counts as new; a refresh always wins.
 */
fun newerStatus(held: VehicleStatus?, incoming: VehicleStatus, refresh: Boolean): VehicleStatus {
    if (held == null || refresh) return incoming
    val heldAt = held.reportedAtMillis() ?: return incoming
    val incomingAt = incoming.reportedAtMillis() ?: return incoming
    return if (incomingAt < heldAt) held else incoming
}
