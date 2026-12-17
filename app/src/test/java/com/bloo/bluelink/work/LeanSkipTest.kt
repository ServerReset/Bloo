package com.bloo.bluelink.work

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When lean mode may skip a periodic run -- and when a moved clock must not mute it. */
class LeanSkipTest {
    private val base = 30 * 60_000L

    @Test fun `not lean never skips`() {
        assertFalse(shouldSkipRun(scale = 1, lastMs = 1_000_000, nowMs = 1_000_001, baseIntervalMs = base))
    }

    @Test fun `lean skips a run sooner than the stretched interval`() {
        val last = 1_000_000L
        assertTrue(
            shouldSkipRun(scale = 2, lastMs = last, nowMs = last + 10 * 60_000L, baseIntervalMs = base),
            "10 min after a run, with a 60 min stretched interval",
        )
        assertFalse(shouldSkipRun(scale = 2, lastMs = last, nowMs = last + 70 * 60_000L, baseIntervalMs = base))
    }

    @Test fun `a clock that moved back does not mute alerts`() {
        val last = 1_000_000_000L
        // A restored backup (or a manual change) can leave a timestamp in the future; the old
        // subtraction then skipped every run until the wall clock caught up.
        assertFalse(shouldSkipRun(scale = 2, lastMs = last, nowMs = last - 60 * 60_000L, baseIntervalMs = base))
    }

    @Test fun `a first run is never skipped`() {
        assertFalse(shouldSkipRun(scale = 3, lastMs = 0, nowMs = 5, baseIntervalMs = base))
    }
}
