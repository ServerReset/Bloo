package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pushing overlapping on-screen car markers apart, while edge pins stay where the edge put them. */
class SpreadApartTest {
    private fun marker(vin: String, x: Float, y: Float = 0f, offEdge: Boolean = false) = CarMarker(vin, x, y, 1f, offEdge)

    @Test fun `fewer than two markers come back as they are`() {
        val one = listOf(marker("a", 3f))
        assertEquals(one, spreadApart(one, spacing = 40f, rowHeight = 20f))
    }

    @Test fun `markers that do not overlap keep their places`() {
        val apart = listOf(marker("a", 0f), marker("b", 100f))
        assertEquals(listOf(0f, 100f), spreadApart(apart, spacing = 40f, rowHeight = 20f).map { it.x })
    }

    @Test fun `two overlapping markers end up a full spacing apart`() {
        val pushed = spreadApart(listOf(marker("a", 0f), marker("b", 5f)), spacing = 40f, rowHeight = 20f)
        assertEquals(40f, pushed[1].x - pushed[0].x, 0.01f)
    }

    @Test fun `the push is symmetric and never moves y`() {
        val pushed = spreadApart(listOf(marker("a", 0f, y = 5f), marker("b", 10f, y = 5f)), spacing = 40f, rowHeight = 20f)
        assertEquals(-15f, pushed[0].x, 0.01f)
        assertEquals(25f, pushed[1].x, 0.01f)
        assertEquals(5f, pushed[0].y)
        assertEquals(5f, pushed[1].y)
    }

    @Test fun `an edge pin is left where the edge put it`() {
        val pinned = listOf(marker("a", 5f, offEdge = true), marker("b", 0f))
        assertEquals(listOf(5f, 0f), spreadApart(pinned, spacing = 40f, rowHeight = 20f).map { it.x })
    }

    @Test fun `markers a row apart do not interact`() {
        val rows = listOf(marker("a", 0f, y = 0f), marker("b", 5f, y = 30f))
        assertEquals(listOf(0f, 5f), spreadApart(rows, spacing = 40f, rowHeight = 20f).map { it.x })
    }

    @Test fun `a cluster of three settles to within a pixel of the spacing`() {
        val settled = spreadApart(
            listOf(marker("a", 0f), marker("b", 2f), marker("c", 4f)),
            spacing = 40f, rowHeight = 20f,
        )
        val xs = settled.map { it.x }.sorted()
        // Four passes settle the cluster asymptotically: the outer gaps land a fraction of a pixel short.
        assertTrue(xs[1] - xs[0] >= 39.5f, "first gap ${xs[1] - xs[0]}")
        assertTrue(xs[2] - xs[1] >= 39.5f, "second gap ${xs[2] - xs[1]}")
    }
}
