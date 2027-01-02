package com.bloo.bluelink.ui

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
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
    /** Every width, place and reflow of the pages while the column count changes. Read only in the measure and draw phases. */
    motion: ColumnMotion,
    /** Read only inside effects (never in composition), so a settle does not recompose the pager and its pages. */
    currentIndex: kotlinx.coroutines.flow.StateFlow<Int>,
    windowWidthPx: Int,
    state: State<UiState>,
    vm: AppViewModel,
    hazeState: HazeState,
    /** True when the grid shows more than one car column: the hero's full-screen button appears. */
    multiColumn: Boolean,
    /** One car is filling the whole window instead of sharing it with its neighbours. */
    fullScreen: Boolean,
    /** Give the pager's current car the whole window, or share it again. */
    onToggleFullScreen: () -> Unit,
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
        // The column the pager's current page rests in. Opening a car makes it the current page right where it stands, so it grows out of
        // its own slot and closes back into it, and the car last opened stays the selected one.
        val slotState = remember { mutableIntStateOf(0) }
        val slot = slotState.intValue.coerceIn(0, maxPerPage - 1)
        val firstPage = if (fullScreen) 0 else -slot // The leftmost page on screen, from the current one.
        // The map's top bar does not drive this scroll: a bar swipe changes the car by one and the pager follows via
        // currentIndex. Driving it from the finger too let mid-drag settles change the car again.
        // Frames while a page is being swiped are their own line in the performance report.
        LaunchedEffect(pager) {
            // Not during the effects benchmark, which files its own swipes under its own names.
            snapshotFlow { pager.isScrollInProgress }.collect { if (it && !com.bloo.bluelink.perf.PerfBench.running) PerfMonitor.scope("garage-swipe", 1_200) }
        }
        fun realItem(virtualPage: Int) = wrap.real(virtualPage)
        // Settle haptic when a car page lands (not on the first settle, which is the screen opening).
        val haptics = LocalHaptics.current
        val skipFirstSettle = remember { mutableStateOf(true) }
        // The car the pager is travelling to for a choice made elsewhere (the map's bar, a pin, a shortcut), until it arrives. Pages it
        // settles on along the way are not choices: reporting them put a stale car back over a newer one picked on the map, so closing
        // the map landed on the wrong car.
        val travellingTo = remember { arrayOf<Int?>(null) }
        LaunchedEffect(pager, total, perPage, firstPage) {
            snapshotFlow { pager.settledPage }.collect { page ->
                // The continuous offset is read only inside graphicsLayer{} below (draw phase only).
                val real = realItem(page)
                // Settings or the zero-car status slot is not a car selection; currentIndex keeps its car.
                val pending = travellingTo[0]
                if (real < count && (pending == null || pending == real)) vm.selectIndex(real)
                // A car that is charging is read again as its page settles, so its charge bar is current when it is looked at.
                vm.refreshSelectedIfCharging()
                // Settings counts as on screen in any visible column; the search bar expands whenever it shows.
                val columns = perPage.coerceAtLeast(1)
                val settingsColumn = (0 until columns).firstOrNull { realItem(page + firstPage + it) == slots }
                vm.setOnSettingsPageSlot(settingsColumn != null)
                vm.setSettingsSpan(settingsColumn?.takeIf { columns > 1 }?.let { it / columns.toFloat()..(it + 1) / columns.toFloat() })
                wrap.recenterIfNearEdge()
                if (skipFirstSettle.value) skipFirstSettle.value = false else haptics?.pageTurn()
            }
        }
        // Resets the flag when the pager leaves composition, or a stale `true` could outlive the collect{} above.
        DisposableEffect(Unit) { onDispose { vm.setOnSettingsPageSlot(false); vm.setSettingsSpan(null) } }
        // Where Settings' column is, live, for the bottom row to ride with through a swipe (more than one column only).
        val settingsTrack = LocalSettingsTrack.current
        DisposableEffect(settingsTrack, pager, perPage, firstPage, slots) {
            settingsTrack?.columns = perPage.coerceAtLeast(1)
            settingsTrack?.column = if (perPage > 1) {
                { settingsColumnAt(pager.currentPage + pager.currentPageOffsetFraction, firstPage, perPage) { realItem(it) == slots } }
            } else {
                null
            }
            onDispose { settingsTrack?.column = null }
        }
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
            // One column per car, `perPage` side by side; the layout inside the page scales with device width.
            val columnPageSize = remember(motion) {
                object : androidx.compose.foundation.pager.PageSize {
                    // Read in the pager's measure, so easing the car count re-measures the pages and nothing recomposes.
                    override fun androidx.compose.ui.unit.Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int =
                        motion.pagePx(availableSpace)
                }
            }
            val slotSnap = remember(motion, slot) {
                object : androidx.compose.foundation.gestures.snapping.SnapPosition {
                    override fun position(layoutSize: Int, itemSize: Int, beforeContentPadding: Int, afterContentPadding: Int, itemIndex: Int, itemCount: Int): Int =
                        motion.slotPx(slot, layoutSize)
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
                snapPosition = slotSnap,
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
                // Beside a car on its way to or from the full window (which is the current page all the while). At rest no page is.
                val aside = remember(motion, pager, page) { { motion.moving && page != pager.currentPage } }
                val blockWidth: () -> androidx.compose.ui.unit.Dp = remember(aside) { { motion.blockWidthDp(aside()).dp } }
                val reflow = remember(aside) { motion.reflowOf(aside) }
                Box(
                    Modifier.fillMaxSize()
                        .stepAside(motion, slot, aside) { page - pager.currentPage }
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
                        val heroAction = remember(multiColumn, fullScreen, page, slot, maxPerPage, real, onToggleFullScreen, strings) {
                            if (multiColumn || fullScreen) {
                                PebbleHeaderAction(
                                    label = "",
                                    icon = if (fullScreen) AppIcons.FullscreenExit else AppIcons.Fullscreen,
                                    onClick = {
                                        if (!fullScreen) {
                                            slotState.intValue = (page - pager.currentPage + slot).coerceIn(0, maxPerPage - 1)
                                            pager.requestScrollToPage(page)
                                            vm.selectIndex(real)
                                        }
                                        onToggleFullScreen()
                                    },
                                    active = fullScreen,
                                    contentDescription = if (fullScreen) strings.exitFullScreenDesc else strings.fullScreenDesc,
                                )
                            } else {
                                null
                            }
                        }
                        val pageLive = remember(pager, page, perPage, firstPage) {
                            androidx.compose.runtime.derivedStateOf { page - pager.settledPage - firstPage in 0 until perPage.coerceAtLeast(1) }
                        }
                        androidx.compose.runtime.CompositionLocalProvider(LocalPageLive provides pageLive) {
                            com.bloo.uicommon.Traced("Bloo:ExpandedCar") { ExpandedCar(
                                vehicles[real], state, vm,
                                // One column's width, not the page's: ExpandedCar derives block width from it, and a full-page width pushed the pebble
                                // column off screen.
                                pageColumnWidth = blockWidth,
                                expandedT = reflow,
                                heroAction = heroAction,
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

/**
 * A page beside the car that is opening or closing keeps its own width, on the side facing that car, and draws back and fades as it moves
 * off (see [ColumnMotion]); any other page is left alone. Read in measure and draw only.
 */
private fun Modifier.stepAside(motion: ColumnMotion, slot: Int, aside: () -> Boolean, ahead: () -> Int): Modifier = layout { measurable, constraints ->
    val out = aside()
    val width = if (out) motion.gridPagePx(motion.windowPx(this)) else constraints.maxWidth
    val page = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, page.height) {
        val behind = out && ahead() < 0
        // Drawn back towards the opening car, so the gap between them holds and the far side stays in the window longer.
        val inner = TransformOrigin(if (behind == (layoutDirection == LayoutDirection.Ltr)) 1f else 0f, 0.5f)
        page.placeRelativeWithLayer(if (behind) constraints.maxWidth - width else 0, 0) {
            if (aside()) {
                val cut = motion.asideCut(ahead(), slot, motion.windowPx(this))
                compositingStrategy = CompositingStrategy.ModulateAlpha
                alpha = motion.asideAlpha(cut)
                transformOrigin = inner
                scaleX = 1f - AsideRecede * cut
                scaleY = scaleX
            }
        }
    }
}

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
