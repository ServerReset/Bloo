package com.bloo.bluelink.work

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

/** When a scheduled command's alarm is due: the next occurrence of its minute, today or tomorrow. */
class ScheduledCommandTimeTest {
    private val now = LocalDateTime.of(2026, 12, 17, 8, 30)

    private fun at(daysAhead: Long, hour: Int, minute: Int) =
        now.toLocalDate().plusDays(daysAhead).atTime(hour, minute)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun `a time later today is today`() {
        assertEquals(at(0, 9, 15), ScheduledCommands.nextEpochMillis(9 * 60 + 15, now))
    }

    @Test fun `a time already passed is tomorrow`() {
        assertEquals(at(1, 8, 0), ScheduledCommands.nextEpochMillis(8 * 60, now))
    }

    @Test fun `the exact minute counts as passed, so it arms once`() {
        assertEquals(at(1, 8, 30), ScheduledCommands.nextEpochMillis(8 * 60 + 30, now))
    }

    @Test fun `the last minute of the day is still today's`() {
        assertEquals(at(0, 23, 59), ScheduledCommands.nextEpochMillis(23 * 60 + 59, now))
    }
}
