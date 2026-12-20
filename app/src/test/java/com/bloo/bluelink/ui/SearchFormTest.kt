package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFormTest {
    @Test
    fun expandedBarIsTheDefaultEverywhere() {
        assertEquals(SearchForm.BAR, searchFormFor(open = false, onSettings = false))
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = false))
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = true))
    }

    @Test
    fun settingsClosedKeepsTheCompactPill() {
        assertEquals(SearchForm.PILL, searchFormFor(open = false, onSettings = true))
    }
}
