package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FillPairsTest {
    @Test
    fun pairsCoverTheRestTwoAtATimeInOrder() {
        assertEquals(listOf(3..3, 4..4, 5..5, 6..6, 7..7, 8..8), fillSingles(9, 3))
        assertEquals(listOf(0..0, 1..1, 2..2, 3..3), fillSingles(4, 0))
    }

    @Test
    fun oddTailIsASingleIndexPair() {
        assertEquals(listOf(2..2, 3..3, 4..4), fillSingles(5, 2))
        assertEquals(listOf(0..0), fillSingles(1, 0))
    }

    @Test
    fun nothingFillsWhenEagerCoversAll() {
        assertEquals(emptyList(), fillSingles(3, 3))
        assertEquals(emptyList(), fillSingles(3, 9))
        assertEquals(emptyList(), fillSingles(0, 0))
    }

    @Test
    fun negativeFromStartsAtZero() {
        assertEquals(listOf(0..0, 1..1), fillSingles(2, -5))
    }
}
