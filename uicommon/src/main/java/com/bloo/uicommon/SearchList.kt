package com.bloo.uicommon

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.SearchUsage

/** The scrolling list the pills float in: each pill is its own item, so they move, enter and leave one at a time. */
@Composable
fun SearchPillList(
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(vertical = GapSection),
    content: LazyListScope.() -> Unit,
) {
    // Every pill in the list reports its presses to the usage store, so the app learns what the person opens (see pillItem).
    val context = androidx.compose.ui.platform.LocalContext.current
    val usage = remember(context) { SearchUsage(context) }
    androidx.compose.runtime.CompositionLocalProvider(LocalSearchUsage provides usage) {
        LazyColumn(
            modifier = modifier.blooScrollbar(listState, contentPadding),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(GapRow),
            contentPadding = contentPadding,
            content = content,
        )
    }
}

/** The on-device usage store for the search list on screen; null outside a list, where nothing is recorded. */
val LocalSearchUsage = androidx.compose.runtime.compositionLocalOf<SearchUsage?> { null }

/**
 * Counts a press on a pill, under the pill's own key (its "cmd:", "set:" or "piece:" key). It only observes the press, in the
 * Initial pass, and never consumes it, so the pill still gets its tap. A press that turns into a scroll is not counted.
 */
@Composable
private fun Modifier.recordPress(key: String): Modifier {
    val usage = LocalSearchUsage.current ?: return this
    return pointerInput(key, usage) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (waitForUpOrCancellation(PointerEventPass.Initial) != null) usage.record(key)
        }
    }
}

/**
 * One item of the pill list: it eases into place when the list changes, and bends as it nears an edge with more list past it
 * (flattening, narrowing and fading), so a pill leaves and arrives instead of being cut off by the edge.
 */
fun LazyListScope.pillItem(key: Any, listState: LazyListState, content: @Composable () -> Unit) {
    item(key = key) {
        val motion = BlooMotion.current
        val eased = if (motion.still) Modifier.animateItem(motion.appear(), null, motion.vanish())
        else Modifier.animateItem(motion.appear(), motion.follow(threshold = IntOffset.VisibilityThreshold), motion.vanish())
        Box(eased.pillEdgeFocus(listState, key).recordPress(key.toString())) { content() }
    }
}

/** How much a pill has dimmed by the time it reaches the list's edge. */
private const val EdgeDim = 0.7f

private fun Modifier.pillEdgeFocus(state: LazyListState, key: Any): Modifier = graphicsLayer {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return@graphicsLayer
    val zone = BlooSize.MicroGap64.toPx()
    val top = (item.offset - info.viewportStartOffset).toFloat()
    val bottom = top + item.size
    val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val intoTop = if (state.canScrollBackward) ((zone - bottom) / zone).coerceIn(0f, 1f) else 0f
    val intoBottom = if (state.canScrollForward) ((top - (viewport - zone)) / zone).coerceIn(0f, 1f) else 0f
    val t = maxOf(intoTop, intoBottom)
    alpha = 1f - EdgeDim * t
    scaleX = 1f - 0.08f * t
    scaleY = 1f - 0.2f * t
    transformOrigin = TransformOrigin(0.5f, if (intoTop >= intoBottom) 0f else 1f)
}