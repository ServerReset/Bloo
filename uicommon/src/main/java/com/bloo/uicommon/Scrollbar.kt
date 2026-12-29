package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/*
 * The app's one scrollbar, for what floats: dialogs, sheets, lists in a card, onboarding and sign-in. The pages themselves have none. A
 * slim accent pill on a faint track down the end edge, clear of the rounded corners, that shows while the content moves (and
 * briefly on arrival, so a page that continues says so), and can be taken hold of and dragged. It draws over the viewport and costs
 * nothing in layout; put it BEFORE verticalScroll in the chain, or on a lazy list's own modifier.
 */

/** Where a scrollable is: how far it has gone and how much there is, in pixels. */
private class Extent(val scrolled: Float, val viewport: Float, val content: Float)

/** A scrollbar for a [ScrollState]. [insets] keep the track clear of bars drawn over the viewport. */
@Composable
fun Modifier.blooScrollbar(state: ScrollState, insets: PaddingValues = PaddingValues(0.dp)): Modifier =
    scrollbar(state, insets) { viewport ->
        if (state.maxValue <= 0 || state.maxValue == Int.MAX_VALUE) null else Extent(state.value.toFloat(), viewport, viewport + state.maxValue)
    }

/** A scrollbar for a lazy list, whose length is estimated from the rows on screen. */
@Composable
fun Modifier.blooScrollbar(state: LazyListState, insets: PaddingValues = PaddingValues(0.dp)): Modifier =
    scrollbar(state, insets) { viewport ->
        val info = state.layoutInfo
        val rows = info.visibleItemsInfo
        if (rows.isEmpty() || (!state.canScrollForward && !state.canScrollBackward)) {
            null
        } else {
            val row = (rows.sumOf { it.size } + info.mainAxisItemSpacing * rows.size).toFloat() / rows.size
            val content = (row * info.totalItemsCount + info.beforeContentPadding + info.afterContentPadding).coerceAtLeast(viewport + 1f)
            val scrolled = state.firstVisibleItemIndex * row + state.firstVisibleItemScrollOffset
            // The ends are exact whatever the estimate says.
            val at = when {
                !state.canScrollBackward -> 0f
                !state.canScrollForward -> content - viewport
                else -> scrolled.coerceIn(0f, content - viewport)
            }
            Extent(at, viewport, content)
        }
    }

@Composable
private fun Modifier.scrollbar(state: ScrollableState, insets: PaddingValues, extent: (viewport: Float) -> Extent?): Modifier {
    val thumbColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurface
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    var dragging by remember(state) { mutableStateOf(false) }
    val alpha = remember(state) { Animatable(0f) }
    val scrolling = state.isScrollInProgress
    // Swells under the finger, on the app's own springs.
    val grip = androidx.compose.animation.core.animateFloatAsState(if (dragging) 1f else 0f, BlooMotion.current.emphasise(), label = "scrollbarGrip")
    val motion = BlooMotion.current
    LaunchedEffect(state, scrolling, dragging) {
        if (scrolling || dragging) {
            alpha.animateTo(1f, motion.appear())
        } else {
            // On arrival this is the only thing that runs: shown once, then away.
            alpha.animateTo(1f, motion.appear())
            delay(ScrollbarLingerMs)
            alpha.animateTo(0f, motion.follow(MotionPace.Slow))
        }
    }

    /** The track's top and length, and the thumb's top and height, within a viewport [height] tall. */
    fun thumb(height: Float, top: Float, bottom: Float, minThumb: Float): FloatArray? {
        val e = extent(height) ?: return null
        val track = height - top - bottom
        if (track <= 0f) return null
        val length = (track * e.viewport / e.content).coerceIn(minOf(minThumb, track), track)
        val travel = e.content - e.viewport
        val y = top + (track - length) * (e.scrolled / travel).coerceIn(0f, 1f)
        return floatArrayOf(track, y, length, travel)
    }

    return this
        .drawWithContent {
            drawContent()
            val a = alpha.value
            if (a <= 0.01f) return@drawWithContent
            val top = (insets.calculateTopPadding() + ScrollbarEndInset).toPx()
            val bottom = (insets.calculateBottomPadding() + ScrollbarEndInset).toPx()
            val t = thumb(size.height, top, bottom, ScrollbarMinThumb.toPx()) ?: return@drawWithContent
            val rest = ScrollbarWidth.toPx()
            val width = (rest + (ScrollbarHeldWidth.toPx() - rest) * grip.value).coerceAtLeast(rest)
            // Both are centred on one line, so the pill swells evenly about its track.
            val middle = ScrollbarGap.toPx() + rest / 2f
            val x = if (rtl) middle else size.width - middle
            drawRoundRect(trackColor.copy(alpha = 0.10f * a), Offset(x - rest / 2f, top), Size(rest, t[0]), CornerRadius(rest / 2f))
            drawRoundRect(thumbColor.copy(alpha = (0.75f + 0.25f * grip.value.coerceIn(0f, 1f)) * a), Offset(x - width / 2f, t[1]), Size(width, t[2]), CornerRadius(width / 2f))
        }
        .pointerInput(state, insets, rtl) {
            awaitEachGesture {
                // First look, so the thumb wins over the content under it, but only while it is on screen to be grabbed.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (alpha.value < 0.2f) return@awaitEachGesture
                val reach = ScrollbarTouchWidth.toPx()
                val onEdge = if (rtl) down.position.x <= reach else down.position.x >= size.width - reach
                if (!onEdge) return@awaitEachGesture
                val top = (insets.calculateTopPadding() + ScrollbarEndInset).toPx()
                val bottom = (insets.calculateBottomPadding() + ScrollbarEndInset).toPx()
                val start = thumb(size.height.toFloat(), top, bottom, ScrollbarMinThumb.toPx()) ?: return@awaitEachGesture
                val slack = ScrollbarTouchWidth.toPx() / 2f
                if (down.position.y < start[1] - slack || down.position.y > start[1] + start[2] + slack) return@awaitEachGesture
                down.consume()
                dragging = true
                try {
                    while (true) {
                        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dy = change.positionChange().y
                        change.consume()
                        val now = thumb(size.height.toFloat(), top, bottom, ScrollbarMinThumb.toPx()) ?: break
                        val run = now[0] - now[2]
                        if (dy != 0f && run > 0f) state.dispatchRawDelta(dy * now[3] / run)
                    }
                } finally {
                    dragging = false
                }
            }
        }
}

private const val ScrollbarLingerMs = 1_200L
private val ScrollbarWidth: Dp = 3.dp
private val ScrollbarHeldWidth: Dp = 8.dp
private val ScrollbarGap: Dp = 5.dp
/** Keeps the track out of the rounded corners of what it runs down. */
private val ScrollbarEndInset: Dp = BlooShape.CardCorner
private val ScrollbarMinThumb: Dp = 48.dp
private val ScrollbarTouchWidth: Dp = 28.dp
