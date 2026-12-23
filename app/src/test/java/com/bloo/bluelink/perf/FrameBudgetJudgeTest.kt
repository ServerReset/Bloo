package com.bloo.bluelink.perf

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The frame governor's decision, with small numbers: when the costly drawing steps aside, when it
 * comes back, and why a second step-aside is for the rest of the run.
 */
class FrameBudgetJudgeTest {
    private fun judge(settleMs: Long = 0) =
        FrameBudgetJudge(budgetMs = 10f, window = 4, overToTrip = 3, settleMs = settleMs, recoverMs = 100, pauseMs = 500f)

    private val over = 20f
    private val fine = 5f

    @Test
    fun `frames right after start are not judged`() {
        val j = judge(settleMs = 100)
        assertFalse(j.onFrame(over, now = 50))
        assertEquals(0, j.overInWindow, "a settling frame must not count")
        assertFalse(j.struggling)
    }

    @Test
    fun `it steps aside only when most of the window is over budget`() {
        val j = judge()
        var tripped = false
        repeat(2) { tripped = j.onFrame(over, now = 1) || tripped }
        tripped = j.onFrame(fine, now = 2) || tripped
        assertFalse(tripped, "two of four is not most")
        assertTrue(j.onFrame(over, now = 3), "three of four trips it")
        assertTrue(j.struggling)
        assertEquals(1, j.stepAsides)
    }

    @Test
    fun `a pause is not an overrun`() {
        val j = judge()
        repeat(4) { j.onFrame(600f, now = 1) }
        assertEquals(0, j.overInWindow, "the first frame after idling reports the whole pause")
        assertFalse(j.struggling)
    }

    @Test
    fun `the window slides`() {
        val j = judge()
        repeat(2) { j.onFrame(over, now = 1) }
        repeat(2) { j.onFrame(fine, now = 2) }
        assertEquals(2, j.overInWindow)
        repeat(2) { j.onFrame(over, now = 3) }
        assertEquals(2, j.overInWindow, "the oldest two overruns aged out as the newest two arrived")
    }

    @Test
    fun `the first step-aside recovers after a calm stretch`() {
        val j = judge()
        repeat(3) { j.onFrame(over, now = 3) }
        assertTrue(j.struggling)
        assertFalse(j.checkRecover(now = 50), "not calm long enough")
        assertTrue(j.checkRecover(now = 200))
        assertFalse(j.struggling)
        assertEquals(0, j.overInWindow, "the window starts over")
    }

    @Test
    fun `a second step-aside is for the rest of the run`() {
        val j = judge()
        repeat(3) { j.onFrame(over, now = 1) }
        assertTrue(j.checkRecover(now = 101))
        repeat(3) { j.onFrame(over, now = 200) }
        assertTrue(j.struggling)
        assertEquals(2, j.stepAsides)
        assertFalse(j.canRecover, "the effects never flicker on and off twice")
        assertFalse(j.checkRecover(now = 10_000))
    }

    @Test
    fun `a restart keeps the verdict`() {
        val j = judge()
        repeat(3) { j.onFrame(over, now = 1) }
        j.restart(now = 500)
        assertTrue(j.struggling, "a new activity does not undo a step-aside")
        assertEquals(0, j.overInWindow)
    }
}
