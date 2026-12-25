package com.bloo.uicommon

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Settings' floating bottom row ([searchRowGeometry]) across window widths. */
class SearchRowGeometryTest {
    private val gap = 8.dp
    private val widths = (240..1920).map { it.dp }
    private val tabs = listOf(200.dp, 280.dp, 460.dp)

    @Test
    fun `the row stays on screen, never overlaps and never stretches the pill`() {
        for (w in widths) for (natural in tabs) for (label in listOf(112.dp, 180.dp)) {
            val r = searchRowGeometry(w, natural, gap, label)
            val at = "width $w tab $natural: $r"
            assertTrue(at, r.sideInset >= BlooSize.SearchEdge)
            assertTrue(at, r.pillWidth >= BlooSize.ChromeBar && r.pillWidth <= maxOf(BlooSize.SearchRestMaxWidth, label))
            assertTrue(at, if (r.pillLabelled) r.pillWidth >= label else r.pillWidth == BlooSize.ChromeBar)
            assertTrue(at, r.tabWidth <= natural)
            // In both reading directions the pill takes one end and the tab the other, with the gap between.
            assertTrue(at, r.sideInset * 2 + r.pillWidth + gap + r.tabWidth <= w + 0.01.dp)
        }
    }

    @Test
    fun `a phone keeps the corner to corner row`() {
        for (w in listOf(360.dp, 411.dp)) {
            val r = searchRowGeometry(w, 200.dp, gap, 112.dp)
            assertEquals(BlooSize.SearchEdge, r.sideInset)
            assertEquals(w.value, (r.sideInset * 2 + r.pillWidth + gap + r.tabWidth).value, 0.01f)
        }
    }

    @Test
    fun `where both do not fit the pill becomes a round button and the tab takes the room`() {
        val r = searchRowGeometry(320.dp, 200.dp, gap, 112.dp)
        assertEquals(BlooSize.ChromeBar, r.pillWidth)
        assertEquals(200.dp, r.tabWidth)
    }

    @Test
    fun `a wide window holds a compact centred group`() {
        for (w in listOf(800.dp, 1280.dp, 1920.dp)) {
            val r = searchRowGeometry(w, 220.dp, gap, 112.dp)
            assertEquals(BlooSize.SearchRestMaxWidth, r.pillWidth)
            assertEquals(w.value, (r.sideInset * 2 + r.pillWidth + gap + r.tabWidth).value, 0.01f)
        }
    }

    @Test
    fun `toasts lift above the whole row, in either direction`() {
        for (w in widths) {
            val inset = searchRowGeometry(w, 220.dp, gap, 112.dp).sideInset.value
            // SearchLayer publishes the whole row's rect, which is the same mirrored.
            val c = toastClearance(Rect(inset, 900f, w.value - inset, 956f), w.value, 1000f, 0f, 0f, 16f, 8f)
            assertEquals(0f, c.startInsetPx, 0f)
            assertEquals(0f, c.endInsetPx, 0f)
            assertTrue(c.bottomLiftPx > 0f)
        }
    }
}
