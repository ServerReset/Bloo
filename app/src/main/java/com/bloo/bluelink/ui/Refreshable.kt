package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Dead-space travel: at the arm point the content's top edge sits just below the disc's rest bottom, so the
    // content pulls lower than the indicator at every point of the pull (the disc's own drop lags behind).
    val travelPx = with(density) {
        topInset.toPx() + com.bloo.uicommon.BlooSize.RestBelowStatusBar.toPx() + com.bloo.uicommon.BlooSize.IndicatorSize.toPx() + com.bloo.uicommon.BlooSize.MicroGap8.toPx()
    }
    // The disc's own drop-in geometry (see PullRefreshDisc): the lockup rides in the same band, so the logo stays
    // left of the disc and the wordmark right of it at every point of the pull, not just at the rest point.
    val discSizePx = with(density) { com.bloo.uicommon.BlooSize.IndicatorSize.toPx() }
    val discRestPx = with(density) { (topInset + com.bloo.uicommon.BlooSize.RestBelowStatusBar).toPx() }
    val topInsetPx = with(density) { topInset.toPx() }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        // The brand lockup around the disc: logo to its left, wordmark and version to its right, with the disc in
        // the gap between. It rides the disc's own drop-in transform, so it frames the disc at every point of the
        // pull. Hidden at rest, revealed by the pull itself (both read in draw, so the pull recomposes nothing).
        androidx.compose.foundation.layout.Row(
            Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                .fillMaxWidth()
                .height(com.bloo.uicommon.BlooSize.IndicatorSize)
                .graphicsLayer {
                    val bandTop = -discSizePx + com.bloo.uicommon.pullFingerPosition(ptrState.distanceFraction) * (discSizePx + discRestPx)
                    translationY = bandTop
                    alpha = lockupAlpha(bandTop, topInsetPx, discSizePx, ptrState.distanceFraction)
                },
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            // Equal-weight sides keep the disc gap exactly on the screen centre, and each side is centered in
            // its own space (screen edge to disc), so the lockup reads as balanced around the disc.
            androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
                com.bloo.uicommon.BlooLogo(size = com.bloo.uicommon.BlooSize.BrandLockupLogoSize, alive = false)
            }
            // Room for the disc, which drops through here as the pull grows.
            androidx.compose.foundation.layout.Spacer(Modifier.width(com.bloo.uicommon.BlooSize.IndicatorSize))
            androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.Center) {
                androidx.compose.foundation.layout.Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.bloo.uicommon.GapRow),
                ) {
                    com.bloo.uicommon.DsText("Bloo", role = com.bloo.uicommon.DsTextRole.Title, maxLines = 1)
                    com.bloo.uicommon.DsText("·", role = com.bloo.uicommon.DsTextRole.Secondary, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    com.bloo.uicommon.DsText(com.bloo.bluelink.BuildConfig.VERSION_NAME, role = com.bloo.uicommon.DsTextRole.Secondary, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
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
        // Driven by the disc's own finger transform (resisted past the arm point), so the content's
        // top edge rides locked just under the disc for the whole pull instead of racing ahead of it.
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().graphicsLayer { translationY = com.bloo.uicommon.pullFingerPosition(ptrState.distanceFraction) * travelPx },
        ) { content() }
    }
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
