package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FillPairsTest {
    @Test
    fun pairsCoverTheRestTwoAtATimeInOrder() {
        assertEquals(listOf(3..4, 5..6, 7..8), fillPairs(9, 3))
        assertEquals(listOf(0..1, 2..3), fillPairs(4, 0))
    }

    @Test
    fun oddTailIsASingleIndexPair() {
        assertEquals(listOf(2..3, 4..4), fillPairs(5, 2))
        assertEquals(listOf(0..0), fillPairs(1, 0))
    }

    @Test
    fun nothingFillsWhenEagerCoversAll() {
        assertEquals(emptyList(), fillPairs(3, 3))
        assertEquals(emptyList(), fillPairs(3, 9))
        assertEquals(emptyList(), fillPairs(0, 0))
    }

    @Test
    fun negativeFromStartsAtZero() {
        assertEquals(listOf(0..1), fillPairs(2, -5))
    }
}
