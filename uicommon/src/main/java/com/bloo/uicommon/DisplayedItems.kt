package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** How long an item that has just left the list stays drawn, so its row can shrink and fade before it goes. */
private const val LeaveMs = 500L

/**
 * [items] with every item of [displayed] that has left put back where it was -- right after the items still
 * here that preceded it -- so a row can shrink and fade out in place. Pure, so the placement is testable.
 */
internal fun <T> mergeLeavingItems(items: List<T>, displayed: List<T>): List<T> {
    if (displayed.none { it !in items }) return items
    val merged = mutableListOf<T>()
    displayed.forEach { s ->
        if (s in items) {
            merged.add(s)
        } else {
            // It goes right after the still-here items that were before it -- counting those already placed,
            // so a second leaver cannot jump in front of a survivor (which it did).
            val before = displayed.takeWhile { it != s }.count { it in items }
            var pos = 0
            var seen = 0
            while (pos < merged.size && seen < before) {
                if (merged[pos] in items) seen++
                pos++
            }
            merged.add(pos, s)
        }
    }
    return merged
}

/**
 * The items to draw for a list whose [items] may drop some: an item that has just left stays in place for [LeaveMs], so its row can
 * shrink and fade out where it was instead of its gap closing in one frame. [resetKey] (a car's VIN, say) starts the list afresh.
 */
@Composable
fun <T> rememberDisplayedItems(items: List<T>, resetKey: Any): List<T> {
    var displayed by remember(resetKey) { mutableStateOf(items) }
    LaunchedEffect(items) {
        val merged = mergeLeavingItems(items, displayed)
        if (merged === items) {
            displayed = items
        } else {
            displayed = merged
            delay(LeaveMs)
            displayed = items
        }
    }
    return displayed
}
