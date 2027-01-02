package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Settings' column is read live from the pager's position, so the bottom row rides with it through a swipe. */
class SettingsTrackTest {
    // Two cars and Settings (real pages 0, 1, 2), two columns, the window's first column the current page.
    private fun columnAt(position: Float) = settingsColumnAt(position, firstPage = 0, perPage = 2) { it % 3 == 2 }

    @Test fun atRestItIsTheColumnItSitsIn() {
        assertEquals(1f, columnAt(1f))
        assertEquals(0f, columnAt(2f))
    }

    @Test fun midSwipeItIsPartWayAndPartShown() {
        val column = columnAt(0.5f)!!
        assertEquals(1.5f, column, 0.001f)
        assertEquals(0.5f, columnShown(column, 2), 0.001f)
    }

    @Test fun offScreenItIsNowhere() = assertNull(columnAt(0f))

    @Test fun theShownShareIsClampedToTheWindow() {
        assertEquals(0f, columnShown(2f, 2))
        assertEquals(1f, columnShown(1f, 2))
        assertEquals(0.25f, columnShown(-0.75f, 2), 0.001f)
    }
}
