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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars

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

    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Dead-space travel: at the arm point the content's top edge sits just below the disc's rest bottom, so the
    // content pulls lower than the indicator at every point of the pull (the disc's own drop lags behind).
    val travelPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        topInset.toPx() + com.bloo.uicommon.BlooSize.RestBelowStatusBar.toPx() + com.bloo.uicommon.BlooSize.IndicatorSize.toPx() + com.bloo.uicommon.BlooSize.MicroGap8.toPx()
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        // The brand lockup on the background, above where the header chips sit: hidden at rest, revealed by the pull
        // itself (its alpha rides the pull distance, read in draw) -- detached from the indicator's own animation.
        androidx.compose.foundation.layout.Row(
            Modifier.align(androidx.compose.ui.Alignment.TopStart)
                .padding(start = com.bloo.uicommon.BlooSize.ScreenGutter, top = topInset + com.bloo.uicommon.GapGroup)
                .graphicsLayer { alpha = (ptrState.distanceFraction * 1.6f).coerceIn(0f, 1f) },
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.bloo.uicommon.GapRow),
        ) {
            com.bloo.uicommon.BlooLogo(size = com.bloo.uicommon.BlooSize.BrandLockupLogoSize, alive = false)
            com.bloo.uicommon.DsText("Bloo", role = com.bloo.uicommon.DsTextRole.Title, maxLines = 1)
            com.bloo.uicommon.DsText("·", role = com.bloo.uicommon.DsTextRole.Secondary, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            com.bloo.uicommon.DsText(com.bloo.bluelink.BuildConfig.VERSION_NAME, role = com.bloo.uicommon.DsTextRole.Secondary, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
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
        modifier = Modifier.fillMaxSize(),
        // No per-page indicator: the one app-wide disc is drawn by PullRefreshIndicatorHost.
        indicator = {},
    ) {
        // Content stays full-size and edge-to-edge, translated down by the pull itself, uncovering the lockup above.
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().graphicsLayer { translationY = ptrState.distanceFraction.coerceIn(0f, 1.25f) * travelPx },
        ) { content() }
    }
    }
}
