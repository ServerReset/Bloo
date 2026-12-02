package com.bloo.bluelink.perf

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FrameBudgetJudgeTest {
    /** Feeds [n] frames of [ms] each, one 60 Hz tick apart from [from]; returns the time after the last and how many tripped. */
    private fun FrameBudgetJudge.feed(n: Int, ms: Float, from: Long): Pair<Long, Int> {
        var t = from
        var trips = 0
        repeat(n) {
            if (onFrame(ms, t)) trips++
            t += 17
        }
        return t to trips
    }

    private fun started() = FrameBudgetJudge().also { it.restart(0L) }

    @Test fun framesOnTime_neverStepAside() {
        val j = started()
        j.feed(1_000, 9f, 6_000L)
        assertFalse(j.struggling)
    }

    @Test fun mostFramesOverSixtyHz_stepAsideOnce() {
        val j = started()
        val (_, trips) = j.feed(48, 25f, 6_000L)
        assertTrue(j.struggling)
        assertEquals(1, trips)
        assertEquals(1, j.stepAsides)
    }

    @Test fun aFewSlowFrames_doNotCount() {
        val j = started()
        var t = 6_000L
        // One slow frame in every three: a third of the window, under the half that trips it.
        repeat(300) { i -> j.onFrame(if (i % 3 == 0) 30f else 8f, t); t += 17 }
        assertFalse(j.struggling)
    }

    @Test fun theFirstSecondsAfterStart_areNotJudged() {
        val j = started()
        j.feed(200, 40f, 0L) // all inside the 5 s settle
        assertFalse(j.struggling)
    }

    @Test fun pauses_areNotOverruns() {
        val j = started()
        j.feed(100, 2_000f, 6_000L)
        assertFalse(j.struggling)
    }

    @Test fun recoversOnlyAfterTwentyCalmSeconds() {
        val j = started()
        val (t, _) = j.feed(48, 25f, 6_000L)
        assertTrue(j.struggling)
        assertFalse(j.checkRecover(t + 10_000L))
        assertTrue(j.struggling)
        assertTrue(j.checkRecover(t + 20_000L))
        assertFalse(j.struggling)
    }

    @Test fun aSecondStepAside_lastsTheRun() {
        val j = started()
        var (t, _) = j.feed(48, 25f, 6_000L)
        assertTrue(j.checkRecover(t + 20_000L))
        t += 20_000L
        t = j.feed(48, 25f, t).first
        assertTrue(j.struggling)
        assertEquals(2, j.stepAsides)
        assertFalse(j.canRecover)
        assertFalse(j.checkRecover(t + 600_000L))
        assertTrue(j.struggling)
    }

    @Test fun aNewActivity_keepsTheVerdictButSettlesAgain() {
        val j = started()
        val (t, _) = j.feed(48, 25f, 6_000L)
        j.restart(t)
        assertTrue(j.struggling)
        // Slow frames right after the restart are inside the new settle period and change nothing.
        assertEquals(0, j.feed(100, 25f, t).second)
    }
}
