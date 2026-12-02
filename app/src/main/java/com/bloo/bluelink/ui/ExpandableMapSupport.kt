package com.bloo.bluelink.ui

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import com.bloo.uicommon.lowPowerSoft
import com.bloo.uicommon.lowPowerCalm
import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.LocalReduceMotion
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.animateFloatAsState
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.util.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.GeoLocation
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.LocalHaptics
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.lowPowerAwareSpring
import androidx.compose.ui.semantics.Role

/** One entry in the full-screen map's bottom toolbar: an icon, a label and an action. */
internal data class MapFeature(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The band the map may show, in layer coordinates: between status and search bars when closed, the whole layer as it
 * opens (by [t]). [root] is the layer's place on screen, or null (whole layer) before it is known.
 */
internal fun visibleBand(root: Offset?, windowH: Float, statusTop: Float, searchClear: Float, t: Float): Pair<Float, Float> {
    val ry = root?.y ?: 0f
    val top = lerp(statusTop - ry, 0f, t)
    val bottom = lerp(windowH - searchClear - ry, windowH - ry, t)
    return top to bottom
}

/** The open map bar's one state, from whether a car is selected and whether its details are open. Nothing selected is always the handle. */
internal fun mapBarMode(selected: Boolean, detailsOpen: Boolean): MapBarMode = when {
    !selected -> MapBarMode.Handle
    detailsOpen -> MapBarMode.Details
    else -> MapBarMode.Line
}

/** Keeps the shared refresh indicator spinning, under [owner], for as long as [refreshing] (the map's location request) runs. */
@Composable
internal fun KeepRefreshSpinning(owner: Any, refreshing: Boolean) {
    val refreshIndicator = LocalRefreshIndicator.current
    DisposableEffect(refreshing) {
        refreshIndicator?.setRefreshing(owner, refreshing)
        onDispose { refreshIndicator?.setRefreshing(owner, false) }
    }
}

/** Logs where the open map's bars were measured once settled ([shown]) and when [detailsOpen] moves them. */
@Composable
internal fun LogMapChromeWhenSettled(shown: Boolean, detailsOpen: Boolean, chromeInsets: MapChromeInsets?) {
    LaunchedEffect(shown, detailsOpen) {
        if (shown) {
            kotlinx.coroutines.delay(500)
            chromeInsets?.let {
                AppLog.log(
                    "Map chrome: mapBottom=${it.mapBottom} rowTop=${it.rowTop} topPx=${it.topPx()} bottomPx=${it.bottomPx()}",
                )
            }
        }
    }
}

/** While [enabled], takes every touch that reaches this node, so nothing under it (the cards behind the open map) gets one. */
internal fun Modifier.consumeAllTouches(enabled: Boolean): Modifier =
    if (!enabled) this else pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
    }

/** Opening asks for location once per run if there is no fix, and always fetches a fresh one so the dot is current. */
@Composable
internal fun AskForLocationOnOpen(isExpanded: Boolean, deviceRequest: DeviceLocationRequest?) {
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            deviceRequest?.askOnce?.invoke()
            deviceRequest?.refresh?.invoke()
        }
    }
}

/**
 * The opening pan that keeps the pin in place: the card map's ([origin]) offset from the sheet's middle (85% of
 * [height]), divided by [scale]. Ramped in with the opening (see MapInputs.panWeight).
 */
internal fun openingPan(origin: androidx.compose.ui.geometry.Rect, width: Float, height: Float, scale: Float): Pair<Float, Float> {
    val k = scale.coerceAtLeast(0.5f)
    // Clamped to the open map's clear middle, so a card mostly under a bar does not open with the car hidden.
    val sheetTop = height * 0.15f
    // A card mostly off screen has no place to keep, so the car opens in the middle.
    val visible = (minOf(origin.bottom, height) - maxOf(origin.top, 0f)).coerceAtLeast(0f)
    if (origin.height <= 0f || visible < origin.height / 2f) return 0f to 0f
    val pinX = origin.center.x.coerceIn(width * 0.2f, width * 0.8f)
    val pinY = origin.center.y.coerceIn(sheetTop + height * 0.18f, height * 0.78f)
    return (pinX - width / 2f) / k to (pinY - (height - height * 0.85f / 2f)) / k
}
