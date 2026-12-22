package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals

/** The garage pager keeps a neighbour composed, so a car switch lands on a built page instead of composing one. */
class PagerPreloadTest {
    @Test
    fun aNeighbourPageStaysComposed() {
        assertEquals(1, PerfOverrides.pagerBeyond, "a swipe must land on an already-composed neighbour page")
    }
}
