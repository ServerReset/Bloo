package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.STALE_STATUS_MS
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import com.bloo.uicommon.lowPowerBounce
import com.bloo.uicommon.lowPowerCalm
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.LocalHaptics

private const val StaleTipDelayMs = 25_000L

/** Top-level garage screen: picks a layout by screen size and owns the pager(s) for swiping between cars. */
@Composable
internal fun GarageScreen(
    state: State<UiState>,
    vm: AppViewModel,
    /** Defaults to a fresh one. */
    hazeState: HazeState = remember { HazeState() },
) {
    TrackRecompositions("GarageScreen")
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    // DERIVED reads, not body reads of `state.value`.
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val lastFetchedState by vm.lastFetched.collectAsStateWithLifecycle()
    val showSettingsHint by remember { derivedStateOf { state.value.showSettingsHint } }

    // Read here (above the pages) as a State, only through the derived vehicle, so a same-car settle does not recompose.
    val currentIndexState = vm.currentIndex.collectAsStateWithLifecycle()
    // coerceAtLeast(0): lastIndex is -1 on an empty list, and coerceIn(0, -1) throws.
    val currentVehicle by remember(vehicles) {
        derivedStateOf { vehicles.getOrNull(currentIndexState.value.coerceIn(0, vehicles.lastIndex.coerceAtLeast(0))) }
    }
    val currentFetchedAt by remember(currentVehicle?.vin) {
        derivedStateOf { currentVehicle?.let { lastFetchedState[it.vin] } }
    }
    val sessionStartMs = remember { System.currentTimeMillis() }
    LaunchedEffect(currentVehicle?.vin, currentFetchedAt) {
        val fetchedAt = currentFetchedAt
        if (fetchedAt != null &&
            fetchedAt < sessionStartMs &&
            System.currentTimeMillis() - fetchedAt > STALE_STATUS_MS) {
            // Gives the background fetch time to land; fresh data restarts this effect and cancels the "stale" toast.
            delay(StaleTipDelayMs)
            vm.reportInfo(strings.dataStaleTip)
        }
    }

    // Gentle one-time nudge after onboarding, encouraging a Settings visit.
    LaunchedEffect(showSettingsHint) {
        if (showSettingsHint) {
            vm.reportInfo(strings.carSetupTip)
            vm.dismissSettingsHint()
        }
    }

    // Settle haptic when a refresh lands.
    val haptics = LocalHaptics.current
    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(refreshing) {
        if (wasRefreshing && !refreshing) haptics?.slotSettle()
        wasRefreshing = refreshing
    }
    val pullFractionState = remember { mutableFloatStateOf(0f) }
    val count = vehicles.size
    // At least one non-Settings page with zero cars: the status card (GarageStatusCard) takes it, so Settings stays a swipe away.
    val slots = maxOf(count, 1)
    val windowInfo = LocalWindowInfo.current
    val widthDp = with(LocalDensity.current) { windowInfo.containerSize.width.toDp() }
    // See StatusBarScrim's doc for why plain Modifier.blur never worked here.
    DisposableEffect(Unit) { onDispose { vm.setMapExpanded(false) } }
    // As many whole two-column cars as fit side by side; capped at the number of items.
    // Held across recompositions so that stepping back needs the window to shrink past the threshold (see garageLayout).
    val held = remember { arrayOfNulls<GarageLayout>(1) }
    val layout = garageLayout(widthDp.value, slots, xr = LocalXrSpatial.current, previous = held[0])
    held[0] = layout
    val naturalColumns = layout.cars
    // The full-screen button only with more than one column to expand away from.
    val multiColumn = naturalColumns >= 2
    // Full screen: one car takes the whole window (in two columns). Grid only; a narrow window resets it.
    var fullScreen by remember { mutableStateOf(false) }
    LaunchedEffect(multiColumn) { if (!multiColumn) fullScreen = false }
    if (com.bloo.bluelink.BuildConfig.DEBUG) {
        LaunchedEffect(multiColumn) { DebugSampleGarage.fullScreenRequests.collect { if (multiColumn) fullScreen = !fullScreen } }
    }
    val perPage = if (fullScreen && multiColumn) 1 else naturalColumns
    // One experience scaling to the device: a car splits into two columns when its page is wide enough. The full-screen
    // button only widens a car's page.
    // Two motions drive it: layoutAnim takes the grid from one layout to the next (cars, and whether they split), openAnim takes one car
    // to the whole window. The page width, block width and reflow all derive from them each frame, so they move as one (see
    // ColumnMotion). Window resizes, folding and unfolding all come through here; between layouts the page follows the window live.
    // The app's bounce spring, so a car opening into two columns settles like everything else.
    val carSpring = lowPowerBounce<Float>(stiffness = Spring.StiffnessMediumLow)
    // Calm and soft: a whole page of glass travels, and an overshoot would knock the car against the window's edge.
    val openSpring = lowPowerCalm<Float>(stiffness = CarOpenStiffness)
    val reduceMotion = com.bloo.uicommon.LocalReduceMotion.current
    val layoutAnim = remember { androidx.compose.animation.core.Animatable(1f) }
    // With reduced motion nothing travels: the old layout fades out, the new one fades in.
    val fade = remember { androidx.compose.animation.core.Animatable(1f) }
    // Where the change started and where it is going.
    val fromColumns = remember { androidx.compose.runtime.mutableFloatStateOf(layout.cars.toFloat()) }
    val toColumns = remember { androidx.compose.runtime.mutableFloatStateOf(layout.cars.toFloat()) }
    val fromSplit = remember { androidx.compose.runtime.mutableFloatStateOf(if (layout.split) 1f else 0f) }
    val toSplit = remember { androidx.compose.runtime.mutableFloatStateOf(if (layout.split) 1f else 0f) }
    val shownColumns = remember {
        androidx.compose.runtime.derivedStateOf {
            val t = layoutAnim.value.coerceIn(0f, 1f)
            fromColumns.floatValue + (toColumns.floatValue - fromColumns.floatValue) * t
        }
    }
    LaunchedEffect(layout) {
        val split = if (layout.split) 1f else 0f
        // Already there (the first composition): nothing moves.
        if (toColumns.floatValue == layout.cars.toFloat() && toSplit.floatValue == split && layoutAnim.value == 1f) {
            fade.animateTo(1f, tween(CrossFadeMs))
            return@LaunchedEffect
        }
        if (reduceMotion) fade.animateTo(0f, tween(CrossFadeMs))
        // Retargeted part way, it carries on from where it is.
        val t = layoutAnim.value.coerceIn(0f, 1f)
        fromColumns.floatValue = shownColumns.value
        fromSplit.floatValue += (toSplit.floatValue - fromSplit.floatValue) * t
        toColumns.floatValue = layout.cars.toFloat()
        toSplit.floatValue = split
        if (reduceMotion) {
            layoutAnim.snapTo(1f)
            fade.animateTo(1f, tween(CrossFadeMs))
        } else {
            layoutAnim.snapTo(0f)
            layoutAnim.animateTo(1f, carSpring)
        }
        haptics?.slotSettle()
    }
    val openAnim = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(perPage < naturalColumns) {
        val target = if (perPage < naturalColumns) 1f else 0f
        if (openAnim.value == target) return@LaunchedEffect
        if (reduceMotion) {
            fade.animateTo(0f, tween(CrossFadeMs))
            openAnim.snapTo(target)
            fade.animateTo(1f, tween(CrossFadeMs))
        } else {
            openAnim.animateTo(target, openSpring)
        }
        haptics?.slotSettle()
    }
    val density = LocalDensity.current
    val columnMotion = remember(density, shownColumns) {
        ColumnMotion(
            shownColumns, fromColumns, toColumns, widthDp = { windowInfo.containerSize.width / density.density },
            open = openAnim.asState(), fromSplit = fromSplit, toSplit = toSplit, eased = layoutAnim.asState(),
        )
    }

    // The other cars, drawn as pins on the expanded map. The car that is expanded is the map's own pin, so it is left out.
    CompositionLocalProvider(LocalPullFraction provides pullFractionState) {
    BackdropHost {
        // One page, always the pager: the pebbles slide beside the hero as the page grows wide enough.
        Box(Modifier.graphicsLayer { alpha = fade.value }) {
        CollapsedGaragePager(
            vehicles, count, slots, perPage, naturalColumns, columnMotion, vm.currentIndex,
            windowInfo.containerSize.width, state, vm, hazeState,
            multiColumn = multiColumn,
            fullScreen = fullScreen,
            onToggleFullScreen = { fullScreen = !fullScreen },
        )
        }
    }
    }
}

/** The spring that opens a car to the whole window: softer than the app's softest, as it carries a whole page of pebbles across it. */
private const val CarOpenStiffness = 130f

/** Each half of the reduced-motion cross-fade between two layouts. */
private const val CrossFadeMs = 110

/** Milliseconds the garage takes to blur or clear behind an open map. */
private const val MapBlurMs = 320

/** How soft the garage gets behind an open full-screen map, at its fullest. */
private const val MapBlurDp = 14f

/** The garage behind an open full-screen map: softly blurred while it is open, and clear again once the map closes. */
@Composable
internal fun MapBlurLayer(centralMap: CentralMap, content: @Composable () -> Unit) {
    val target = if (centralMap.vin != null) 1f else 0f
    val amount by androidx.compose.animation.core.animateFloatAsState(
        targetValue = target,
        animationSpec = androidx.compose.animation.core.tween(MapBlurMs),
        label = "garageBehindMap",
    )
    // The last blur, cached by rounded radius, rather than allocating a new effect every frame.
    val cached = remember { arrayOfNulls<Pair<Float, androidx.compose.ui.graphics.RenderEffect>>(1) }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            // The drag toward closing fades the blur out (see CentralMap.dismissFade), and the release brings it back.
            val px = MapBlurDp * density * amount * (1f - centralMap.dismissFade)
            // Decal edges, so the blur fades at the layer's edge instead of smearing dark bands.
            renderEffect = if (amount > com.bloo.uicommon.MotionVisibleEpsilon) {
                val step = kotlin.math.round(px * 4f) / 4f
                val hit = cached[0]
                if (hit != null && hit.first == step) {
                    hit.second
                } else {
                    val effect = androidx.compose.ui.graphics.BlurEffect(step, step, androidx.compose.ui.graphics.TileMode.Decal)
                    cached[0] = step to effect
                    effect
                }
            } else {
                null
            }
        },
    ) {
        content()
    }
}
