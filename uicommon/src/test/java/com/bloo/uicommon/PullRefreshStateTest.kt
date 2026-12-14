package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Where the pull-to-refresh disc sits: 1:1 up to the arm point, resisted past it. */
class PullRefreshStateTest {
    @Test fun `the pull is followed one to one up to the arm point`() {
        assertEquals(0f, pullFingerPosition(0f), 0.001f)
        assertEquals(0.5f, pullFingerPosition(0.5f), 0.001f)
        assertEquals(1f, pullFingerPosition(1f), 0.001f)
    }

    @Test fun `a negative pull rests at zero`() {
        assertEquals(0f, pullFingerPosition(-2f), 0.001f)
    }

    @Test fun `past the arm point the disc resists`() {
        // Half as far again is a quarter of the over-pull travel, not half of it.
        assertEquals(1f + 0.35f / 2f, pullFingerPosition(2f), 0.001f)
        assertTrue(pullFingerPosition(2f) < 2f)
    }

    @Test fun `the over-pull approach is bounded`() {
        assertTrue(pullFingerPosition(100f) < 1.35f)
        assertTrue(pullFingerPosition(100f) > pullFingerPosition(2f))
    }

    @Test fun `the position never goes backwards as the pull grows`() {
        var last = pullFingerPosition(0f)
        var pull = 0f
        while (pull < 5f) {
            pull += 0.1f
            val next = pullFingerPosition(pull)
            assertTrue(next >= last, "at $pull: $next < $last")
            last = next
        }
    }
}
