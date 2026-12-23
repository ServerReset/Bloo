package com.bloo.bluelink.ui

import androidx.compose.ui.semantics.semantics

import androidx.compose.ui.semantics.contentDescription

import androidx.compose.foundation.layout.BoxWithConstraints

import androidx.compose.foundation.horizontalScroll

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.measuredWidth
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import androidx.compose.foundation.layout.FlowRow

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
    /** The header's Car settings chip tap: scrolls the pager to Settings, where the car's settings live as a section. */
    onOpenCarSettings: () -> Unit = {},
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
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // Two columns show the hot seat and pull its pebbles out of the stack; one column puts them back. Derived, so it
    // recomposes only at the midpoint flip.
    val expanded by remember { derivedStateOf { expandedT.value >= com.bloo.uicommon.MotionMidpoint } }
    // One column wide, held constant through the animation so nothing re-wraps (see ReflowPair).
    val blockWidth: () -> Dp = { (minOf(pageColumnWidth(), com.bloo.uicommon.BlooSize.PageColumnMaxWidth) - com.bloo.uicommon.BlooSize.ScreenGutter * 2).coerceAtLeast(com.bloo.uicommon.BlooSize.HairlineStroke) }
    // The two columns as standalone contents. The lead (header, hero, controls, hot seat) stays fixed in the
    // two-column view and scrolls only when taller than the page; the trail (every other pebble) scrolls on its own.
    val leadContent: @Composable (includeHotSeat: Boolean) -> Unit = { includeHotSeat ->
        Column(Modifier.zIndex(if (hotDrag.pinnedActive) 1f else 0f), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
                            // The car pager above owns every horizontal swipe; the columns scroll vertically only.
                            val lastFetched by vm.lastFetched.collectAsStateWithLifecycle()
                            com.bloo.uicommon.Traced("Bloo:CarHeaderRow") { CarHeaderRow(v, state, hazeState = hazeState, fetchedAt = lastFetched[v.vin], powertrain = com.bloo.bluelink.data.resolvePowertrain(v, powerNow[v.vin]), onOpenSettings = onOpenCarSettings) }
                            Box(Modifier.glassEdgeFocus()) { com.bloo.uicommon.Traced("Bloo:CriticalContent") { CriticalContent(v, state, vm, heroAction = heroAction) } }
                            // The hot seat lives only in the two-column view.
                            if (includeHotSeat) {
                                com.bloo.uicommon.Traced("Bloo:HotspotSlot") { HotspotSlot(v, hotspots, state, vm, expanded) }
                            }
        }
    }
    val trailContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            com.bloo.uicommon.Traced("Bloo:PebbleList") { PebbleList(v, state, vm, scroll = pebblesScroll, exclude = setOf("summary"), pinHotspot = expanded) }
        }
    }
    CompositionLocalProvider(LocalHotSeatDrag provides hotDrag) {
    Refreshable(refreshing, onRefresh = { vm.refreshStatus(v) }) {
        // The columns are separate scrolls in the two-column view (see ExpandedCar's lead/trail contents); one stacked scroll when narrow.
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
            Box(
                Modifier.fillMaxWidth().widthIn(max = com.bloo.uicommon.BlooSize.PageColumnMaxWidth).fillMaxHeight()
                    .onGloballyPositioned { c ->
                        val w = c.size.width.toFloat()
                        val mid = c.positionInWindow().x + w / 2f
                        val screenMid = c.findRootCoordinates().size.width / 2f
                        val now = kotlin.math.abs(mid - screenMid) < w / 4f
                        if (centred.value != now) centred.value = now
                    },
            ) {
                if (!expanded) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(pebblesScroll).padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter),
                    ) {
                        // The page's scroll, for its Location card: the open map lines the next car's card up with the one it opened from.
                        androidx.compose.runtime.CompositionLocalProvider(LocalPageScroll provides pebblesScroll) {
                            Spacer(Modifier.height(topInset))
                            leadContent(false)
                            Spacer(Modifier.height(GapSection))
                            trailContent()
                            Spacer(Modifier.height(searchBarClearance(fallback = bottomInset + com.bloo.uicommon.BlooSize.SearchClearanceFallback)))
                        }
                    }
                } else {
                    // Two columns, each scrolling on its own: the lead fixed at one column's width (it scrolls only
                    // when its pinned content outgrows the page), the trail taking the rest and scrolling with the pebbles.
                    androidx.compose.runtime.CompositionLocalProvider(LocalPageScroll provides pebblesScroll) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = com.bloo.uicommon.BlooSize.ScreenGutter),
                            horizontalArrangement = Arrangement.spacedBy(GapSection),
                        ) {
                            Column(Modifier.measuredWidth { blockWidth() }.fillMaxHeight().verticalScroll(leadScroll)) {
                                Spacer(Modifier.height(topInset))
                                leadContent(true)
                                Spacer(Modifier.height(bottomInset + GapSection))
                            }
                            Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(pebblesScroll)) {
                                Spacer(Modifier.height(topInset + GapPage))
                                trailContent()
                                Spacer(Modifier.height(searchBarClearance(fallback = bottomInset + com.bloo.uicommon.BlooSize.SearchClearanceFallback)))
                            }
                        }
                    }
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
    /** Trailing gear opening this car's settings (the unified per-car card) in place. */
    onOpenSettings: (() -> Unit)? = null,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val (powertrainWord, powertrainIcon) = when (powertrain) {
        com.bloo.bluelink.data.Powertrain.EV -> strings.powertrainEvWord to AppIcons.Bolt
        com.bloo.bluelink.data.Powertrain.PHEV -> strings.powertrainPhevWord to AppIcons.Bolt
        com.bloo.bluelink.data.Powertrain.HYBRID -> strings.powertrainHybridWord to AppIcons.Fuel
        com.bloo.bluelink.data.Powertrain.GAS -> strings.powertrainGasWord to AppIcons.Fuel
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val plan = headerChipPlan(maxWidth.value)
        val chips: @Composable () -> Unit = {
            if (plan.model) MetaChip(v.model, hazeState = hazeState)
            MetaChip(powertrainWord, icon = powertrainIcon, hazeState = hazeState)
            LastUpdatedLabel(fetchedAt, updatedTpl = strings.updatedTpl, hazeState = hazeState)
            if (onOpenSettings != null) {
                MetaChip(
                    if (plan.settingsLabel) strings.carSettingsTitle else "",
                    icon = AppIcons.Settings,
                    hazeState = hazeState,
                    modifier = Modifier.semantics { contentDescription = strings.carSettingsTitle },
                    onClick = onOpenSettings,
                )
            }
        }
        if (plan.overflow) {
            // Nothing left to drop: one line that scrolls instead of wrapping.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(GapGroup),
            ) { chips() }
        } else {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GapGroup, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(GapRow),
            ) { chips() }
        }
    }
}

/** How the car header's chips fit in [widthDp]: everything, then settings as its icon, then no model chip, then overflow. */
internal data class HeaderChipPlan(
    /** The settings chip shows its label; false is the icon alone (still named for a screen reader). */
    val settingsLabel: Boolean,
    /** The model chip is shown at all. */
    val model: Boolean,
    /** Not even that fits: one line that overflows (scrolls) rather than wrapping. */
    val overflow: Boolean,
)

internal const val HeaderChipsFullDp = 360f
internal const val HeaderChipsIconOnlyDp = 280f
internal const val HeaderChipsMinimalDp = 220f

/** Pure, so the fit rule is unit-tested (see HeaderChipPlanTest). */
internal fun headerChipPlan(widthDp: Float): HeaderChipPlan = when {
    widthDp >= HeaderChipsFullDp -> HeaderChipPlan(settingsLabel = true, model = true, overflow = false)
    widthDp >= HeaderChipsIconOnlyDp -> HeaderChipPlan(settingsLabel = false, model = true, overflow = false)
    widthDp >= HeaderChipsMinimalDp -> HeaderChipPlan(settingsLabel = false, model = false, overflow = false)
    else -> HeaderChipPlan(settingsLabel = false, model = false, overflow = true)
}
