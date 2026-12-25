package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a page at the side builds: only the pebbles that start within its first screenful. */
class PebbleFillTest {
    private fun reached(heights: List<Int?>, estimate: Int, limit: Int) =
        heights.indices.filter { pebbleInReach(it, heights::get, estimate, limit) }

    @Test fun onlyWhatStartsInTheViewportIsInReach() {
        assertEquals(listOf(0, 1, 2), reached(List(6) { 300 }, estimate = 100, limit = 800))
    }

    @Test fun unmeasuredPebblesCountAsTheEstimate() {
        assertEquals(listOf(0, 1, 2, 3, 4), reached(List(8) { null }, estimate = 200, limit = 800))
    }

    @Test fun beforeThePageIsMeasuredOnlyTheFirstIsInReach() {
        assertEquals(listOf(0), reached(List(4) { null }, estimate = 200, limit = 0))
    }

    @Test fun heightsAreKeptPerCar() {
        PebbleHeights.record("fill-a", "info", 400)
        PebbleHeights.record("fill-b", "info", 250)
        PebbleHeights.record("fill-b", "info", 0)
        assertEquals(400, PebbleHeights.of("fill-a", "info"))
        assertEquals(250, PebbleHeights.of("fill-b", "info"))
        assertNull(PebbleHeights.of("fill-c", "info"))
    }
}
