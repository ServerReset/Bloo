package com.bloo.bluelink.data

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * When the car itself reported this status, in epoch millis, or null when the backend gave no time it can be read from. Each
 * backend writes it its own way: US Hyundai/Genesis an ISO instant, Canada `lastStatusDate` and Kia US `syncDate.utc` as
 * yyyyMMddHHmmss, Europe `Date` as yyyyMMddHHmmss with a fraction. The compact forms carry no zone and are read as UTC, which is
 * right for Kia and Europe and at worst a few hours off for Canada -- fine for the one use, telling an older report from a newer
 * one from the same backend.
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
 * Which of two readings of the same car to show (GitHub issue #13). A plain fetch answers with the server's cached status, which
 * can be days older than a reading the app already holds from a refresh, and showing it would put old data on screen. So the
 * held reading stays unless the incoming one is at least as new. A reading without a readable time is taken as new, and a
 * refresh (the car asked directly) always wins.
 */
fun newerStatus(held: VehicleStatus?, incoming: VehicleStatus, refresh: Boolean): VehicleStatus {
    if (held == null || refresh) return incoming
    val heldAt = held.reportedAtMillis() ?: return incoming
    val incomingAt = incoming.reportedAtMillis() ?: return incoming
    return if (incomingAt < heldAt) held else incoming
}
