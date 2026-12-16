package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** Where a just-removed row is drawn while it fades out: in its old place, never in front of a survivor it followed. */
class DisplayedItemsTest {
    @Test fun `with nothing leaving the list is returned as it is`() {
        val items = listOf("a", "b")
        assertSame(items, mergeLeavingItems(items, listOf("a", "b")))
    }

    @Test fun `a leaving item stays where it was`() {
        assertEquals(listOf("a", "b", "c"), mergeLeavingItems(listOf("a", "c"), listOf("a", "b", "c")))
    }

    @Test fun `a leaving item at either end stays at that end`() {
        assertEquals(listOf("a", "b"), mergeLeavingItems(listOf("b"), listOf("a", "b")))
        assertEquals(listOf("a", "b"), mergeLeavingItems(listOf("a"), listOf("a", "b")))
    }

    @Test fun `two leaving items keep their order around the survivor between them`() {
        // The second leaver used to be inserted in front of the survivor it followed (a-c-b instead of a-b-c),
        // which drew its row jumping over one that had not moved.
        assertEquals(listOf("a", "b", "c"), mergeLeavingItems(listOf("b"), listOf("a", "b", "c")))
    }
}
