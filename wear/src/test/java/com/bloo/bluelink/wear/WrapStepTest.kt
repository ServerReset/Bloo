package com.bloo.bluelink.wear

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shortest step that moves the wrapping wear pager by a given amount. */
class WrapStepTest {
    private val n = CarPageCount

    @Test fun `a whole turn moves nothing`() {
        assertEquals(0, wrapStep(0))
        assertEquals(0, wrapStep(n))
        assertEquals(0, wrapStep(-n))
    }

    @Test fun `a long step takes the short way round`() {
        assertEquals(-1, wrapStep(n - 1), "one page back is shorter than ${n - 1} forward")
        assertEquals(1, wrapStep(n + 1))
        assertEquals(1, wrapStep(1 - n), "wrapping forward past the end")
    }

    @Test fun `every step lands on the same page, by the shortest way`() {
        for (s in -20..20) {
            val w = wrapStep(s)
            // Same page: it differs from the request by whole turns.
            assertEquals(0, ((s - w) % n + n) % n, "step $s wraps to $w")
            // Shortest: never more than half the pager.
            assertTrue(abs(w) <= n / 2, "step $s is not the short way: $w")
        }
    }
}
