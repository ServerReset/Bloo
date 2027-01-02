package com.bloo.uicommon


import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.fillMaxSize
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.runtime.Stable
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay

/** One page's pull and refresh, and the disc that shows it: over the middle of that page, wherever it lies in the window. */
@Stable
public class RefreshLane : PullRefreshState() {
    /** This page's own refresh is in flight. */
    var refreshing by mutableStateOf(false)

    /** The middle of the page across the window, in px. Null until the page has been placed, and an unplaced page shows no disc. */
    var centre by mutableStateOf<Float?>(null)

    /** For something that covers the window (the open map): the disc is over the window's middle. */
    var wholeWindow by mutableStateOf(false)
}

/**
 * Every pull-to-refresh disc, drawn in one overlay at the app root so it floats over everything. Each page that can be pulled has its
 * own lane: with two cars side by side, only the one pulled shows a disc and makes room for it.
 */
public class RefreshIndicatorState {
    private val byKey = mutableStateMapOf<Any, RefreshLane>()
    internal val lanes: List<RefreshLane> get() = byKey.values.toList()

    fun lane(key: Any): RefreshLane = byKey.getOrPut(key) { RefreshLane() }

    fun drop(key: Any) { byKey.remove(key) }
}

/** The one app-wide [RefreshIndicatorState]. Null only if no host is mounted (a preview). */
public val LocalRefreshIndicator =
    staticCompositionLocalOf<RefreshIndicatorState?> { null }


/** How far below the status bar's lower edge the indicator rests. */

/** Draws each lane's disc (see [RefreshIndicatorState]). */
@Composable
public fun PullRefreshIndicatorHost(state: RefreshIndicatorState, hazeState: HazeState?, modifier: Modifier = Modifier) {
    val windowWidth = LocalWindowInfo.current.containerSize.width
    // Where this host's own middle is in the window: a lane's disc is offset from there, not from the window's middle, which differs
    // whenever something (a camera inset, a side pane) leaves the host off centre.
    var hostMiddle by remember { mutableFloatStateOf(windowWidth / 2f) }
    Box(
        Modifier.fillMaxSize().onGloballyPositioned { hostMiddle = it.positionInWindow().x + it.size.width / 2f },
    ) {
        state.lanes.forEach { lane ->
            // A page kept ready beside the one shown, or slid off the screen, has no say here.
            val centre = if (lane.wholeWindow) windowWidth / 2f else lane.centre
            if (centre == null || centre < 0f || centre > windowWidth) return@forEach
            key(lane) {
                LaneDisc(
                    lane, hazeState,
                    Modifier.absoluteOffset {
                        val at = if (lane.wholeWindow) windowWidth / 2f else lane.centre ?: hostMiddle
                        IntOffset((at - hostMiddle).roundToInt(), 0)
                    }.then(modifier),
                )
            }
        }
    }
}

/**
 * One lane's disc: the shared pull-to-refresh disc, in the phone's liquid glass. What the phone adds to the shared motion is the haptic
 * tick at the arm point, and the hand-off from a release's own request to the real refreshing flag.
 */
@Composable
private fun LaneDisc(state: RefreshLane, hazeState: HazeState?, modifier: Modifier) {
    // Held once the pull is released into a refresh (either the real flag or the synchronous request).
    val active = state.refreshing || state.requested
    // The real flag takes over from the synchronous request...
    LaunchedEffect(state.refreshing) { if (state.refreshing) state.requested = false }
    // ...and if a caller's refresh never sets one at all, don't hold the disc forever.
    LaunchedEffect(state.requested) {
        if (state.requested) {
            delay(com.bloo.uicommon.MotionRefreshHold)
            if (!state.refreshing) state.requested = false
        }
    }
    // A light tick the moment the pull crosses the point where releasing arms a refresh, and again if you ease back under it and pull again.
    val haptics = LocalHaptics.current
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { state.pull }.collect { p ->
            val nowArmed = p >= 1f
            if (nowArmed && !armed) haptics?.tick()
            armed = nowArmed
        }
    }
    val density = LocalDensity.current
    // Rests well clear of the status bar's glass, in the middle of the content it refreshes.
    val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
    val restPx = with(density) { (topInset + BlooSize.RestBelowStatusBar).toPx() }
    PullRefreshDisc(
        pull = state.pull,
        active = active,
        restPx = restPx,
        size = BlooSize.IndicatorSize,
        modifier = modifier,
    ) { discModifier, content ->
        GlassSurface(
            shape = PillShape,
            modifier = discModifier,
            hazeState = hazeState,
            content = content,
        )
    }
}
