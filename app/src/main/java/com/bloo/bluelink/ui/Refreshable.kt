package com.bloo.bluelink.ui

import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.bloo.uicommon.safeTopInsets
import com.bloo.bluelink.data.UiState

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.LocalRefreshIndicator
import com.bloo.uicommon.content
import androidx.compose.foundation.layout.asPaddingValues

/** Wraps content with the pull-to-refresh gesture -- no visual indicator of its own (the app-wide disc draws it);
 * the content rides DOWN with the pull, opening the space the disc drops into. */
@Composable
internal fun Refreshable(
    // Just this field, NOT the whole UiState, which would subscribe every live pager page to every emission.
    refreshing: Boolean,
    onRefresh: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val ptrState = rememberPullToRefreshState()
    val haptics = LocalHaptics.current

    // This page's own lane of the app's indicator, which draws the disc over this page alone (see RefreshIndicatorState).
    val indicator = LocalRefreshIndicator.current
    val laneKey = remember { Any() }
    val lane = remember(indicator) { indicator?.lane(laneKey) }
    DisposableEffect(indicator) { onDispose { indicator?.drop(laneKey) } }
    LaunchedEffect(ptrState, lane) { snapshotFlow { ptrState.distanceFraction }.collect { lane?.pull = it } }
    LaunchedEffect(refreshing, lane) { lane?.refreshing = refreshing }

    val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The page moves down with the pull, and stays down while the refresh runs, so the disc sits in space of its own rather
    // than on top of the car. At the arm point the page has moved by the disc's whole band and a gap; the disc and the lockup
    // beside it drop in over the space it leaves.
    val gap = com.bloo.uicommon.GapGroup
    val discSizePx = with(density) { com.bloo.uicommon.BlooSize.IndicatorSize.toPx() }
    val discRestPx = with(density) { (topInset + com.bloo.uicommon.BlooSize.RestBelowStatusBar).toPx() }
    val topInsetPx = with(density) { topInset.toPx() }
    val gapPx = with(density) { gap.toPx() }
    val pageTravelPx = with(density) { (com.bloo.uicommon.BlooSize.RestBelowStatusBar + com.bloo.uicommon.BlooSize.IndicatorSize).toPx() } +
        gapPx
    // Handed to the page, which makes the room from inside its own scroll (see PagePull).
    val page = remember(ptrState, discSizePx, discRestPx, topInsetPx, pageTravelPx) {
        fun discTop() = -discSizePx + com.bloo.uicommon.pullFingerPosition(ptrState.distanceFraction) * (discSizePx + discRestPx)
        PagePull(
            // The disc grows downward when pulled past the arm point, so the page gives way by that much more.
            push = {
                val pull = ptrState.distanceFraction
                com.bloo.uicommon.pullFingerPosition(pull) * pageTravelPx + com.bloo.uicommon.pullStretch(pull) * com.bloo.uicommon.PullDiscStretch * discSizePx
            },
            lockupTop = ::discTop,
            lockupAlpha = { lockupAlpha(discTop(), topInsetPx, discSizePx, ptrState.distanceFraction) },
        )
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            haptics?.diceRoll()
            // Synchronously, before the caller's async refresh flag flips: holds the disc at rest
            // instead of letting it slide back up and re-drop. See PullRefreshState.requested.
            lane?.requested = true
            onRefresh()
        },
        state = ptrState,
        modifier = Modifier.fillMaxSize().onGloballyPositioned {
            val middle = it.positionInWindow().x + it.size.width / 2f
            if (lane != null && lane.centre != middle) lane.centre = middle
        },
        // No per-page indicator: the one app-wide disc is drawn by PullRefreshIndicatorHost.
        indicator = {},
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalPagePull provides page) { content() }
    }
}

/**
 * The brand lockup's alpha: revealed by the pull, but only once its band (the disc's own drop-in band) has
 * cleared the status bar, so the logo and wordmark are never drawn under the system chrome.
 */
internal fun lockupAlpha(bandTopPx: Float, topInsetPx: Float, bandSizePx: Float, pullFraction: Float): Float {
    val clearance = ((bandTopPx - topInsetPx) / bandSizePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return (pullFraction * 1.6f).coerceIn(0f, 1f) * clearance
}
