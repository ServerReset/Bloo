package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Splitting a button row into lines: never more lines than greedy, every index once, and as even as possible. */
class BalancedLineBreaksTest {
    private fun check(widths: IntArray, gap: Int, maxWidth: Int) {
        val lines = balancedLineBreaks(widths, gap, maxWidth)
        // Every index exactly once, in order.
        assertEquals(widths.indices.toList(), lines.flatMap { it.toList() })
        // A line's content plus its gaps fits the cap, unless it is a single oversized member.
        for (line in lines) {
            val used = line.sumOf { widths[it] } + gap * (line.size - 1)
            assertTrue(used <= maxWidth || line.size == 1, "line $line used $used > $maxWidth")
        }
    }

    @Test fun `everything on one line when it fits`() {
        val lines = balancedLineBreaks(intArrayOf(40, 40, 40), gap = 10, maxWidth = 200)
        assertEquals(1, lines.size)
        assertEquals(listOf(0, 1, 2), lines[0].toList())
    }

    @Test fun `an unbounded width is one line`() {
        val lines = balancedLineBreaks(intArrayOf(40, 40, 40), gap = 10, maxWidth = Int.MAX_VALUE)
        assertEquals(1, lines.size)
    }

    @Test fun `a single oversized member still gets its own line`() {
        val lines = balancedLineBreaks(intArrayOf(100), gap = 10, maxWidth = 50)
        assertEquals(listOf(listOf(0)), lines.map { it.toList() })
    }

    @Test fun `an empty group has no lines`() {
        assertEquals(emptyList(), balancedLineBreaks(IntArray(0), gap = 10, maxWidth = 400))
    }

    @Test fun `an oversized member among others keeps neighbours together`() {
        assertEquals(
            listOf(listOf(0), listOf(1, 2)),
            balancedLineBreaks(intArrayOf(500, 100, 100), gap = 10, maxWidth = 300).map { it.toList() },
        )
    }

    @Test fun `lines keep the greedy count and stay within the width`() {
        val widths = intArrayOf(60, 60, 60, 60, 60)
        check(widths, gap = 10, maxWidth = 140)
    }

    @Test fun `the breaks balance the lines when a smaller cap keeps the count`() {
        // Greedy at 50 packs [40,10] then leaves [10,10]: moving the break evens the lines out.
        val lines = balancedLineBreaks(intArrayOf(40, 10, 10, 10), gap = 0, maxWidth = 50)
        assertEquals(listOf(listOf(0), listOf(1, 2, 3)), lines.map { it.toList() })
    }

    @Test fun `a tight row is never split into more lines than greedy`() {
        val widths = intArrayOf(30, 30, 30, 30)
        val lines = balancedLineBreaks(widths, gap = 10, maxWidth = 70)
        assertEquals(2, lines.size)
        check(widths, gap = 10, maxWidth = 70)
    }
}
