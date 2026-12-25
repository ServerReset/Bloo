package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.bluelink.data.Screen

import com.bloo.uicommon.PebbleHeaderAction

import com.bloo.uicommon.LocalPagerIdle

import com.bloo.uicommon.rememberWrapPager

import com.bloo.uicommon.pageTurn
import com.bloo.uicommon.pageOffsetFraction

import com.bloo.uicommon.PerfOverrides
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.flow.collectLatest
import com.bloo.uicommon.wrapPageToward
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import com.bloo.bluelink.data.PowerPolicy
import com.bloo.bluelink.data.Vehicle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.bloo.uicommon.appHazeEffect
import com.bloo.uicommon.AppIcons
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.LocalHaptics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * True while the car pager is at rest. Expensive page content not needed to start a swipe waits for this, so its cost
 * lands after the motion. Null outside a pager (previews, tests): content builds at once.
 */

/** The farthest (in pages) an external car selection is travelled to by an animated scroll; beyond it the pager jumps. */
private const val MAX_ANIMATED_HOP = 16

/*
 * The garage's layout: CollapsedGaragePager cycles forever through the cars plus Settings. Each car's layout scales
 * with device width, so the pager never changes size.
 */

/** The cycling pager of cars (a status card when there are none) with Settings after the last. */
@Composable
internal fun CollapsedGaragePager(
    vehicles: List<Vehicle>,
    count: Int,
    slots: Int,
    perPage: Int,
    /** The most cars the grid ever shows at once (the window's natural column count, whatever full screen does). */
    maxPerPage: Int,
    /** [perPage] eased: how many cars share the width right now (between the grid's count and 1 while one goes full screen). */
    perPageAnim: State<Float>,
    /** Read only inside effects (never in composition), so a settle does not recompose the pager and its pages. */
    currentIndex: kotlinx.coroutines.flow.StateFlow<Int>,
    windowWidthPx: Int,
    state: State<UiState>,
    vm: AppViewModel,
    hazeState: HazeState,
    /** 0 = one column, 1 = two columns: the car's own reflow, sized from the device width. */
    expandedT: State<Float>,
    /** The width, in dp, a car's blocks are laid out at right now (see ColumnMotion). Read only in the measure phase. */
    blockWidthDp: () -> Float,
    /** True when the grid shows more than one car column: the hero's full-screen button appears. */
    multiColumn: Boolean,
    /** One car is filling the whole window instead of sharing it with its neighbours. */
    fullScreen: Boolean,
    /** Expand the car at this index to full screen, or leave full screen. */
    onToggleFullScreen: (Int) -> Unit,
) {
        // Settings is one more item (index `slots`), always one car-column wide, so it is never wider than a car's column.
        val total = slots + 1
        TrackRecompositions("CollapsedGaragePager")
        // Photos are decoded (and text tone measured) before a page is reached, so it never shows a placeholder.
        PrefetchHeroPhotos(remember(state) { androidx.compose.runtime.derivedStateOf { state.value.imageUrls } })
        // Opens on the car (or status card) currentIndex is parked on, never on Settings.
        // Read once, outside the snapshot system: collected here, every settle recomposed the pager and its pages.
        @Suppress("StateFlowValueCalledInComposition")
        val initialItem = remember { currentIndex.value.coerceIn(0, slots - 1) }
        // One virtual page per real item; the real item for a page is wrap.real(page).
        val wrap = rememberWrapPager(total, initialItem)
        val pager = wrap.pager
        // The map's top bar does not drive this scroll: a bar swipe changes the car by one and the pager follows via
        // currentIndex. Driving it from the finger too let mid-drag settles change the car again.
        // Frames while a page is being swiped are their own line in the performance report.
        LaunchedEffect(pager) {
            // Not during the effects benchmark, which files its own swipes under its own names.
            snapshotFlow { pager.isScrollInProgress }.collect { if (it && !com.bloo.bluelink.perf.PerfBench.running) PerfMonitor.scope("garage-swipe", 1_200) }
        }
        fun realItem(virtualPage: Int) = wrap.real(virtualPage)
        // The header chip's trip to Settings runs in the pager's own scope: in the car page's, it was cancelled as that page
        // left the composition, stranding the pager on another car. Through the wrap, as a raw page number lands on a car.
        val pagerScope = androidx.compose.runtime.rememberCoroutineScope()
        val openCarSettings: () -> Unit = remember(wrap, slots) { { pagerScope.launch { wrap.animateToReal(slots) } } }
        // Settle haptic when a car page lands (not on the first settle, which is the screen opening).
        val haptics = LocalHaptics.current
        val skipFirstSettle = remember { mutableStateOf(true) }
        // The car the pager is travelling to for a choice made elsewhere (the map's bar, a pin, a shortcut), until it arrives. Pages it
        // settles on along the way are not choices: reporting them put a stale car back over a newer one picked on the map, so closing
        // the map landed on the wrong car.
        val travellingTo = remember { arrayOf<Int?>(null) }
        LaunchedEffect(pager, total, perPage) {
            snapshotFlow { pager.settledPage }.collect { page ->
                // The continuous offset is read only inside graphicsLayer{} below (draw phase only).
                val real = realItem(page)
                // Settings or the zero-car status slot is not a car selection; currentIndex keeps its car.
                val pending = travellingTo[0]
                if (real < count && (pending == null || pending == real)) vm.selectIndex(real)
                // A car that is charging is read again as its page settles, so its charge bar is current when it is looked at.
                vm.refreshSelectedIfCharging()
                // Settings counts as on screen in any visible column; the search bar expands whenever it shows.
                vm.setOnSettingsPageSlot((0 until perPage.coerceAtLeast(1)).any { realItem(page + it) == slots })
                wrap.recenterIfNearEdge()
                if (skipFirstSettle.value) skipFirstSettle.value = false else haptics?.pageTurn()
            }
        }
        // Resets the flag when the pager leaves composition, or a stale `true` could outlive the collect{} above.
        DisposableEffect(Unit) { onDispose { vm.setOnSettingsPageSlot(false) } }
        // External changes to currentIndex (e.g. a shortcut picking a car) are followed here, since the above only pushes
        // the pager's own settles. Ctrl+, : travel to the Settings page at the end of the pager.
        LaunchedEffect(wrap, vm, slots) {
            vm.shortcutEvents.collect { if (it == Shortcut.Settings) wrap.animateToReal(slots) }
        }
        suspend fun snapToIndex(idx: Int) {
            // A nearby car is scrolled to; only a long way off, or a car-count change, jumps.
            // Not on Garage any more (mid exit-transition): `state` keeps updating while the stale content slides off, so a snap
            // here would visibly move the pager under its exit (the `total` effect skips itself likewise).
            if (state.value.screen != Screen.Garage) return
            val target = idx.coerceIn(0, slots - 1)
            val hop = kotlin.math.abs(wrapPageToward(pager.currentPage, pager.pageCount, total, target) - pager.currentPage)
            if (hop in 1..MAX_ANIMATED_HOP) wrap.animateToReal(target) else wrap.snapToReal(target)
        }
        LaunchedEffect(Unit) {
            // Followed in an effect, not as a key: as a composition read it recomposed the pager and every page each swipe.
            // collectLatest: a newer choice abandons the trip to an older one, so the pager always ends on the latest car.
            currentIndex.drop(1).collectLatest { idx ->
                travellingTo[0] = idx
                try {
                    snapToIndex(idx)
                } finally {
                    if (travellingTo[0] == idx) travellingTo[0] = null
                }
            }
        }
        // A car-count change shifts wrap's modulo and could reshuffle the shown car, so snap back to currentIndex. Skips its
        // first firing and the exit transition.
        val skipFirstTotalSnap = remember { mutableStateOf(true) }
        LaunchedEffect(total) {
            if (skipFirstTotalSnap.value) { skipFirstTotalSnap.value = false; return@LaunchedEffect }
            if (state.value.screen != Screen.Garage) return@LaunchedEffect
            wrap.snapToReal(currentIndex.value.coerceIn(0, slots - 1))
        }
        // The pixel width of one item's page: viewport width / perPage.
        var boxWidthPx by remember { mutableIntStateOf(windowWidthPx) }
        val pagerIdle = remember(pager) { androidx.compose.runtime.derivedStateOf { !pager.isScrollInProgress } }
        androidx.compose.runtime.CompositionLocalProvider(LocalPagerIdle provides pagerIdle) {
        Box(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            // One column's width, eased per frame in the measure phase only (see ColumnMotion), so going full screen keeps blocks'
            // size and never recomposes the car.
            val columnWidthOf: () -> androidx.compose.ui.unit.Dp = remember(blockWidthDp) { { blockWidthDp().dp } }
            // One column per car, `perPage` side by side; the layout inside the page scales with device width.
            val columnPageSize = remember(perPageAnim) {
                object : androidx.compose.foundation.pager.PageSize {
                    // Read in the pager's measure, so easing the car count re-measures the pages and nothing recomposes.
                    override fun androidx.compose.ui.unit.Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
                        (availableSpace / perPageAnim.value.coerceAtLeast(1f)).roundToInt().coerceAtLeast(1)
                }
            }
            HorizontalPager(
                state = pager,
                // Its own layer always: Haze records the pager into a layer only while some glass reads it, and drawn straight into
                // the screen instead it cost ~9 ms more draw commands every scroll frame on the owner's Pixel (seen with the search pill's
                // glass off). The search pill now reads the screen behind it, so nothing may depend on Haze for this.
                modifier = Modifier.fillMaxSize().graphicsLayer().hazeSource(hazeState)
                    .onSizeChanged { boxWidthPx = it.width },
                userScrollEnabled = true,
                pageSize = columnPageSize,
                // Never a flat 1: if perPage + 2*beyond exceeds `total`, two virtual pages resolve to the same real item (Settings
                // mounted twice) and crash.
                beyondViewportPageCount = com.bloo.uicommon.PerfOverrides.pagerBeyond.coerceIn(0, ((total - perPage.coerceAtLeast(1)) / 2).coerceAtLeast(0)), // Neighbour pages kept composed, never more than the page count allows; compared from the shell (see Hooks)
                // Raw page index as key, never the modulo item: duplicate keys crash ("Key already used").
                key = { page -> page },
            ) { page ->
                val real = realItem(page)
                // The pull-back (see pageTurn) on a single column only (in the grid every column shares the offset, so it would shrink and
                // dim the whole screen), and not in a restricted mode: Battery Saver, a hot phone, the mid-range tier, reduce motion.
                val policy = com.bloo.uicommon.LocalPowerPolicy.current
                val pullBack = pageTurnPullBack(perPage, com.bloo.uicommon.LocalReduceMotion.current, policy)
                Box(
                    Modifier.fillMaxSize()
                        // A car pulls back and dims as it leaves the centre; read in draw, so a drag never recomposes the page.
                        .pageTurn(
                            offset = { pageOffsetFraction(pager.currentPage, page, pager.currentPageOffsetFraction) },
                            // The offset is the fractional distance, so a fully visible neighbour rests flat.
                            strength = 0.75f,
                            pullBack = pullBack,
                        ),
                ) {
                    if (real == slots) {
                        // The folded-in Settings item, always last: a page, not a route, one car-column wide.
                        com.bloo.uicommon.Traced("Bloo:SettingsScreen") { SettingsScreen(vm) }
                    } else if (count == 0) {
                        // No cars: the status card takes the one other slot (Guard.kt).
                        GarageStatusCard(state, vm, hazeState = hazeState)
                    } else {
                        // The car splits into two columns when its page is wide enough. In the grid its hero swaps the expand chevron for the
                        // full-screen button; on a single column there is nothing to open.
                        // Remembered on its inputs, so the car page sees the same instance and can skip.
                        val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
                        val heroAction = remember(multiColumn, fullScreen, real, onToggleFullScreen, strings) {
                            if (multiColumn || fullScreen) {
                                PebbleHeaderAction(
                                    label = "",
                                    icon = if (fullScreen) AppIcons.FullscreenExit else AppIcons.Fullscreen,
                                    onClick = { onToggleFullScreen(real) },
                                    active = fullScreen,
                                    contentDescription = if (fullScreen) strings.exitFullScreenDesc else strings.fullScreenDesc,
                                )
                            } else {
                                null
                            }
                        }
                        val pageLive = remember(pager, page, perPage) {
                            androidx.compose.runtime.derivedStateOf { page - pager.settledPage in 0 until perPage.coerceAtLeast(1) }
                        }
                        androidx.compose.runtime.CompositionLocalProvider(LocalPageLive provides pageLive) {
                            com.bloo.uicommon.Traced("Bloo:ExpandedCar") { ExpandedCar(
                                vehicles[real], state, vm,
                                // One column's width, not the page's: ExpandedCar derives block width from it, and a full-page width pushed the pebble
                                // column off screen.
                                pageColumnWidth = columnWidthOf,
                                expandedT = expandedT,
                                hazeState = hazeState,
                                heroAction = heroAction,
                                onOpenCarSettings = openCarSettings,
                            ) }
                        }
                    }
                }
            }
            // The status bar frost is the app-wide strip's (StatusBarScrim, Screens).
            // No refresh indicator is drawn; the pull gesture still refreshes.
            // Test probe (see PerfOverrides.extraFullBlur): one extra full-screen blur node, so the
            // marginal cost of a pass can be measured -- it decides whether merging surfaces helps.
            if (com.bloo.uicommon.PerfOverrides.extraFullBlur) {
                Box(Modifier.matchParentSize().appHazeEffect(hazeState))
            }
        }
        }
}

/** How long after the first car is drawn its neighbours start being built (see the garage pager). */
private const val NeighbourDelayMs = 600L

/**
 * Whether a car page pulls back as it leaves the centre: one column, no reduce motion, and real power.
 * A missed frame never drops it: the glass and the effects stay while swiping (the refresh rate steps
 * down instead, see DeviceState.struggling).
 */
internal fun pageTurnPullBack(
    perPage: Int,
    reduceMotion: Boolean,
    policy: PowerPolicy,
    fx: Boolean = PerfOverrides.pageTurnFx,
): Boolean = fx && perPage <= 1 && !reduceMotion && !policy.lean && !policy.lowTier
