package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState
import com.bloo.bluelink.data.powertrainLabelFor

import com.bloo.uicommon.LastUpdatedLabel
import com.bloo.uicommon.MetaChip
import com.bloo.uicommon.ToastKind

import com.bloo.uicommon.HotSeatDrag
import com.bloo.uicommon.LocalHotSeatDrag

import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.MorphIconButton
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.DialogButton
import androidx.compose.material3.MaterialTheme

import com.bloo.uicommon.EdgeScroll
import com.bloo.uicommon.LocalEdgeScroll
import com.bloo.uicommon.glassEdgeFocus

import com.bloo.uicommon.LocalPagerIdle

import com.bloo.uicommon.searchBarClearance


/** The car's detail view: [ExpandedCar] (one column, or two when wide) and the shared [CarHeaderRow] chips. */

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Vehicle
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapPage
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity

private const val FrameRateVoteSettleDelayMs = 800L

// --- Full detail ----------------------------------------------------------

/** Wide expanded view: critical info in one column, pebbles in the other. */
@Composable
internal fun ExpandedCar(
    v: Vehicle,
    state: State<UiState>,
    vm: AppViewModel,
    /**
     * Width of one column, read in the measure phase. Held constant while the page grows to two columns so blocks do not
     * re-wrap; eased with the page when the page itself widens (going full screen).
     */
    pageColumnWidth: () -> Dp,
    /** Switches to the neighbouring car (-1 previous, +1 next) from a horizontal swipe on the hero (see [CriticalContent]). */
    onSwipeCar: (Int) -> Unit = {},
    /**
     * 0 = pebbles under the hero (one column), 1 = beside it (two), driven by device width. A State read only where it
     * flips and in measure, so an animation never recomposes the car every frame.
     */
    expandedT: State<Float> = remember { mutableFloatStateOf(1f) },
    /** The hero's trailing header control: null on a narrow column (the hero keeps its chevron); the full-screen button in the grid. */
    heroAction: PebbleHeaderAction? = null,
    /** See [CarHeaderRow]'s own doc -- forwarded through so its chips can blur. */
    hazeState: HazeState? = null,
) {
    // Derived from the split flows (pin + order), so this recomposes only when those or refresh
    // change, not on every UiState emission.
    val hotspotNow by vm.hotspotSections.collectAsStateWithLifecycle()
    val sectionOrdersNow by vm.sectionOrders.collectAsStateWithLifecycle()
    val hotspots by remember(v, hotspotNow, sectionOrdersNow) {
        derivedStateOf {
            val sel = state.value
            val pinned = hotspotNow[v.vin]?.let { listOf("controls", it) } ?: listOf("controls")
            pinned.filter {
                it in (sectionOrdersNow[v.vin] ?: com.bloo.bluelink.data.DEFAULT_SECTIONS) && sel.isSectionAvailable(v, it)
            }
        }
    }
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val hotDrag = remember { HotSeatDrag() }
    // Hoisted so each column keeps its scroll across a flip; controlsScroll always follows the `controls` content, which
    // is what the badge's tap-to-scroll-to-top needs.
    val pebblesScroll = rememberScrollState()
    // The Debug card's effects benchmark runs on the car page centred on screen (the pager can compose a car twice).
    val centred = remember { mutableStateOf(false) }
    var showCarSettings by remember { mutableStateOf(false) }
    val benchContext = androidx.compose.ui.platform.LocalContext.current
    val benchToasts = LocalToasts.current
    // A shell-requested automatic scroll (no touch needed): the centred page sweeps down and up while gfxinfo is read around it.
    LaunchedEffect(pebblesScroll) {
        snapshotFlow { com.bloo.bluelink.perf.PerfBench.autoSweeps > 0 && centred.value }.collect { go ->
            if (!go) return@collect
            pebblesScroll.scrollTo(0)
            // A finger on the glass makes the system run the screen at its top rate; a scroll with no finger does not, so the sweep asks
            // for it itself, and a measurement runs at the rate a real scroll gets.
            val activity = com.bloo.bluelink.MainActivity.current
            activity?.let { com.bloo.bluelink.perf.AdaptiveFrameRate.vote(it, 120f) }
            kotlinx.coroutines.delay(FrameRateVoteSettleDelayMs)
            try {
                while (com.bloo.bluelink.perf.PerfBench.autoSweeps > 0) {
                    com.bloo.bluelink.perf.PerfBench.sweep(pebblesScroll)
                    com.bloo.bluelink.perf.PerfBench.autoSweeps -= 1
                }
            } finally {
                activity?.let { com.bloo.bluelink.perf.AdaptiveFrameRate.vote(it, 0f) }
            }
        }
    }
    LaunchedEffect(pebblesScroll) {
        snapshotFlow { com.bloo.bluelink.perf.PerfBench.pending && centred.value }.collect { go ->
            if (!go) return@collect
            val done = com.bloo.bluelink.perf.PerfBench.run(pebblesScroll, benchContext) {
                // To the next car and back, twice, as a swipe would: the garage animates to each.
                val n = vm.vehicles.value.size
                if (n > 1) {
                    val home = vm.currentIndex.value
                    repeat(2) {
                        vm.selectIndex((home + 1) % n)
                        kotlinx.coroutines.delay(com.bloo.bluelink.perf.PerfBench.SWIPE_STEP_MS)
                        vm.selectIndex(home)
                        kotlinx.coroutines.delay(com.bloo.bluelink.perf.PerfBench.SWIPE_STEP_MS)
                    }
                }
            }
            // Said on screen too: the run is two minutes of not touching the phone, and its end was easy to miss.
            done?.let { benchToasts?.show(it, ToastKind.SUCCESS) }
        }
    }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Two columns show the hot seat and pull its pebbles out of the stack; one column puts them back. Derived, so it
    // recomposes only at the midpoint flip.
    val expanded by remember { derivedStateOf { expandedT.value >= com.bloo.uicommon.MotionMidpoint } }
    // Composed when the expand starts, not at the flip, so composing the heavy seat does not hitch mid-animation; it stays
    // hidden until the midpoint (see [hotSeatReveal]).
    val hotSeatPresent by remember { derivedStateOf { expandedT.value > com.bloo.uicommon.MotionLiveEpsilon } }
    // One column wide, held constant through the animation so nothing re-wraps (see ReflowPair).
    val blockWidth: () -> Dp = { (minOf(pageColumnWidth(), com.bloo.uicommon.BlooSize.PageColumnMaxWidth) - ScreenGutter * 2).coerceAtLeast(com.bloo.uicommon.BlooSize.HairlineStroke) }
    CompositionLocalProvider(LocalHotSeatDrag provides hotDrag) {
    Refreshable(refreshing, onRefresh = { vm.refreshStatus(v) }) {
        // One scrolling page whose blocks reflow by [expandedT]: pebbles under the hero collapsed, beside it expanded, in place.
        // The window position is read only in the hot seat's offset (layout), or every swipe frame recomposed the page.
        // The page's scrolling edges for the liquid-glass distortion under the status and bottom bars, in window coordinates.
        val edgeViewportPx = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        val edgeWindowTop = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        val edgeScroll = remember(pebblesScroll) { EdgeScroll(pebblesScroll, edgeViewportPx, edgeWindowTop) }
        val edgeDensity = LocalDensity.current
        val edgeTopPx = with(edgeDensity) { topInset.toPx() }
        val edgeBottomPx = with(edgeDensity) { bottomInset.toPx() }
        val pagerIdle = LocalPagerIdle.current
        CompositionLocalProvider(LocalEdgeScroll provides edgeScroll) {
        Box(
            Modifier.fillMaxSize().onGloballyPositioned {
                val origin = it.localToWindow(Offset.Zero)
                // The pin target reaches from the slot to the bottom of the page.
                hotDrag.zoneBottom = origin.y + it.size.height
                // Not mid-swipe: the page's window position moves with the swipe (see glassEdgeFocus).
                if (pagerIdle?.value != false) {
                    edgeWindowTop.floatValue = origin.y + edgeTopPx
                    edgeViewportPx.intValue = (it.size.height - edgeTopPx - edgeBottomPx).toInt().coerceAtLeast(0)
                }
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.fillMaxSize().widthIn(max = com.bloo.uicommon.BlooSize.PageColumnMaxWidth)
                    .onGloballyPositioned { c ->
                        val w = c.size.width.toFloat()
                        val mid = c.positionInWindow().x + w / 2f
                        val screenMid = c.findRootCoordinates().size.width / 2f
                        val now = kotlin.math.abs(mid - screenMid) < w / 4f
                        if (centred.value != now) centred.value = now
                    }
                    .verticalScroll(pebblesScroll)
                    .padding(horizontal = ScreenGutter),
            ) {
              // The page's scroll, for its Location card: the open map lines the next car's card up with the one it opened from.
              androidx.compose.runtime.CompositionLocalProvider(LocalPageScroll provides pebblesScroll) {
                Spacer(Modifier.height(topInset))
                ReflowPair(
                    expandedT = { expandedT.value },
                    blockWidth = blockWidth,
                    // A little air above the pebble column, so beside the hero it is not flush under the status bar.
                    trailInset = GapPage,
                    lead = {
                        Column(Modifier.zIndex(if (hotDrag.pinnedActive) 1f else 0f), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                            // The car pager above owns every horizontal swipe; the columns scroll vertically only.
                            val lastFetched by vm.lastFetched.collectAsStateWithLifecycle()
                            com.bloo.uicommon.Traced("Bloo:CarHeaderRow") { CarHeaderRow(v, state, hazeState = hazeState, fetchedAt = lastFetched[v.vin], powertrainLabel = powertrainLabelFor(v, powerNow), onOpenSettings = { showCarSettings = true }) }
                            if (showCarSettings) {
                                val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
                                GlassAlertDialog(
                                    onDismissRequest = { showCarSettings = false },
                                    icon = AppIcons.DirectionsCar,
                                    title = strings.carSettingsTitle,
                                    text = {
                                        // The dialog body already scrolls (DsDialogCard); no nested scroll column.
                                        CarSettingsCard(
                                            v = v, state = state.value, vm = vm,
                                            expanded = true, dragging = false, modifier = Modifier,
                                            collapsible = false,
                                            onToggle = {}, onPickPhoto = { vm.requestPhotoPick(v.vin) },
                                        )
                                    },
                                    buttons = { DialogButton(strings.doneWord, { showCarSettings = false }) },
                                )
                            }
                            Box(Modifier.glassEdgeFocus()) { com.bloo.uicommon.Traced("Bloo:CriticalContent") { CriticalContent(v, state, vm, heroAction = heroAction) } }
                            // The hot seat lives only in the two-column view; its reveal rides the reflow fraction (measure/draw only).
                            if (hotSeatPresent) {
                                Box(Modifier.hotSeatReveal { expandedT.value }) {
                                    com.bloo.uicommon.Traced("Bloo:HotspotSlot") { HotspotSlot(v, hotspots, state, vm, expanded) }
                                }
                            }
                        }
                    },
                    trail = {
                        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                            com.bloo.uicommon.Traced("Bloo:PebbleList") { PebbleList(v, state, vm, scroll = pebblesScroll, exclude = setOf("summary"), pinHotspot = expanded) }
                        }
                    },
                )
                Spacer(Modifier.height(searchBarClearance(fallback = bottomInset + com.bloo.uicommon.BlooSize.SearchClearanceFallback)))
              }
            }
        }
        }
    }
    }
}

/**
 * Reveals the hot seat past the reflow's midpoint, growing and fading in. Read only in measure and draw, so an expand
 * never recomposes it; its height ramps too, so the trail below moves smoothly instead of jumping.
 */
private fun Modifier.hotSeatReveal(t: () -> Float): Modifier = this
    .graphicsLayer {
        val f = hotSeatFraction(t())
        alpha = f
        // Clipped only while arriving, so a settled seat's shadow is whole and a dragged-out pebble is not cropped.
        clip = f < 1f
    }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val f = hotSeatFraction(t())
        layout(placeable.width, (placeable.height * f).roundToInt().coerceAtLeast(0)) {
            placeable.place(0, 0)
        }
    }

/** 0 until the reflow's midpoint, then a smoothstep up to 1 at the end. */
private fun hotSeatFraction(t: Float): Float {
    val x = ((t - 0.5f) / 0.5f).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** The car's fact-chip row. The name is drawn only once, on the hero photo card, so this row is just the chips. */
@Composable
internal fun CarHeaderRow(
    v: Vehicle,
    /** State SOURCE, not a snapshot -- see ExpandedCar's own `state` doc. */
    state: State<UiState>,
    hazeState: HazeState? = null,
    fetchedAt: Long? = null,
    powertrainLabel: String = "",
    /** Trailing gear opening this car's settings (the unified per-car card) in place. */
    onOpenSettings: (() -> Unit)? = null,
) {
    val meta = "${v.model} · $powertrainLabel"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GapRow),
                verticalArrangement = Arrangement.spacedBy(GapHairline),
            ) {
                MetaChip(meta, hazeState = hazeState)
                LastUpdatedLabel(fetchedAt, hazeState = hazeState)
            }
        }
        if (onOpenSettings != null) {
            val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
            MorphIconButton(onClick = onOpenSettings, description = strings.carSettingsTitle) {
                com.bloo.uicommon.BlooIcon(AppIcons.Settings, size = com.bloo.uicommon.IconSize.Standard, tint = MaterialTheme.colorScheme.onSurfaceVariant, description = strings.carSettingsTitle)
            }
        }
    }
}
