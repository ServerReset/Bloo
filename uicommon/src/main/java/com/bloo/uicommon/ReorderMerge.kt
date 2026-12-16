package com.bloo.uicommon

/**
 * Puts a re-ranked subset back into the full order. Only the items in [shown] move; every other slot in [full] (hidden, pinned, or
 * otherwise left out of the list on screen) keeps its place, so reordering what is visible never drops what is not.
 *
 * [reordered] is the new order of the visible items, and may be a subset of [shown].
 */
fun <T> mergeShownOrder(full: List<T>, shown: Collection<T>, reordered: List<T>): List<T> {
    val shownSet = shown.toSet()
    val wanted = reordered.filter { it in shownSet }.distinct()
    val wantedSet = wanted.toSet()
    // The visible slots in their new order, then anything visible the caller left out in its old order -- so a
    // subset reorder is still a permutation: the old merge could place one item twice (at a's slot and its own).
    val order = ArrayDeque(wanted + full.filter { it in shownSet && it !in wantedSet })
    return full.map { item ->
        if (item in shownSet && order.isNotEmpty()) order.removeFirst() else item
    }
}
