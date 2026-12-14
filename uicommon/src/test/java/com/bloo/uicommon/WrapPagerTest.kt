package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The wrap arithmetic behind the infinite car pager: page to item, snapping, and the virtual range. */
class WrapPagerTest {
    @Test fun `pages map onto the real items and wrap both ways`() {
        assertEquals(listOf(0, 1, 2, 0, 1, 2), (0..5).map { wrapRealIndex(it, 3) })
        assertEquals(2, wrapRealIndex(-1, 3))
        assertEquals(1, wrapRealIndex(-2, 3))
        assertEquals(2, wrapRealIndex(-4, 3))
    }

    @Test fun `zero or one item is always the first page`() {
        assertEquals(0, wrapRealIndex(7, 0))
        assertEquals(0, wrapRealIndex(-7, 1))
    }

    @Test fun `snapping lands on a page showing the target`() {
        for (target in 0..2) {
            val page = wrapPageToward(currentPage = 1500, pageCount = 3000, realCount = 3, target = target)
            assertEquals(target, wrapRealIndex(page, 3))
        }
    }

    @Test fun `snapping moves by the shortest delta, not a full cycle`() {
        // Page 1500 shows item 0; item 2 is two pages forward, never a whole virtual cycle.
        assertEquals(1502, wrapPageToward(currentPage = 1500, pageCount = 3000, realCount = 3, target = 2))
        // From item 2 back to item 0 is two pages back.
        assertEquals(1500, wrapPageToward(currentPage = 1502, pageCount = 3000, realCount = 3, target = 0))
    }

    @Test fun `snapping never leaves the virtual range`() {
        val page = wrapPageToward(currentPage = 0, pageCount = 3000, realCount = 3, target = 2)
        assertTrue(page in 0..2999)
        val last = wrapPageToward(currentPage = 2999, pageCount = 3000, realCount = 3, target = 3)
        assertTrue(last in 0..2999)
    }

    @Test fun `snapping is a no-op with nothing to wrap`() {
        assertEquals(42, wrapPageToward(currentPage = 42, pageCount = 100, realCount = 1, target = 0))
    }

    @Test fun `already on the target returns the current page`() {
        // Page 5 is real 2 (realCount 3); asking for real 2 must not jump anywhere.
        assertEquals(5, wrapPageToward(5, 10, 3, 2))
    }

    @Test fun `a delta past the virtual end clamps instead of wrapping`() {
        // Page 9 is real 0; target 1 is +1, clamped to pageCount-1.
        assertEquals(9, wrapPageToward(9, 10, 3, 1))
    }

    @Test fun `the target clamps to the real range`() {
        assertEquals(5, wrapPageToward(5, 8, 2, 99))
        assertEquals(5, wrapPageToward(4, 8, 2, 99))
    }

    @Test fun `the result always stays in range and maps to the target`() {
        for (realCount in intArrayOf(1, 2, 3, 5)) {
            val pageCount = realCount * 1000
            for (currentPage in intArrayOf(0, pageCount / 2, pageCount / 2 - 1, pageCount - 1)) {
                for (target in intArrayOf(0, realCount - 1, realCount, -1)) {
                    val p = wrapPageToward(currentPage, pageCount, realCount, target)
                    assertTrue(p in 0..pageCount - 1, "page $p out of range")
                    if (realCount > 1) {
                        assertEquals(
                            target.coerceIn(0, realCount - 1),
                            wrapRealIndex(p, realCount),
                            "page $p for target $target (from $currentPage) maps wrong",
                        )
                    }
                }
            }
        }
    }

    @Test fun `a wrapping pager gets a long range, a single item just one page`() {
        assertEquals(3000, virtualPageCount(3))
        assertEquals(1, virtualPageCount(1))
        assertEquals(1, virtualPageCount(0))
    }

    @Test fun `the pager opens in the middle of the range on the requested item`() {
        assertEquals(1500 + 1, startingVirtualPage(realCount = 3, initialRealIndex = 1))
        assertEquals(1500 + 2, startingVirtualPage(realCount = 3, initialRealIndex = 5))
        assertEquals(0, startingVirtualPage(realCount = 1, initialRealIndex = 0))
    }
}
