package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFormTest {
    @Test
    fun closedIsTheFloatingBubbleEverywhere() {
        assertEquals(SearchForm.BUBBLE, searchFormFor(open = false, onSettings = false))
        assertEquals(SearchForm.BUBBLE, searchFormFor(open = false, onSettings = true))
    }

    @Test
    fun openIsTheExpandedBar() {
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = false))
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = true))
    }
}
