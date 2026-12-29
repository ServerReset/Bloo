package com.bloo.bluelink.ui

import com.bloo.uicommon.BlooMotion
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.layout.layoutId
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.foundation.horizontalScroll

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.LastUpdatedLabel
import com.bloo.uicommon.MetaChip
import com.bloo.uicommon.ToastKind


import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.AppIcons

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.bloo.uicommon.calmSpring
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.Dp
import com.bloo.bluelink.data.Vehicle
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.FlowRow

private const val FrameRateVoteSettleDelayMs = 800L

// --- Full detail ----------------------------------------------------------

/** How far the column change has gone when the hot seat's second slot opens. */
private const val SeatOpensAt = 0.85f

/** A car's page: its critical info and its pebbles, in one column or side by side (see [ReflowPair]). */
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
    // The page's scroll, and the lead's own for two columns on a page too short for it (see ReflowPair).
    val pebblesScroll = rememberScrollState()
    val leadScroll = rememberScrollState()
    // The Debug card's effects benchmark runs on the car page centred on screen (the pager can compose a car twice).
    val centred = remember { mutableStateOf(false) }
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
    val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
    val bottomInset = safeBottomInsets.asPaddingValues().calculateBottomPadding()
    // Two columns show the hot seat and pull its pebbles out of the stack; one column puts them back. Derived, so it
    // recomposes only at the midpoint flip.
    val expanded by remember { derivedStateOf { expandedT.value >= com.bloo.uicommon.MotionMidpoint } }
    // The controls are the seat's own pebble. At the top of the stack they already lie where the seat shows them, so they change hands
    // unseen as the change starts (and as it ends, on the way back): they stay under the car while the rest lifts out from below.
    val controlsLead by remember(v, sectionOrdersNow) {
        derivedStateOf {
            (sectionOrdersNow[v.vin] ?: com.bloo.bluelink.data.DEFAULT_SECTIONS)
                .firstOrNull { it != "summary" && state.value.isSectionAvailable(v, it) } == "controls"
        }
    }
    val apart by remember { derivedStateOf { expandedT.value > com.bloo.uicommon.MotionLiveEpsilon } }
    val seated = if (controlsLead) apart else expanded
    // The rest of the seat comes last, once the pebbles have cleared the space, and leaves first.
    val seatOpen by remember { derivedStateOf { expandedT.value >= SeatOpensAt } }
    // The page's two blocks (see ReflowPair): the lead is the car, with the hot seat under it in two columns; the trail is every
    // other pebble. The car pager above owns every horizontal swipe; they scroll vertically only.
    val lead: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            val lastFetched by vm.lastFetched.collectAsStateWithLifecycle()
            com.bloo.uicommon.Traced("Bloo:CarHeaderRow") { CarHeaderRow(v, state, hazeState = hazeState, fetchedAt = lastFetched[v.vin], powertrain = com.bloo.bluelink.data.resolvePowertrain(v, powerNow[v.vin])) }
            Box(Modifier.glassEdgeFocus()) { com.bloo.uicommon.Traced("Bloo:CriticalContent") { CriticalContent(v, state, vm, heroAction = heroAction) } }
        }
    }
    val seat: @Composable () -> Unit = {
        // The top gap is the one the stack has under the car, so the controls lie at the same place in both.
        val slotContent: @Composable () -> Unit = {
            Box(Modifier.padding(top = GapSection)) {
                com.bloo.uicommon.Traced("Bloo:HotspotSlot") { HotspotSlot(v, hotspots, state, vm, open = seatOpen) }
            }
        }
        if (controlsLead) {
            if (seated) slotContent()
        } else AnimatedVisibility(
            // Opens as the controls leave the stack and closes as they return, both on the stack rows' own spring.
            visible = seated,
            enter = fadeIn(BlooMotion.current.appear()) + expandVertically(calmSpring(Spring.StiffnessMedium), expandFrom = Alignment.Top),
            exit = fadeOut(BlooMotion.current.vanish()) + shrinkVertically(calmSpring(Spring.StiffnessMedium), shrinkTowards = Alignment.Top),
        ) {
            slotContent()
        }
    }
    val trail: @Composable () -> Unit = {
        Column {
            com.bloo.uicommon.Traced("Bloo:PebbleList") { PebbleList(v, state, vm, scroll = pebblesScroll, exclude = setOf("summary"), pinHotspot = expanded, controlsSeated = seated, swapControls = controlsLead) }
            Spacer(Modifier.height(searchBarClearance(fallback = bottomInset + com.bloo.uicommon.BlooSize.SearchClearanceFallback)))
        }
    }
    run {
    Refreshable(refreshing, onRefresh = { vm.refreshStatus(v) }) {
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
                // Not mid-swipe: the page's window position moves with the swipe (see glassEdgeFocus).
                if (pagerIdle?.value != false) {
                    edgeWindowTop.floatValue = origin.y + edgeTopPx
                    edgeViewportPx.intValue = (it.size.height - edgeTopPx - edgeBottomPx).toInt().coerceAtLeast(0)
                }
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier.fillMaxSize()
                    .onGloballyPositioned { c ->
                        val w = c.size.width.toFloat()
                        val mid = c.positionInWindow().x + w / 2f
                        val screenMid = c.findRootCoordinates().size.width / 2f
                        val now = kotlin.math.abs(mid - screenMid) < w / 4f
                        if (centred.value != now) centred.value = now
                    },
            ) {
                // The page's scroll, for its Location card: the open map lines the next car's card up with the one it opened from.
                CompositionLocalProvider(LocalPageScroll provides pebblesScroll) {
                    val flight = remember { PinFlight() }
                    // A landing is told to the slot for one frame only.
                    LaunchedEffect(hotspots) { flight.landed = false }
                    CompositionLocalProvider(LocalPinFlight provides flight) { PinFlightHost(flight) { ReflowPair(
                        progress = expandedT,
                        columnWidth = pageColumnWidth,
                        scroll = pebblesScroll,
                        leadScroll = leadScroll,
                        leadScrolls = expanded,
                        topInset = topInset,
                        bottomInset = bottomInset,
                        lead = lead,
                        seat = seat,
                        trail = {
                            // Followed only where a card can be pinned: the stack moves on every frame of a scroll.
                            Box(
                                if (expanded) Modifier.onGloballyPositioned { c ->
                                    val at = c.positionInWindow()
                                    flight.stack = androidx.compose.ui.geometry.Rect(at.x, at.y, at.x + c.size.width, at.y + c.size.height)
                                } else Modifier,
                            ) { trail() }
                        },
                    ) } }
                }
            }
        }
        }
    }
    }
}

/** The car's fact-chip row. The name is drawn only once, on the hero photo card, so this row is just the chips. */
@Composable
internal fun CarHeaderRow(
    v: Vehicle,
    /** State SOURCE, not a snapshot -- see ExpandedCar's own `state` doc. */
    state: State<UiState>,
    hazeState: HazeState? = null,
    fetchedAt: Long? = null,
    powertrain: com.bloo.bluelink.data.Powertrain = com.bloo.bluelink.data.Powertrain.EV,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val (powertrainWord, powertrainIcon) = when (powertrain) {
        com.bloo.bluelink.data.Powertrain.EV -> strings.powertrainEvWord to AppIcons.Bolt
        com.bloo.bluelink.data.Powertrain.PHEV -> strings.powertrainPhevWord to AppIcons.Bolt
        com.bloo.bluelink.data.Powertrain.HYBRID -> strings.powertrainHybridWord to AppIcons.Fuel
        com.bloo.bluelink.data.Powertrain.GAS -> strings.powertrainGasWord to AppIcons.Fuel
    }
    val appearance = LocalAppearance.current
    val odometer = com.bloo.bluelink.data.parseOdometerMiles(v.odometer)?.let { com.bloo.bluelink.data.formatDistanceGrouped(it, appearance.metricDistance) }
    val battery12V by remember(v.vin) { derivedStateOf { state.value.statuses[v.vin]?.battery?.level } }
    // One line, filled in order of use: what does not fit is left out rather than wrapped or cut.
    FitRow(Modifier.fillMaxWidth()) {
        MetaChip(v.model, modifier = Modifier.layoutId(ChipModel), hazeState = hazeState)
        MetaChip(powertrainWord, modifier = Modifier.layoutId(ChipPowertrain), icon = powertrainIcon, hazeState = hazeState)
        odometer?.let { MetaChip(it, modifier = Modifier.layoutId(ChipOdometer), icon = androidx.compose.material.icons.Icons.Filled.Speed, hazeState = hazeState) }
        battery12V?.let { MetaChip("12V $it%", modifier = Modifier.layoutId(ChipBattery), hazeState = hazeState) }
        Box(Modifier.layoutId(ChipUpdated)) { LastUpdatedLabel(fetchedAt, updatedTpl = strings.updatedTpl, hazeState = hazeState) }
    }
}

/** Which header chips matter most (lowest first): the order they claim the row's width, whatever order they sit in. */
private const val ChipPowertrain = 0
private const val ChipModel = 1
private const val ChipUpdated = 2
private const val ChipOdometer = 3
private const val ChipBattery = 4

/** Which of [widths] (in display order) fit [room] with [gap] between them, taken by [priority], lowest first. */
internal fun chipsThatFit(widths: IntArray, priority: IntArray, room: Int, gap: Int): BooleanArray {
    val kept = BooleanArray(widths.size)
    var used = 0
    for (i in widths.indices.sortedBy { priority[it] }) {
        if (widths[i] <= 0) continue
        val next = used + widths[i] + if (used > 0) gap else 0
        // The first is always shown, however narrow the window.
        if (next <= room || used == 0) {
            kept[i] = true
            used = next
        }
    }
    return kept
}

/** A centred row of chips that holds only the ones that fit whole (see [chipsThatFit]); each child's layoutId is its priority. */
@Composable
private fun FitRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val gap = GapGroup
    androidx.compose.ui.layout.Layout(content, modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val placeables = measurables.map { it.measure(androidx.compose.ui.unit.Constraints(maxWidth = constraints.maxWidth)) }
        // The measured widths decide: a chip narrower than the row is at its natural width, and one wider only ever shows alone.
        val natural = IntArray(placeables.size) { placeables[it].width }
        val kept = chipsThatFit(natural, IntArray(measurables.size) { measurables[it].layoutId as? Int ?: Int.MAX_VALUE }, constraints.maxWidth, gapPx)
        val shown = placeables.filterIndexed { i, _ -> kept[i] }
        val width = shown.sumOf { it.width } + gapPx * (shown.size - 1).coerceAtLeast(0)
        val height = shown.maxOfOrNull { it.height } ?: 0
        layout(constraints.maxWidth, height) {
            var x = (constraints.maxWidth - width) / 2
            shown.forEach {
                it.placeRelative(x, (height - it.height) / 2)
                x += it.width + gapPx
            }
        }
    }
}
