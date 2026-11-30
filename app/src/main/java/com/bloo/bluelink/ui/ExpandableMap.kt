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

/**
 * One entry in the full-screen map's bottom toolbar -- an icon, a label and an action, nothing
 * else.
 */
internal data class MapFeature(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The part of the layer's space the map may show, top and bottom, in the layer's own coordinates: between the status bar and the search bar
 * when closed, and the whole layer as the map opens (by [t], 0 closed to 1 open). [root] is the layer's place on screen, or null before it
 * is known, when the whole layer is taken.
 */
private fun visibleBand(root: Offset?, windowH: Float, statusTop: Float, searchClear: Float, t: Float): Pair<Float, Float> {
    val ry = root?.y ?: 0f
    val top = lerp(statusTop - ry, 0f, t)
    val bottom = lerp(windowH - searchClear - ry, windowH - ry, t)
    return top to bottom
}

/** How long the map takes to open and to close, and the curve: a ramp up and a slowing down, with no overshoot: the map does not bounce. */
private const val MapOpenMs = 520
private const val MapCloseMs = 440
private val MapOpenEasing = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)

/** The pebble map's corner radius (its clip, StandardShape) and the sheet's top corners, which the map's own corners ease between. */
private val PebbleMapCorner = 16.dp
private val SheetCorner = 28.dp

@Composable
internal fun ExpandableMapLayer(
    isExpanded: Boolean,
    /** Read where it is used (layout or a one-off launch), not in composition, so a card moving does not recompose the host. */
    originBounds: () -> Rect,
    /** The car the map is anchored on: the map's centre. */
    location: GeoLocation,
    /** Every car as the top bar shows it, in the garage's order (see [MapTopBar]). */
    barItems: List<BarItem>,
    /** The car the bar shows: the garage's current car. */
    barIndex: Int,
    /** A swipe on the bar landed on another car. */
    onBarIndexChange: (Int) -> Unit,
    /** The car the bar shows: its name and place, for Share and Open in Maps. */
    selectedName: String,
    selectedLocation: GeoLocation,
    /** Where the car the bar shows sits relative to the anchor, as a map pan: (0, 0) for the anchor itself. */
    selectedPan: () -> Pair<Float, Float> = { 0f to 0f },
    /** The "Car" button: glide the map to the car the bar shows. */
    onCenterCar: () -> Unit,
    deviceLocation: GeoLocation?,
    mapState: CarMapState,
    /** The garage's one map ([CentralMap.Content]), hosted here while it is open. */
    map: @Composable (Modifier, MapInputs) -> Unit,
    onRefreshLocation: () -> Unit,
    /** See [MapTopBar]'s own doc -- the real command-pending flag, not a guess. */
    refreshing: Boolean = false,
    /** Asks for the phone's location so its dot can be drawn; see [DeviceLocationRequest]. */
    deviceRequest: DeviceLocationRequest? = null,
    /**
     * The status bar's frost source. The bar is part of it, so as the bar comes down from above the screen it is frosted by the status
     * strip, not cut off at the strip's lower edge.
     */
    frostHaze: HazeState? = null,
    /** Whether a car is selected (by a pin tap), which opens the bar to its single line. */
    barSelected: Boolean = false,
    /** True when the selected car is the one this map is on: its leaving the screen clears the selection. */
    selectedIsExpanded: Boolean = true,
    onDeselect: () -> Unit = {},
    /** How far the bar is being dragged toward closing, 0 to 1 (see [CentralMap.dismissFade]). */
    onDismissDrag: (Float) -> Unit = {},
    onDismiss: () -> Unit,
    /** The map's measured chrome, written here so the markers' edge window follows the real bars (see [MapChromeInsets]). */
    chromeInsets: MapChromeInsets? = null,
    /** Run before the map collapses: the host waits here until the card the map collapses onto is on screen. */
    beforeClose: (suspend () -> Unit)? = null,
    /** Opens the map from its floating place (closed). */
    onOpen: () -> Unit = {},
) {
    TrackRecompositions("ExpandableMapLayer")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val mapHazeState = remember { HazeState() }
    AskForLocationOnOpen(isExpanded, deviceRequest)
    val showMe = rememberShowMyLocation(location, deviceLocation, mapState, deviceRequest)

    // The overlay's own place on screen: the pebble's rect is in screen coordinates, and the map is placed in this box's.
    var rootPos by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    val windowSize = LocalWindowInfo.current.containerSize

    // Animate from pebble size to full screen.
    val expandFraction = remember { Animatable(0f) }
    // The chrome (top bar + bottom row) has its OWN track, so its arrival and departure can be
    // sequenced against the sheet's: it comes in AFTER the map has grown, and leaves BEFORE the map
    // shrinks -- the sheet morphing back into its pebble is the part the eye should follow out.
    val chrome = remember { Animatable(0f) }
    // Read here, at composable scope, not inside the LaunchedEffect below. A ramp up, a slowing down, and a few percent of
    // overshoot before it settles; under reduce-motion or power saving, a short plain ease instead.
    val plainMotion = LocalReduceMotion.current || LocalPowerPolicy.current.lean
    val openSpec: AnimationSpec<Float> = if (plainMotion) tween(160, easing = LinearEasing) else tween(MapOpenMs, easing = MapOpenEasing)
    val closeSpec: AnimationSpec<Float> = if (plainMotion) tween(160, easing = LinearEasing) else tween(MapCloseMs, easing = MapOpenEasing)
    // The bars' spring is read here, not inside the coroutine: spring() is composable, and so only callable during composition.
    // The gap the top bar leaves above the screen's edge, read here: tokens are composable, so not inside the draw block below.
    val barGapPx = with(density) { GapSection.toPx() * 2f }
    // The bar's gutter, from the screen's edges and from the top, read here for the same reason.
    val barInsetPx = with(density) { GapSection.toPx() }
    // The handle-only bar's width, and how far the bar has opened to its single line for a selected car (0 handle, 1 line).
    val handleWidthPx = with(density) { MapBarHandleWidth.toPx() }
    val barSelectedT by animateFloatAsState(
        targetValue = if (barSelected) 1f else 0f,
        animationSpec = lowPowerCalm<Float>(Spring.StiffnessMediumLow),
        label = "mapBarSelected",
    )
    val chromeInSpec: AnimationSpec<Float> = if (plainMotion) tween(120) else bounceSpring(stiffness = Spring.StiffnessLow)

    val placed = rootPos != null
    // Runs on every opening, not once: the layer stays composed while the map is closed, so keyed on placement alone it would never run
    // again after its first time, and the map would sit at its pebble size with nothing able to close it.
    LaunchedEffect(isExpanded, placed) {
        if (!isExpanded || !placed) return@LaunchedEffect
        // The pin stays where it was on screen: the map is panned by how far the pebble's middle is from the sheet's, and that pan ramps in
        // with the opening (see MapInputs.panWeight), so the map opens off-centre and just gets bigger. Closing ramps it back out, which is
        // what carries the pin to the middle of the collapsed map.
        val root = rootPos ?: return@LaunchedEffect
        AppLog.log("Map: placed at ${root.x.toInt()},${root.y.toInt()}, opening")
        val (panX, panY) = openingPan(originBounds().translate(-root.x, -root.y), windowSize.width.toFloat(), windowSize.height.toFloat(), mapState.scale)
        mapState.panTo(panX, panY)
        PerfMonitor.scope("map-open", 1_000)
        // The sheet grows and the bar flies in together: the bar comes down from above the screen, under the status bar, and
        // overshoots its place a little before it settles.
        launch { expandFraction.animateTo(1f, animationSpec = openSpec) }
        launch { chrome.animateTo(1f, animationSpec = chromeInSpec) }
    }

    // How far the drag handle has actually been pulled down, in px -- the SAME real drag-to-dismiss
    // CarMapSheetBody's own handle uses (its own `dragPx`; see that doc).
    val dragPx = remember { Animatable(0f) }
    val pull = remember { MapPullState() }
    // The gap above the sheet: how far it can rise before it meets the top of the screen.
    val gapPx = LocalWindowInfo.current.containerSize.height * 0.15f
    // The shared refresh disc: held spinning while the location request runs, and dropped in by a pull on the bar (below).
    val refreshIndicator = LocalRefreshIndicator.current
    KeepRefreshSpinning(pull, refreshing)
    // Read here, at composable scope, not inline inside the scope.launch{} blocks below --
    // lowPowerAwareSpring is itself @Composable (it reads battery-saver state), so it can't be
    // called from inside a suspend lambda.
    val dragSpring = lowPowerSoft<Float>(Spring.StiffnessMedium)
    // How far down the pull has gone, 0..1 over 40% of the screen. The sheet shrinks toward its
    // pebble as it is dragged, so letting go carries the SAME motion on, instead of the sheet snapping
    // back to full size and then shrinking.
    val closeDistPx = LocalWindowInfo.current.containerSize.height * 0.4f
    // How far open the map is, 0 (the pebble) to 1 (the sheet), a little past either end while it overshoots. Part-way to the pebble already
    // while dragged down; the rest on release.
    fun progress(): Float {
        val drag = (dragPx.value / closeDistPx).coerceIn(0f, 1f)
        return expandFraction.value * (1f - 0.5f * drag)
    }
    var closing by remember { mutableStateOf(false) }
    // The bar's details, held here: a dismiss folds them back to the car's single line first.
    // Opening the map on a car shows that car's line, half expanded, and the bar comes down with the map. The details open on a tap.
    var barDetailsOpen by remember { mutableStateOf(false) }
    val barMode = mapBarMode(barSelected, barDetailsOpen)
    // The top bar and bottom buttons exist only once the chrome's own track has left zero. A derived
    // boolean, so the sheet recomposes when it FLIPS, not on every frame of the springs.
    val chromeShown by remember { derivedStateOf { chrome.value > 0.01f } }
    // The markers' edge window only takes the bars into account while they are shown (see MapChromeInsets).
    // The bar shows while the map is open, and also while it is closed in its card once a car is selected by a tap on its icon.
    val barVisible = isExpanded || barSelected
    SideEffect { chromeInsets?.chromeOn = barVisible && chromeShown }
    LogMapChromeWhenSettled(isExpanded && chromeShown, barDetailsOpen, chromeInsets)
    // Closed, the bar comes in on a selection and goes again when it is cleared (opening and closing run their own motion).
    LaunchedEffect(barSelected) {
        if (!isExpanded) chrome.animateTo(if (barSelected) 1f else 0f, tween(MapOpenMs))
    }
    fun close() {
        if (closing) return
        closing = true
        barDetailsOpen = false
        onDismissDrag(1f)
        PerfMonitor.scope("map-close", 1_000)
        scope.launch {
            beforeClose?.invoke()
            // One motion: the bar retreats up while the sheet shrinks, and the bar's width follows the sheet from the first frame.
            val retreat = launch {
                if (plainMotion) {
                    chrome.animateTo(0f, tween(120))
                } else {
                    // A small bounce out, then off the top it came from.
                    chrome.animateTo(1.07f, tween(90, easing = FastOutSlowInEasing))
                    chrome.animateTo(0f, tween(MapCloseMs - 90, easing = FastOutLinearInEasing))
                }
            }
            val shrink = launch { expandFraction.animateTo(0f, animationSpec = closeSpec) }
            val drag = launch { dragPx.animateTo(0f, animationSpec = closeSpec) }
            retreat.join(); shrink.join(); drag.join()
            // The card shows this view from here on (see CentralMap.CardContent), so the big map keeps its pan: no jump at the hand-over.
            onDismiss()
        }
    }

    // The blur behind the map fades as soon as the bar is dragged toward closing, over the first 24dp of it. It returns if the drag is let
    // go short of closing; a close keeps it faded (see the guard) until the map is gone.
    val dismissFadeDp = with(density) { 24.dp.toPx() }
    LaunchedEffect(Unit) {
        snapshotFlow { dragPx.value }.collect { drag ->
            if (!closing) onDismissDrag((drag / dismissFadeDp).coerceIn(0f, 1f))
        }
    }
    // Reset when the map opens, not when it leaves: resetting on close brought the blur back at full strength while it was still fading out.
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            // A new opening starts a new close: the last close's guard must not block this one.
            closing = false
            onDismissDrag(0f)
        }
    }

    // Back handler for closing
    BackHandler(enabled = isExpanded) { close() }

    // The overlay takes every touch that reaches it. A map open over the cards must not pass a tap down to the card behind it: that tap
    // would open the card's own map.
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootPos = it.positionOnScreen() }
            // Only while it is open: closed, the map is in its card and the card's swipes and taps must reach it.
            .consumeAllTouches(isExpanded),
    ) {
        // Clear, not blurred: the app behind the map is not dimmed or blurred. Only the strip above the sheet closes it on a tap. A
        // full-screen catcher here would also get every tap on the map, since pointer events reach each node they land on, so a pin
        // tap or a pan could close the map.
        if (isExpanded) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.15f).noRippleClickable { close() })
        }

        // THE MAP. The very element that was in the pebble, moved here, and sized by hand every frame from the pebble's rectangle to
        // the sheet's: its tiles stay at their own scale and the car stays at its centre, so what grows is the map's own box, not a picture
        // of it. Closing runs the same rectangle back down to the pebble's, where the map is put back.
        val sheetCornerPx = with(density) { SheetCorner.toPx() }
        val pebbleCornerPx = with(density) { PebbleMapCorner.toPx() }
        // Closed, the map sits in its card, which can scroll under the status bar or the search bar. Its visible part is cut to the area
        // between them; opening lifts the cut, so the full-screen map is not cut at all.
        val statusTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val searchClearPx = with(density) { searchBarClearance(fallback = 132.dp).toPx() }
        val windowH = windowSize.height.toFloat()
        val mapInputs = MapInputs(location, deviceLocation, interactive = isExpanded, tileArea = windowSize, panWeight = { progress().coerceIn(0f, 1f) })
    // The map is always drawn: closed, it floats over the whole app, so it is no longer hosted inside a car's card.
    val mapLive by remember { androidx.compose.runtime.derivedStateOf { isExpanded || progress() > 0.001f } }
        // The cut, in layout: the map sits in a box that clips to the band it may show (see [visibleBand]), so the cut hides its taps as well.
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val (bandTop, bandBottom) = visibleBand(rootPos, windowH, statusTopPx, searchClearPx, progress().coerceIn(0f, 1f))
                    val bandH = (bandBottom - bandTop).roundToInt().coerceAtLeast(0)
                    val p = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(constraints.maxWidth, bandH))
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, bandTop.roundToInt()) }
                }
                .clipToBounds(),
        ) {
        // The layer draws the map only while it is open or moving. Closed, the map is in its card (see LocationPebble), so the two never
        // draw at once and the card's own pins stay the ones that get the touch.
        if (mapLive) map(
            Modifier
                .layout { measurable, constraints ->
                    val w = constraints.maxWidth.toFloat()
                    // The sheet is measured against the whole layer, not the band the map is cut to.
                    val h = windowH
                    val sheetH = (h * 0.85f + pull.up.value).coerceIn(h * 0.85f, h)
                    val sheet = Rect(0f, h - sheetH + dragPx.value, w, h + dragPx.value)
                    val root = rootPos
                    val origin = if (root == null) sheet else originBounds().translate(-root.x, -root.y)
                    val r = lerp(origin, sheet, progress())
                    val placeable = measurable.measure(
                        androidx.compose.ui.unit.Constraints.fixed(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)),
                    )
                    // Placed inside the band's box, so its origin is the band's top.
                    val (bandTop, _) = visibleBand(rootPos, windowH, statusTopPx, searchClearPx, progress().coerceIn(0f, 1f))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(r.left.roundToInt(), (r.top - bandTop).roundToInt()) }
                }
                .graphicsLayer {
                    // Not drawn until it knows where the overlay is, rather than for a frame in the wrong place.
                    alpha = if (rootPos == null) 0f else 1f
                    val t = progress().coerceIn(0f, 1f)
                    // Pulled up toward the top of the screen, the sheet's top corners flatten, so the map runs to the edge (and under the
                    // status bar's blur) instead of being rounded off there.
                    val pulled = (pull.up.value / gapPx).coerceIn(0f, 1f)
                    val top = lerp(pebbleCornerPx, sheetCornerPx, t) * (1f - pulled)
                    val bottom = lerp(pebbleCornerPx, 0f, t)
                    shape = RoundedCornerShape(
                        topStart = CornerSize(top), topEnd = CornerSize(top), bottomEnd = CornerSize(bottom), bottomStart = CornerSize(bottom),
                    )
                    clip = true
                }
                .hazeSource(mapHazeState)
                .then(if (!isExpanded) Modifier.clickable(role = Role.Button, onClickLabel = "Open the map") { onOpen() } else Modifier)
                .onGloballyPositioned { c ->
                    chromeInsets?.let {
                        it.mapTop = c.positionOnScreen().y
                        it.mapBottom = c.positionOnScreen().y + c.size.height
                        it.mapCoords = c
                    }
                },
            mapInputs,
        )
        }

        // Whether the car itself is still on screen: its details fold away once the map has scrolled it out of view.
        val carMargin = with(LocalDensity.current) { 40.dp.toPx() }
        // The car's place is read with the same pan the map is drawn with (panWeight), so while the map is still opening its pan is only
        // partway there, and the car is not judged off screen by its final position.
        // Measured from the car the bar shows, not the anchor: with another car chosen, the map is panned to centre that car.
        val latestSelectedPan = rememberUpdatedState(selectedPan)
        val carOnScreen by remember {
            derivedStateOf {
                val w = progress().coerceIn(0f, 1f)
                val (ox, oy) = latestSelectedPan.value()
                kotlin.math.abs((mapState.panX - ox) * w * mapState.scale) < windowSize.width / 2f - carMargin &&
                    kotlin.math.abs((mapState.panY - oy) * w * mapState.scale) < windowSize.height / 2f - carMargin
            }
        }
        // The car the bar describes is off screen: nothing is selected any more, so the bar folds back to its handle.
        LaunchedEffect(carOnScreen) { if (!carOnScreen && barSelected && selectedIsExpanded) onDeselect() }

        // The bars. The sheet's own frame, where it comes to rest (85% of the screen, taller as it is pulled up): it holds only the
        // bars now, and moves only with the pull-down.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                // 85% of the screen, plus however far it has been pulled up: the sheet's top rises with the finger while its bottom
                // stays pinned to the screen bottom. Read in the measure phase.
                .layout { measurable, constraints ->
                    val base = (constraints.maxHeight * 0.85f).roundToInt()
                    val h = (base + pull.up.value.roundToInt()).coerceIn(base, constraints.maxHeight)
                    val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                    layout(p.width, p.height) { p.place(0, 0) }
                }
                .graphicsLayer { translationY = dragPx.value },
        ) {
            // One consolidated top bar -- name, drag handle, and refresh, all inside one shared
            // floating pill background instead of three separate glass pieces (see MapTopBar's own
            // doc).
            if (barVisible && chromeShown) {
                MapTopBar(
                    items = barItems,
                    index = barIndex,
                    onIndexChange = onBarIndexChange,
                    carOnScreen = carOnScreen,
                    mode = barMode,
                    lineProgress = { barSelectedT },
                    onDetailsOpenChange = { barDetailsOpen = it },
                    mapHazeState = mapHazeState,
                    // No refresh button: pull the bar up to full tension and let go instead.
                    dragModifier = Modifier.pullToRefreshOrDismiss(
                        dragPx, pull, gapPx, scope, density, dragSpring, LocalHaptics.current, ::close,
                        {
                            // The disc drops in from the top (as for any pull-to-refresh) and holds
                            // while the location request is in flight.
                            refreshIndicator?.requested = true
                            onRefreshLocation()
                        },
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        // The bar's width follows the sheet's: as wide as the pebble at the start, the sheet's side gutters when open,
                        // and back again on close, from the first frame of either.
                        .then(if (frostHaze != null) Modifier.hazeSource(frostHaze) else Modifier)
                        .layout { measurable, constraints ->
                            // Closed, the bar is full width at the top of the screen, not the card's width.
                            val p = if (isExpanded) progress().coerceIn(0f, 1f) else 1f
                            val root = rootPos ?: androidx.compose.ui.geometry.Offset.Zero
                            val o = originBounds().translate(-root.x, -root.y)
                            // With no car selected the bar is only its handle, centred; it widens to the single line as a car is selected.
                            val openLeft = lerp(o.left, barInsetPx, p)
                            val openRight = lerp(o.right, constraints.maxWidth - barInsetPx, p)
                            val left = lerp((constraints.maxWidth - handleWidthPx) / 2f, openLeft, barSelectedT)
                            val right = lerp((constraints.maxWidth + handleWidthPx) / 2f, openRight, barSelectedT)
                            val w = (right - left).roundToInt().coerceAtLeast(1)
                            val bar = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                            layout(constraints.maxWidth, bar.height + barInsetPx.roundToInt()) {
                                bar.place(left.roundToInt(), barInsetPx.roundToInt())
                            }
                        }
                        // The strip the off-screen pointers keep to starts under the bar's real bottom edge, so it follows the bar as it grows.
                        .graphicsLayer {
                            // 0 is off the top of the screen, 1 its place; the bounce takes it a little past 1 either way. It stays solid as it goes.
                            translationY = -(1f - chrome.value) * (windowSize.height * 0.15f + size.height + barGapPx)
                        }
                        // positionOnScreen reads the layout position only, so it leaves out the bar's slide-in offset above and the
                        // sheet's drag offset. Add both, so the markers see where the bar is drawn, mid-motion as well as at rest.
                        .onGloballyPositioned { c ->
                            val slideY = -(1f - chrome.value) * (windowSize.height * 0.15f + c.size.height + barGapPx)
                            chromeInsets?.barBottom = c.positionOnScreen().y + c.size.height + slideY + dragPx.value
                            // The same edge, measured inside the map's own coordinates: the markers read this one.
                            val mc = chromeInsets?.mapCoords
                            if (chromeInsets != null && mc != null && mc.isAttached && c.isAttached) {
                                val bottomInMap = mc.localPositionOf(c, androidx.compose.ui.geometry.Offset(0f, c.size.height.toFloat())).y
                                chromeInsets.barBottomInMap = bottomInMap + slideY + dragPx.value
                            }
                        },
                )
            }

            // Bottom buttons, which appear once the map is expanded.
            if (isExpanded && chromeShown) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                        .imePadding()
                        .graphicsLayer {
                            // 0 is off the bottom of the screen, 1 its place; the bounce takes it a little past 1 either way. It stays solid as it goes.
                            translationY = (1f - chrome.value) * (size.height + 120.dp.toPx())
                        }
                        .onGloballyPositioned { c -> chromeInsets?.rowTop = c.positionOnScreen().y },
                ) {
                    MapFeatureRow(
                        features = listOf(
                            // Every button acts on the car the bar shows, so a swipe to another car moves all of them to it.
                            MapFeature(AppIcons.DirectionsCar, "Car") { onCenterCar() },
                            MapFeature(Icons.Filled.MyLocation, "Me") { showMe() },
                            MapFeature(Icons.Filled.Refresh, "Refresh", enabled = !refreshing) { onRefreshLocation() },
                            MapFeature(Icons.Filled.Share, "Share") {
                                shareLocation(context, selectedLocation, selectedName)
                            },
                            MapFeature(Icons.Filled.Map, "Open in Maps") {
                                openInExternalMaps(context, selectedLocation, selectedName)
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** The open map bar's one state, from whether a car is selected and whether its details are open. Nothing selected is always the handle. */
private fun mapBarMode(selected: Boolean, detailsOpen: Boolean): MapBarMode = when {
    !selected -> MapBarMode.Handle
    detailsOpen -> MapBarMode.Details
    else -> MapBarMode.Line
}

/** Keeps the shared refresh indicator spinning, under [owner], for as long as [refreshing] (the map's location request) runs. */
@Composable
private fun KeepRefreshSpinning(owner: Any, refreshing: Boolean) {
    val refreshIndicator = LocalRefreshIndicator.current
    DisposableEffect(refreshing) {
        refreshIndicator?.setRefreshing(owner, refreshing)
        onDispose { refreshIndicator?.setRefreshing(owner, false) }
    }
}

/**
 * Once the open map's bars have settled ([shown]), logs where they were measured, so an edge marker under a bar can be traced from a
 * log. Again when the bar's details open or close ([detailsOpen]), which moves them.
 */
@Composable
private fun LogMapChromeWhenSettled(shown: Boolean, detailsOpen: Boolean, chromeInsets: MapChromeInsets?) {
    LaunchedEffect(shown, detailsOpen) {
        if (shown) {
            kotlinx.coroutines.delay(500)
            chromeInsets?.let {
                AppLog.log(
                    "Map chrome: mapTop=${it.mapTop} mapBottom=${it.mapBottom} barBottom=${it.barBottom} rowTop=${it.rowTop} topPx=${it.topPx()}",
                )
            }
        }
    }
}

/** While [enabled], takes every touch that reaches this node, so nothing under it (the cards behind the open map) gets one. */
private fun Modifier.consumeAllTouches(enabled: Boolean): Modifier =
    if (!enabled) this else pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
    }

/**
 * Opening the map asks for the device location once per run if there is no fix yet, and always fetches a fresh one, so the "you are
 * here" dot is current rather than whatever was last seen.
 */
@Composable
private fun AskForLocationOnOpen(isExpanded: Boolean, deviceRequest: DeviceLocationRequest?) {
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            deviceRequest?.askOnce?.invoke()
            deviceRequest?.refresh?.invoke()
        }
    }
}

/**
 * The pan an opening starts from, so the car's pin stays where it was on screen: the card's map ([origin], in the overlay's coordinates)
 * is this far from the middle of the sheet (85% of the [height], at the bottom of a [width]-wide window), divided by the map's [scale].
 * The pan ramps in with the opening (see MapInputs.panWeight), so the map opens off-centre and just grows.
 */
private fun openingPan(origin: androidx.compose.ui.geometry.Rect, width: Float, height: Float, scale: Float): Pair<Float, Float> {
    val k = scale.coerceAtLeast(0.5f)
    // Where the pin is kept, held inside the open map's clear middle: a card scrolled mostly under the status bar (or down by the search
    // bar) had its pin there, and the map opened with the car hidden under the top bar or the buttons.
    val sheetTop = height * 0.15f
    // A card mostly off screen (scrolled past, or the fallback box) has no place on screen to keep: the car opens in the middle of the
    // map instead of pinned against its top bar.
    val visible = (minOf(origin.bottom, height) - maxOf(origin.top, 0f)).coerceAtLeast(0f)
    if (origin.height <= 0f || visible < origin.height / 2f) return 0f to 0f
    val pinX = origin.center.x.coerceIn(width * 0.2f, width * 0.8f)
    val pinY = origin.center.y.coerceIn(sheetTop + height * 0.18f, height * 0.78f)
    return (pinX - width / 2f) / k to (pinY - (height - height * 0.85f / 2f)) / k
}
