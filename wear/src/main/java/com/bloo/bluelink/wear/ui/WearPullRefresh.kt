package com.bloo.bluelink.wear

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.PullRefreshDisc
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape

/**
 * The watch's one-way scroll and pull to refresh. The pager takes every downward drag, so swiping down never goes back
 * a page; on the face at rest it is a pull, and release past [thresholdPx] refreshes, else the face springs back.
 */
@Stable
internal class WearPullRefresh(
    private val scope: CoroutineScope,
    private val thresholdPx: Float,
    /** True when the face is the page on screen and is at rest, so a downward drag is the face's pull. */
    private val canPull: () -> Boolean,
    /** The pull has just passed the refresh point. */
    private val onArmed: () -> Unit = {},
    /** True under reduced motion: the stretch goes back at once. */
    private val calm: () -> Boolean = { false },
    private val onRefresh: () -> Unit,
) {
    /** How far the face has been pulled, in pixels, before resistance. Read in draw and layer code, so a pull redraws without recomposing. */
    var pulledPx by mutableFloatStateOf(0f)
        private set

    private var release: Job? = null

    /** How far the pull has got, as a share of the threshold (1 is the refresh). */
    fun progress(): Float = pulledPx / thresholdPx

    /** True while the face is the page on screen and at rest: the only place a pull refreshes and shows the refresh indicator. */
    fun onFace(): Boolean = canPull()

    /** Springs any stretch back to rest; a new drag or refresh cancels it. */
    private fun settleBack() {
        if (pulledPx <= 0f) return
        release?.cancel()
        if (calm()) {
            pulledPx = 0f
            return
        }
        release = scope.launch {
            animate(pulledPx, 0f, initialVelocity = 0f, animationSpec = spring(dampingRatio = com.bloo.uicommon.WobbleDamping, stiffness = Spring.StiffnessMedium)) { value, _ ->
                pulledPx = value
            }
        }
    }

    /** Moves the stretch under the finger to [next], saying so once as it passes the refresh point. */
    private fun pullTo(next: Float) {
        release?.cancel()
        if (pulledPx < thresholdPx && next >= thresholdPx) onArmed()
        pulledPx = next
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source != NestedScrollSource.UserInput) return Offset.Zero
            // Off the face at rest (a section, or a page mid-swipe) no pull can happen: a stretch left from before springs back, so a
            // page never sits stretched, and the drag goes to the pager and the list as it would anyway.
            if (!canPull()) {
                settleBack()
                return Offset.Zero
            }
            // On the face at rest: nothing pulled and not pulling down is the pager's own scroll (upward).
            if (pulledPx <= 0f && available.y <= 0f) return Offset.Zero
            val next = (pulledPx + available.y).coerceAtLeast(0f)
            val used = next - pulledPx
            pullTo(next)
            return Offset(0f, used)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            // Only the face at rest stretches: a drag the list or pager could not take on a section, or on a page mid-swipe, is theirs
            // alone, so it never builds a stretch that the page then drags along.
            if (source != NestedScrollSource.UserInput || !canPull()) return Offset.Zero
            // Whatever a page's content can't take becomes the stretch, so the pager never goes back a page; an upward
            // drag takes a stretch back first. [available] is already what is left after the pager: subtracting what it
            // consumed as well turned every swipe up into a pull, which stretched the face and left the pager stuck part-way.
            val left = available.y
            if (left > 0f) {
                pullTo(pulledPx + left)
                return Offset(0f, left)
            }
            if (left < 0f && pulledPx > 0f) {
                val back = minOf(-left, pulledPx)
                release?.cancel()
                pulledPx -= back
                return Offset(0f, -back)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            // A downward fling is never the pager's: it is the stretch's, or nothing.
            val pulling = pulledPx > 0f
            if (pulling && onFace() && pulledPx >= thresholdPx) onRefresh()
            settleBack()
            return if (pulling || available.y > 0f) Velocity(available.x, 0f) else Velocity.Zero
        }
    }
}

/**
 * The watch's pull-to-refresh indicator ([PullRefreshDisc]), face only. Its own composable, so a drag doesn't recompose the page.
 */
@Composable
internal fun BoxScope.WearPullDisc(pull: WearPullRefresh, refreshing: Boolean, backdrop: HazeState) {
    val density = LocalDensity.current
    val restPx = with(density) { com.bloo.uicommon.BlooSize.DiscRestDp.toPx() }
    Box(
        Modifier.align(Alignment.TopCenter).graphicsLayer { alpha = if (pull.onFace()) 1f else 0f },
    ) {
        PullRefreshDisc(pull = pull.progress(), active = refreshing, restPx = restPx, size = com.bloo.uicommon.BlooSize.DiscDp) { discModifier, content ->
            WearGlassDisc(discModifier, content, backdrop)
        }
    }
}

/** The disc's size, and where it rests below the top of the display, clear of the time. */

/** The watch's disc: a translucent glass pane with a light rim, since the watch has no blur to draw with. */
@Composable
private fun WearGlassDisc(modifier: Modifier, content: @Composable () -> Unit, backdrop: HazeState) {
    Box(
        modifier
            .clip(CircleShape)
            .wearBlur(backdrop)
            .background(Color.White.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.DiscFill))
            .border(com.bloo.uicommon.BlooSize.HairlineStroke, Color.White.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.DiscRim), CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}
