package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals

/** Grouping edge-pinned cars into shared pills: list order decides, and only a standing leader can adopt. */
class PillLeadersTest {
    private fun marker(vin: String, x: Float, y: Float = 0f, offEdge: Boolean) = CarMarker(vin, x, y, 1f, offEdge)

    @Test fun `on-screen cars stand alone`() {
        val leaders = pillLeaders(listOf(marker("a", 0f, offEdge = false), marker("b", 5f, offEdge = false)), radiusPx = 100f)
        assertEquals(listOf(0, 1), leaders.toList())
    }

    @Test fun `a nearby edge pin joins the earlier one`() {
        val leaders = pillLeaders(listOf(marker("a", 0f, offEdge = true), marker("b", 10f, offEdge = true)), radiusPx = 40f)
        assertEquals(listOf(0, 0), leaders.toList())
    }

    @Test fun `a distant edge pin keeps its own pill`() {
        val leaders = pillLeaders(listOf(marker("a", 0f, offEdge = true), marker("b", 50f, offEdge = true)), radiusPx = 40f)
        assertEquals(listOf(0, 1), leaders.toList())
    }

    @Test fun `a joined pin cannot adopt -- a chain collapses to the first leader`() {
        // 1 is near 0, 2 is near 1 but not near 0: 2 gets its own pill, not 1's.
        val leaders = pillLeaders(
            listOf(marker("a", 0f, offEdge = true), marker("b", 30f, offEdge = true), marker("c", 60f, offEdge = true)),
            radiusPx = 40f,
        )
        assertEquals(listOf(0, 0, 2), leaders.toList())
    }

    @Test fun `an on-screen car is never a leader`() {
        val leaders = pillLeaders(listOf(marker("a", 0f, offEdge = false), marker("b", 5f, offEdge = true)), radiusPx = 40f)
        assertEquals(listOf(0, 1), leaders.toList())
    }

    @Test fun `exactly at the radius does not join`() {
        val leaders = pillLeaders(listOf(marker("a", 0f, offEdge = true), marker("b", 10f, offEdge = true)), radiusPx = 10f)
        assertEquals(listOf(0, 1), leaders.toList())
    }

    @Test fun `the radius is a circle, not a box`() {
        val diagonal = pillLeaders(
            listOf(marker("a", 0f, offEdge = true), marker("b", 8f, y = 8f, offEdge = true)),
            radiusPx = 10f,
        )
        assertEquals(listOf(0, 1), diagonal.toList()) // hypot(8,8) ~ 11.3 > 10
    }
}
