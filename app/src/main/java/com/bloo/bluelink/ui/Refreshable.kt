package com.bloo.bluelink.ui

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
import androidx.compose.ui.graphics.graphicsLayer
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.LocalRefreshIndicator
import com.bloo.uicommon.content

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

    // Publish the pull distance so GarageScreen's floating chrome tracks the pull live. The pull
    // draws nothing itself; the app's ONE indicator (PullRefreshIndicatorHost, mounted at the root)
    // draws it.
    val pullFractionState = LocalPullFraction.current
    // The one app-wide indicator: this page feeds it and draws nothing of its own.
    val indicator = LocalRefreshIndicator.current
    LaunchedEffect(ptrState) {
        snapshotFlow { ptrState.distanceFraction }.collect {
            pullFractionState.value = it
            indicator?.pull = it
        }
    }
    // One stable key per Refreshable instance, so this page's own in-flight flag contributes to the
    // app-wide OR without clearing a DIFFERENT page's (neighbour car pages stay composed).
    val indicatorKey = remember { Any() }
    LaunchedEffect(refreshing, indicator) { indicator?.setRefreshing(indicatorKey, refreshing) }
    DisposableEffect(indicator, indicatorKey) {
        onDispose { indicator?.setRefreshing(indicatorKey, false) }
    }

    val travelPx = with(androidx.compose.ui.platform.LocalDensity.current) { com.bloo.uicommon.BlooSize.IndicatorSize.toPx() }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            haptics?.diceRoll()
            // Synchronously, before the caller's async refresh flag flips: holds the disc at rest
            // instead of letting it slide back up and re-drop. See RefreshIndicatorState.requested.
            indicator?.requested = true
            onRefresh()
        },
        state = ptrState,
        modifier = Modifier.fillMaxSize().graphicsLayer { translationY = ptrState.distanceFraction.coerceIn(0f, 1.25f) * travelPx },
        // No per-page indicator: the one app-wide disc is drawn by PullRefreshIndicatorHost.
        indicator = {},
    ) {
        // Content stays full-size and edge-to-edge, translated down by the pull itself (see the modifier above).
        content()
    }
}
