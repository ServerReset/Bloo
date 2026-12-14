package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pager page's distance from its resting slot, as a fraction of a page. */
class PageOffsetFractionTest {
    @Test fun `a page at rest is flat`() {
        assertEquals(0f, pageOffsetFraction(currentPage = 3, page = 3, pageOffsetFraction = 0f))
        assertEquals(0f, pageOffsetFraction(currentPage = 3, page = 2, pageOffsetFraction = 0f))
    }

    @Test fun `dragging toward the next page moves it by the drag fraction`() {
        assertEquals(0.25f, pageOffsetFraction(currentPage = 3, page = 3, pageOffsetFraction = 0.25f), 0.001f)
    }

    @Test fun `the fraction wraps at half a page`() {
        // Ties round to even, so exactly half reads +0.5 from below and -0.5 from above: the magnitude is the edge.
        assertEquals(0.5f, pageOffsetFraction(currentPage = 3, page = 3, pageOffsetFraction = 0.5f), 0.001f)
        assertEquals(-0.5f, pageOffsetFraction(currentPage = 3, page = 3, pageOffsetFraction = -0.5f), 0.001f)
    }

    @Test fun `a page three quarters away is a quarter behind`() {
        assertEquals(-0.25f, pageOffsetFraction(currentPage = 3, page = 3, pageOffsetFraction = 0.75f), 0.001f)
    }

    @Test fun `the distance always stays within half a page`() {
        for (page in 0..4) {
            for (offset in listOf(0f, 0.1f, 0.49f, 0.5f, 0.9f)) {
                val f = pageOffsetFraction(currentPage = 3, page = page, pageOffsetFraction = offset)
                assertTrue(f in -0.5f..0.5f, "page $page offset $offset -> $f")
            }
        }
    }
}
