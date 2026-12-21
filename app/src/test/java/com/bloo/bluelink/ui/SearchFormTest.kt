package com.bloo.bluelink.ui

import com.bloo.uicommon.SearchDock
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchFormTest {
    @Test
    fun closedFormFollowsTheDock() {
        assertEquals(SearchForm.BUBBLE, searchFormFor(open = false, onSettings = false, dock = SearchDock.LEFT))
        assertEquals(SearchForm.BUBBLE, searchFormFor(open = false, onSettings = false, dock = SearchDock.RIGHT))
        assertEquals(SearchForm.PILL, searchFormFor(open = false, onSettings = false, dock = SearchDock.CENTER))
        assertEquals(SearchForm.PILL, searchFormFor(open = false, onSettings = true, dock = SearchDock.LEFT))
        assertEquals(SearchForm.PILL, searchFormFor(open = false, onSettings = true, dock = SearchDock.RIGHT))
        assertEquals(SearchForm.PILL, searchFormFor(open = false, onSettings = true, dock = SearchDock.CENTER))
    }

    @Test
    fun openIsTheExpandedBar() {
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = false, dock = SearchDock.LEFT))
        assertEquals(SearchForm.BAR, searchFormFor(open = true, onSettings = true, dock = SearchDock.CENTER))
    }
}
