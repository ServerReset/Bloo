package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [wrapIndex]: past either end of the car list, indices continue from the other end (the pager
 * rule the map bar strip follows). Callers guarantee a positive size — the bar returns early on
 * an empty fleet, and its slide paths re-check before wrapping.
 */
class WrapIndexTest {

    @Test fun wrapsPastBothEnds() {
        assertEquals(0, wrapIndex(0, 3))
        assertEquals(2, wrapIndex(2, 3))
        assertEquals(0, wrapIndex(3, 3))
        assertEquals(1, wrapIndex(7, 3))
        assertEquals(2, wrapIndex(-1, 3))
        assertEquals(2, wrapIndex(-4, 3))
        assertEquals(0, wrapIndex(-3, 3))
    }

    @Test fun aSingleCarStaysAtZero() {
        assertEquals(0, wrapIndex(0, 1))
        assertEquals(0, wrapIndex(5, 1))
        assertEquals(0, wrapIndex(-5, 1))
    }

    @Test fun deltasWrapForDirectionChoice() {
        // slideTo reads wrapIndex(target - from, n): 0 forward, n/2 the turn-around point.
        assertEquals(0, wrapIndex(0, 4))
        assertEquals(1, wrapIndex(1, 4))
        assertEquals(3, wrapIndex(-1, 4))
        assertEquals(2, wrapIndex(2, 4))
        assertEquals(2, wrapIndex(-2, 4))
    }
}
