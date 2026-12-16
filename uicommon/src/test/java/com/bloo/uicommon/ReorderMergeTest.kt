package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals

/** Reordering what is on screen put back into the full order: hidden items keep their slots, and nothing is ever placed twice. */
class ReorderMergeTest {
    @Test fun `a full reorder fills the visible slots in its new order`() {
        // d moves to the front: the visible slots are a, b, d -- c (hidden) keeps its own slot.
        assertEquals(
            listOf("d", "a", "c", "b"),
            mergeShownOrder(full = listOf("a", "b", "c", "d"), shown = listOf("a", "b", "d"), reordered = listOf("d", "a", "b")),
        )
    }

    @Test fun `a subset reorder never places an item twice`() {
        // The old merge put c at a's slot and then kept c at its own: [c, b, c]. The rest of the visible items
        // follow in their old order instead.
        assertEquals(listOf("c", "a", "b"), mergeShownOrder(listOf("a", "b", "c"), listOf("a", "b", "c"), listOf("c")))
    }

    @Test fun `items not on screen are never touched`() {
        assertEquals(listOf("x", "a"), mergeShownOrder(listOf("x", "a"), listOf("a"), listOf("a")))
    }
}
