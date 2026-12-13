package com.bloo.uicommon

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The pure measure math behind ExpressiveButtonGroup: budget, rounding, press redistribution, label dropping. */
class ExpressiveButtonGroupMathTest {
    @Test fun `a single member reserves nothing and a seam splits its halves`() {
        assertEquals(listOf(0), seamPressReserve(listOf(0), intArrayOf(100)).toList())
        val two = seamPressReserve(listOf(0, 1), intArrayOf(100, 100))
        assertEquals((RestingPressReserve * 100 / 2f).roundToInt(), two[0])
        assertEquals(two[0], two[1])
    }

    @Test fun `rounded widths sum to the budget exactly`() {
        val exact = doubleArrayOf(10.6, 20.6, 30.6)
        val widths = largestRemainderWidths(listOf(0, 1, 2), exact, total = 62)
        assertEquals(62, widths.sum())
        assertEquals(10, widths[0])
        assertEquals(21, widths[1])
        assertEquals(31, widths[2])
    }

    @Test fun `a width a hair under a pixel still floors to that pixel`() {
        assertEquals(10, largestRemainderWidths(listOf(0), doubleArrayOf(9.9999999), total = 10)[0])
    }

    @Test fun `a press moves width between neighbours without changing the line total`() {
        val exact = redistributeForPress(
            memberIdx = listOf(0, 1),
            base = doubleArrayOf(110.0, 110.0),
            basis = intArrayOf(100, 100),
            press = floatArrayOf(1f, 0f),
        )
        assertEquals(220.0, exact.sum(), 1e-9)
        assertTrue(exact[0] > exact[1])
        assertTrue(exact[1] >= 100.0)
    }

    @Test fun `the clamp never lets a line exceed its budget`() {
        val withSlack = doubleArrayOf(120.0, 120.0)
        clampLineToBudget(listOf(0, 1), withSlack, intArrayOf(100, 100), total = 200)
        assertEquals(200.0, withSlack.sum(), 1e-9)

        val noSlack = doubleArrayOf(100.0, 100.0)
        clampLineToBudget(listOf(0, 1), noSlack, intArrayOf(100, 100), total = 50)
        assertEquals(50.0, noSlack.sum(), 1e-9)
    }

    @Test fun `labels all stay when they fit`() {
        val drop = chooseSymbolOnly(listOf(0, 1), intArrayOf(100, 100), compact = { intArrayOf(40, 40) }, room = 250)
        assertFalse(drop[0])
        assertFalse(drop[1])
    }

    @Test fun `the biggest saver drops first and only until it fits`() {
        val drop = chooseSymbolOnly(listOf(0, 1), intArrayOf(100, 100), compact = { intArrayOf(40, 40) }, room = 150)
        assertTrue(drop[0])
        assertFalse(drop[1])
    }

    @Test fun `a member whose symbol saves nothing is never dropped`() {
        val drop = chooseSymbolOnly(listOf(0, 1), intArrayOf(100, 100), compact = { intArrayOf(100, 30) }, room = 180)
        assertEquals(1, drop.count { it })
        assertTrue(drop[1])
    }

    @Test fun `a margin can force a drop even when the labels fit`() {
        // The margin is the room a dropped label needs to come back: with it, one drops at 220 of need in 200.
        val drop = chooseSymbolOnly(listOf(0, 1), intArrayOf(100, 100), compact = { intArrayOf(40, 40) }, room = 200, margin = 20)
        assertEquals(1, drop.count { it })
        assertTrue(drop[0])
    }
}
