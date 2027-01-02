package com.bloo.bluelink.ui

import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import com.bloo.uicommon.PrimaryTextStyle
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.absoluteOffset
import com.bloo.uicommon.liftedGlass
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.BlooMotion
import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.appHazeEffect

import com.bloo.uicommon.noRippleClickable

import com.bloo.uicommon.LocalSearchAnchor

import com.bloo.uicommon.SearchDock

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.SettingsStore
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.canBlurBackdrops
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.uicommon.LocalHaptics
import androidx.compose.foundation.layout.fillMaxWidth
import com.bloo.uicommon.GapSection

/** Which shape the search control is in: a bubble, a pill, or the full bar. */
internal enum class SearchForm { BUBBLE, PILL, BAR }

/** The search element's form: the expanded bar while open; while closed, the pill on Settings and in the
 * middle dock, the icon bubble in a corner dock (see SearchDock). */
internal fun searchFormFor(open: Boolean, onSettings: Boolean, dock: SearchDock): SearchForm = when {
    open -> SearchForm.BAR
    onSettings || dock == SearchDock.CENTER -> SearchForm.PILL
    else -> SearchForm.BUBBLE
}

/** The screen-edge inset the search element rests at. */

/** The widest the open search bar gets. */

/**
 * The search UI: a scrim, a results panel, and the one morphing search element (bubble / pill /
 * bar). Hoisted to the app root so the element outlives screen transitions.
 *
 * The scrim and the panel read only `open`/`query`/`submitted` -- never the element's motion -- and
 * the element owns all of its own drag/position/size state, so dragging the bubble or morphing the
 * element can never re-lay-out (or re-blur) the panel behind it.
 */
@Composable
internal fun SearchLayer(
    vm: AppViewModel,
    state: State<UiState>,
    appearance: SettingsStore.Appearance,
    notif: SettingsStore.NotificationPrefs,
    onSettings: Boolean,
    /**
     * Reports whether the search UI is open; the ambient aurora pauses while true so typing frames
     * stay cheap.
     */
    onOpenChanged: ((Boolean) -> Unit)? = null,
    /**
     * Screens.kt's shared instance that the underlying screens mark their content with; null leaves
     * the glass fill without a blur source (flat tint).
     */
    hazeState: HazeState? = null,
) {
    TrackRecompositions("SearchLayer")
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var focused by rememberSaveable { mutableStateOf(false) }
    val open = focused || query.isNotEmpty()
    val anchorForToasts = LocalSearchAnchor.current
    SideEffect { anchorForToasts.searchOpen = open }
    var dockName by rememberSaveable { mutableStateOf(SearchDock.RIGHT.name) }
    val dock = SearchDock.valueOf(dockName)
    // The app's own haptic vocabulary (Haptics.kt), not the platform LocalHapticFeedback.
    val haptics = LocalHaptics.current

    BackHandler(enabled = open) { query = ""; focused = false }
    // Ctrl+K / Ctrl+F: the keyboard's way into the search field.
    LaunchedEffect(vm) {
        vm.shortcutEvents.collect { if (it == Shortcut.Search) focused = true }
    }
    // Report open-state so the ambient motion can pause.
    SideEffect { onOpenChanged?.invoke(open) }
    // Leaving composition while open (lock engaged, map expanded) must not leave the toasts parked and the
    // aurora paused.
    DisposableEffect(Unit) { onDispose { anchorForToasts.searchOpen = false; onOpenChanged?.invoke(false) } }
    // Click on open, tick on close, on the frame the shape starts moving. Armed after first
    // composition so a LaunchedEffect born false does not buzz on launch.
    var hapticArmed by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (hapticArmed) {
            if (open) haptics?.click() else haptics?.tick()
            PerfMonitor.scope(if (open) "search-open" else "search-close", 1_200)
        }
        hapticArmed = true
    }
    // Drop any stale AI answer once the box is cleared, and forget the last submission with it.
    LaunchedEffect(query.isBlank()) {
        if (query.isBlank()) { vm.clearAiReply(); submitted = "" }
    }

    // IME/nav insets are read here, outside the BoxWithConstraints lambda, so keystroke-driven
    // re-runs of that lambda do not resubscribe; the panel re-measures only when the keyboard
    // crosses open/closed.
    val keyboardUp = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > com.bloo.uicommon.BlooSize.KeyboardUpThreshold
    val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
    val bottomInset = safeBottomInsets.union(WindowInsets.ime)
        .asPaddingValues().calculateBottomPadding()
    // The bars and keyboard alone, and the camera rectangles: the closed bottom row can then stand beside a corner camera.
    val barsInset = WindowInsets.navigationBars.union(WindowInsets.ime).asPaddingValues().calculateBottomPadding()
    val cutouts = com.bloo.uicommon.screenCutouts()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A cover screen or a short window with the keyboard up: the bar and its spacing shrink so results stay in view.
        val tight = open && keyboardUp && maxHeight - topInset - bottomInset < com.bloo.uicommon.BlooSize.SearchTightHeight
        val barH = if (tight) com.bloo.uicommon.ButtonTargetHeight else com.bloo.uicommon.BlooSize.ChromeBar
        val barEdge = if (tight) com.bloo.uicommon.GapHairline else com.bloo.uicommon.BlooSize.SearchEdge
        val fadeH = if (tight) GapRow else com.bloo.uicommon.BlooSize.SearchFadeHeight
        // More than one column: the bottom row follows Settings' column live, through the swipe (see SettingsTrack). Not while search is
        // open, which has its own place.
        val track = LocalSettingsTrack.current
        val ridingColumn = track?.column?.takeIf { !open }
        val rideColumns = track?.columns ?: 1
        val rideShown = remember(ridingColumn, rideColumns) {
            derivedStateOf { ridingColumn?.invoke()?.let { columnShown(it, rideColumns) } ?: 0f }
        }
        val riding = ridingColumn != null
        val settingsRow = onSettings && !open && !riding
        // Riding, the element's own resting place is the one it has away from Settings: the pill beside Settings' column is the ride's
        // business. Resting as Settings' centred pill here sent it through the middle on its way back to its corner.
        var form = searchFormFor(open, onSettings && !riding, dock)
        // The columns changing starts or ends the ride in one frame: what was on screen is eased into the new place from there.
        val rode = remember { booleanArrayOf(riding) }
        val handover = remember(riding) {
            androidx.compose.animation.core.Animatable(if (rode[0] != riding) 1f else 0f).also { rode[0] = riding }
        }
        val handoverSpec = BlooMotion.current.cross<Float>()
        LaunchedEffect(handover) { handover.animateTo(0f, handoverSpec) }
        // The mode tab's sideways ride offset as last drawn, and as it was when the columns changed.
        val tabAcross = remember { intArrayOf(0) }
        val tabAcrossFrom = remember(handover) { tabAcross[0] }
        // Settings' bottom row, closed: the search pill and the mode tab, side by side (see searchRowGeometry).
        // Open, the bar takes over and the tab leaves. Worked out on every screen, so the leaving tab keeps its width.
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val word = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.searchWord
        val wordStyle = PrimaryTextStyle()
        // What the closed pill needs to show its word: glyph, gap, word and a margin each side.
        val pillLabelW = with(LocalDensity.current) { measurer.measure(word, wordStyle).size.width.toDp() } +
            com.bloo.uicommon.IconSize.Row + com.bloo.uicommon.GapGroup + GapSection * 2
        // Closed, the row takes the widest stretch free of the camera at its usual height, or rises above it when none is wide
        // enough. Open, the bar spans the window above everything, as it did.
        val screenW = maxWidth
        val screenH = maxHeight
        val need = when {
            settingsRow -> com.bloo.uicommon.BlooSize.ChromeBar * 3 + GapRow
            dock == SearchDock.CENTER -> com.bloo.uicommon.BlooSize.SearchPillWidth
            else -> com.bloo.uicommon.BlooSize.ChromeBar
        } + com.bloo.uicommon.BlooSize.SearchEdge * 2
        val lane = with(LocalDensity.current) {
            com.bloo.uicommon.bottomLane(
                screenW.roundToPx(), screenH.roundToPx(), barsInset.roundToPx(),
                (barH + barEdge * 2).roundToPx(), need.roundToPx(), if (open) emptyList() else cutouts,
            )
        }
        // Where search lives. Settings as one column of several: inside that column, closed and open, so it never lies over the cars.
        // Otherwise a wide window opens the bar out from the side its button rests on, not across to the middle.
        val span = vm.settingsSpan.collectAsStateWithLifecycle().value.takeIf { onSettings && !riding }
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        val column = span != null
        val wideBar = com.bloo.uicommon.BlooSize.SearchBarMaxWidth + com.bloo.uicommon.BlooSize.SearchEdge * 2
        val stageW = when {
            span != null -> screenW * (span.endInclusive - span.start)
            open && screenW > wideBar -> wideBar
            else -> screenW
        }
        val stageLeft = when {
            span != null -> screenW * (if (rtl) 1f - span.endInclusive else span.start)
            stageW == screenW || dock == SearchDock.CENTER -> (screenW - stageW) / 2
            dock == SearchDock.LEFT -> com.bloo.uicommon.BlooSize.Zero
            else -> screenW - stageW
        }
        // A flip cover screen, with its lenses in a bottom corner: search goes just above the lenses on their side, and Settings' mode tab
        // into the strip free beside them at the very bottom. Too narrow a strip keeps the usual row above the camera.
        val density = LocalDensity.current
        val camera = if (open) {
            null
        } else {
            with(density) {
                com.bloo.uicommon.cornerCamera(
                    screenW.roundToPx(), screenH.roundToPx(), cutouts,
                    minStrip = FlipStripMin.roundToPx(), minHeight = com.bloo.uicommon.BlooSize.ChromeBar.roundToPx(),
                )
            }
        }
        val flipCover = camera != null
        val cameraRight = camera != null && with(density) { camera.left >= FlipStripMin.roundToPx() }
        val freeBeside = camera?.let { c -> with(density) { if (cameraRight) c.left.toDp() else screenW - c.right.toDp() } } ?: com.bloo.uicommon.BlooSize.Zero
        val laneLeft = when {
            flipCover -> com.bloo.uicommon.BlooSize.Zero
            column || open -> stageLeft
            else -> with(density) { lane.left.toDp() }
        }
        val laneW = when {
            flipCover -> screenW
            column || open -> stageW
            else -> with(density) { lane.width.toDp() }
        }
        val barW = minOf(stageW - com.bloo.uicommon.BlooSize.SearchEdge * 2, com.bloo.uicommon.BlooSize.SearchBarMaxWidth)
        val rowBottom = when {
            open -> bottomInset
            // Just above the lenses.
            flipCover -> with(density) { screenH - camera.top.toDp() } - com.bloo.uicommon.BlooSize.SearchEdge + GapRow
            else -> with(density) { lane.bottom.toDp() }
        }
        val row = com.bloo.uicommon.searchRowGeometry(laneW, settingsModeTabNaturalWidth(), GapRow, pillLabelW)
        if (settingsRow && !row.pillLabelled) form = SearchForm.BUBBLE
        // Which absolute side the mode tab lives on (its end edge), for the direction it slides in from.
        // Restore the persisted dock once.
        LaunchedEffect(Unit) {
            vm.searchBubblePosition()?.let { (xFrac, _) -> dockName = SearchDock.fromFrac(xFrac).name }
        }

        val motion = BlooMotion.current
        val frostScrim = hazeState != null && canBlurBackdrops()
        // Dismiss scrim, below the element so it never eats the element's taps.
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(motion.appear()),
            exit = fadeOut(motion.vanish()),
            // The whole window, so the box inside can be placed by its left edge in either reading direction.
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
            // The whole search interface sits on ONE uniform frost: a full blur of the page plus an even veil of the theme's own
            // surface, so whatever is behind (pebbles, photos, the aurora) is softened the same everywhere and the pills read
            // cleanly on top of it. Without the blur (older phones, battery saver) the veil alone is denser.
            Box(
                Modifier
                    // Only Settings' own column dims when Settings is one: the cars beside it stay readable and tappable.
                    .then(if (column) Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = stageLeft).width(stageW).fillMaxHeight() else Modifier.fillMaxSize())
                    .then(if (frostScrim) Modifier.appHazeEffect(hazeState) else Modifier)
                    .background(MaterialTheme.colorScheme.surface.liftedGlass().copy(alpha = if (frostScrim) com.bloo.uicommon.BlooGlass.SearchScrimFrosted else com.bloo.uicommon.BlooGlass.SearchScrimSolid))
                    .noRippleClickable { query = ""; focused = false },
            )
            }
        }

        // Results anchored to the bottom (the element is bottom-centre while open). Every result is its own floating
        // pill (see SearchPills.kt); there is no panel.
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(motion.appear()),
            exit = fadeOut(motion.vanish()),
            modifier = Modifier.fillMaxSize(),
        ) {
            val frostVeil = MaterialTheme.colorScheme.surface.liftedGlass().copy(alpha = if (frostScrim) com.bloo.uicommon.BlooGlass.SearchScrimFrosted else com.bloo.uicommon.BlooGlass.SearchScrimSolid)
            val panelPadding = androidx.compose.foundation.layout.PaddingValues(
                top = topInset + if (tight) com.bloo.uicommon.GapHairline else GapSection,
                bottom = barH + barEdge + bottomInset + if (tight) com.bloo.uicommon.GapHairline else GapRow,
            )
            Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = stageLeft).width(stageW).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(barW).fillMaxHeight()) {
                val panel = Modifier.fillMaxSize()
            // Suggestions and results are two states of one list: they cross-fade into each other.
            AnimatedContent(
                targetState = query.isNotBlank(),
                transitionSpec = {
                    val fade = fadeIn(motion.appear(afterVanish = true))
                    val enter = if (motion.still) fade else fade + slideInVertically(motion.appear(afterVanish = true)) { it / 14 }
                    enter togetherWith fadeOut(motion.vanish()) using SizeTransform(clip = false)
                },
                label = "searchPanelState",
            ) { hasQuery ->
                if (hasQuery) {
                    SettingsSearchResults(
                        query, submitted, vm, state.value, appearance, notif,
                        limit = if (keyboardUp) 6 else Int.MAX_VALUE,
                        hazeState = hazeState,
                        onPick = { text, run -> query = text; if (run) submitted = text },
                        modifier = panel,
                        contentPadding = panelPadding,
                    )
                } else {
                    SearchSuggestions(state.value, panel, compact = keyboardUp, tight = tight, hazeState = hazeState, contentPadding = panelPadding) { picked, run ->
                        query = picked
                        if (run) submitted = picked
                    }
                }
            }
            // Edge fades: rows dissolve into the frost as they scroll behind the top strip and the search bar.
            Box(
                Modifier.fillMaxWidth().height(fadeH).align(Alignment.TopCenter)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(frostVeil, androidx.compose.ui.graphics.Color.Transparent))),
            )
            Box(
                Modifier.fillMaxWidth().height(fadeH).align(Alignment.BottomCenter)
                    .padding(bottom = barH + barEdge + bottomInset)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color.Transparent, frostVeil))),
            )
            }
            }
            }
        }

        // Placed and sized through the same springs as the search element: it grows out of a bubble in its own corner, travels with
        // the row, and shrinks back into the bubble when Settings is left.
        val mirroredRow = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        // Settings' column while riding: its width, and its left edge now (read in layout only).
        val rideW = screenW / rideColumns
        val rideRow = com.bloo.uicommon.searchRowGeometry(rideW, settingsModeTabNaturalWidth(), GapRow, pillLabelW)
        val rideLeft: () -> Dp = {
            val c = ridingColumn?.invoke() ?: rideColumns.toFloat()
            rideW * if (rtl) rideColumns - 1 - c else c
        }
        val tabRow = if (riding) rideRow else row
        val tabWidth = if (flipCover) {
            minOf(settingsModeTabNaturalWidth(), freeBeside - com.bloo.uicommon.BlooSize.SearchEdge - GapRow)
        } else {
            minOf(settingsModeTabNaturalWidth(), tabRow.tabWidth)
        }
        val tabLeft = if (riding) com.bloo.uicommon.BlooSize.Zero else laneLeft
        val tabLane = if (riding) rideW else laneW
        // On a flip cover the tab sits in the free strip: its outer edge a margin in from the side away from the lenses, at the bottom.
        val tabFromRight = if (flipCover) !cameraRight else !mirroredRow
        val tabBox = rememberChromeBox(
            x = when {
                flipCover -> if (cameraRight) com.bloo.uicommon.BlooSize.SearchEdge else screenW - com.bloo.uicommon.BlooSize.SearchEdge
                mirroredRow -> tabLeft + tabRow.sideInset
                else -> tabLeft + tabLane - tabRow.sideInset
            },
            // The bottom of the strip: only the navigation bar below it, not the camera's own inset, which the strip is beside.
            y = maxHeight - com.bloo.uicommon.BlooSize.SearchEdge - if (flipCover) barsInset else rowBottom,
            width = tabWidth,
            height = com.bloo.uicommon.BlooSize.ChromeBar,
        )
        // Up from below the edge, as the search bar rises when the lock lifts; riding, it comes up with Settings' column.
        val tabRise = androidx.compose.animation.core.animateFloatAsState(
            // Also up while riding on a settled Settings page, so losing the second column does not drop the tab and raise it again.
            if (onSettings && !open) 1f else 0f, BlooMotion.current.cross(), label = "modeTabRise",
        )
        val tabPresence: () -> Float = { if (riding) rideShown.value else tabRise.value }
        val tabShown by remember(riding, rideShown) { derivedStateOf { tabPresence() > TabGone } }
        if (settingsRow || tabShown) {
            val mode by vm.settingsMode.collectAsStateWithLifecycle()
            SettingsModeTab(
                settingsMode = mode,
                onSettingsModeChange = { vm.setSettingsMode(it) },
                maxWidth = if (flipCover) tabWidth else tabRow.tabWidth,
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.TopStart)
                    // A layout offset, not a layer: the glass samples what is behind it by layout position.
                    .offset {
                        val below = (screenH - (tabBox.y.value - tabBox.height.value)).roundToPx()
                        val ride = if (riding) rideLeft().roundToPx() * (if (mirroredRow) -1 else 1) else 0
                        val across = ride + ((tabAcrossFrom - ride) * handover.value).roundToInt()
                        tabAcross[0] = across
                        IntOffset(across, (below * (1f - tabPresence().coerceIn(0f, 1f))).roundToInt())
                    }
                    .chromeCorner(tabBox, fromRight = tabFromRight, mirrored = mirroredRow, screenWidth = maxWidth),
            )
        }
        val ride = if (riding) {
            SearchRide(
                progress = { rideShown.value },
                // The pill takes the row's start side, the tab its end.
                x = { rideLeft() + if (rtl) rideW - rideRow.sideInset - rideRow.pillWidth else rideRow.sideInset },
                width = { rideRow.pillWidth },
            )
        } else {
            null
        }
        val ridePill by remember(riding, rideShown) { derivedStateOf { riding && rideShown.value > RidePillAt } }

        SearchElement(
            form = if (flipCover) SearchForm.BUBBLE else form,
            shownForm = when {
                flipCover -> SearchForm.BUBBLE
                ridePill && rideRow.pillLabelled -> SearchForm.PILL
                else -> form
            },
            ride = ride,
            handover = handover.asState(),
            height = barH,
            edge = barEdge,
            // The mode tab takes the end side (the thumb side); the search bubble takes the start side.
            dock = when {
                flipCover -> if (cameraRight) SearchDock.RIGHT else SearchDock.LEFT
                settingsRow -> if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) SearchDock.RIGHT else SearchDock.LEFT
                else -> dock
            },
            pinned = settingsRow || flipCover,
            rowInset = if (flipCover) com.bloo.uicommon.BlooSize.SearchEdge else row.sideInset,
            query = query,
            focused = focused,
            laneLeft = laneLeft,
            containerWidth = laneW,
            screenWidth = maxWidth,
            containerHeight = maxHeight,
            bottomInset = rowBottom,
            barWidth = barW,
            pillWidth = if (flipCover) com.bloo.uicommon.BlooSize.ChromeBar else if (settingsRow) row.pillWidth else minOf(com.bloo.uicommon.BlooSize.SearchPillWidth, barW),
            onQueryChange = { query = it },
            onFocusChange = { focused = it },
            onSubmit = { submitted = query },
            onDockChange = { next ->
                dockName = next.name
                vm.setSearchBubblePosition(next.xFrac, 1f)
                haptics?.click()
            },
            hazeState = hazeState,
        )
    }
}

/**
 * The one search element. Owns all of its own motion (drag, position, size) and writes only its
 * RESTING rect to [LocalSearchAnchor] so the toasts and page spacers agree with it without either
 * side observing a layout pass. It is the floating button (bubble), the settings pill, and the open
 * bar as one morphing node.
 */
@Composable
private fun BoxScope.SearchElement(
    /** The shape whose resting place the element keeps, and [shownForm] the one drawn (they differ only while riding). */
    form: SearchForm,
    shownForm: SearchForm,
    /** 1 as the ride starts or ends, easing to 0: how much of where the element just was is still in where it is. */
    handover: androidx.compose.runtime.State<Float>,
    height: Dp,
    edge: Dp,
    dock: SearchDock,
    pinned: Boolean,
    rowInset: Dp,
    query: String,
    focused: Boolean,
    /** The stretch the element may use: from [laneLeft], [containerWidth] wide, of a window [screenWidth] wide. */
    laneLeft: Dp,
    containerWidth: Dp,
    screenWidth: Dp,
    containerHeight: Dp,
    bottomInset: Dp,
    barWidth: Dp,
    pillWidth: Dp,
    onQueryChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
    onDockChange: (SearchDock) -> Unit,
    hazeState: HazeState?,
    /** Riding with Settings' column: where the pill goes beside it, and how much of the way it is (see [SettingsTrack]). */
    ride: SearchRide? = null,
) {
    val mirrored = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val bubble = com.bloo.uicommon.BlooSize.ChromeBar
    val targetW = when (form) {
        SearchForm.BAR -> barWidth
        SearchForm.PILL -> pillWidth
        SearchForm.BUBBLE -> bubble
    }
    val targetH = height

    // Resting position (top-left) for the current form/dock.
    val minX = com.bloo.uicommon.BlooSize.SearchEdge
    val maxX = (containerWidth - bubble - com.bloo.uicommon.BlooSize.SearchEdge).coerceAtLeast(com.bloo.uicommon.BlooSize.SearchEdge)
    val bubbleX = if (dock == SearchDock.LEFT) minX else maxX
    // How far right a drag may take the element's left edge: by ITS width. The pill is wider than the bubble, and
    // clamping it by the bubble's width let its right edge be dragged off the screen.
    val dragMaxX = (containerWidth - (if (form == SearchForm.PILL) pillWidth else bubble) - com.bloo.uicommon.BlooSize.SearchEdge).coerceAtLeast(minX)
    val bubbleY = (containerHeight - bubble - com.bloo.uicommon.BlooSize.SearchEdge - bottomInset).coerceAtLeast(com.bloo.uicommon.BlooSize.SearchEdge)
    // Pinned in Settings' bottom row, the pill takes the row's start end rather than the centre.
    val barX = if (pinned) (if (dock == SearchDock.LEFT) rowInset else containerWidth - targetW - rowInset) else (containerWidth - targetW) / 2
    val barY = containerHeight - targetH - edge - bottomInset
    val restX = laneLeft + if (form == SearchForm.BUBBLE && !pinned) bubbleX else barX
    val restY = if (form == SearchForm.BUBBLE) bubbleY else barY

    // Drag: a plain float written straight from the gesture, local to this element.
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(Float.NaN) }
    var lastDx by remember { mutableFloatStateOf(0f) }

    // The shared floating-chrome motion (see FloatingChrome): the same springs the Simple/Advanced tab moves on.
    val targetX = if (dragging && !dragX.isNaN()) dragX.dp.coerceIn(laneLeft + minX, laneLeft + dragMaxX) else restX
    val box = rememberChromeBox(targetX, restY, targetW, targetH, following = dragging)
    val h = box.height
    // Riding, part-way between its own place and the pill's beside Settings' column, as far as that column is on screen.
    val restRideY = containerHeight - targetH - edge - bottomInset
    // Left, top and width as last drawn, and as they were when the ride last started or ended.
    val last = remember { floatArrayOf(Float.NaN, Float.NaN, Float.NaN) }
    val from = remember(handover) { last.copyOf() }
    fun eased(target: Dp, i: Int): Dp {
        val t = handover.value
        val v = if (t > 0f && !from[i].isNaN()) androidx.compose.ui.unit.lerp(target, from[i].dp, t) else target
        last[i] = v.value
        return v
    }
    val wNow: () -> Dp = { eased(ride?.let { androidx.compose.ui.unit.lerp(box.width.value, it.width(), it.progress()) } ?: box.width.value, 2) }
    val xNow: () -> Dp = { eased(ride?.let { androidx.compose.ui.unit.lerp(box.x.value, it.x(), it.progress()) } ?: box.x.value, 0) }
    val yNow: () -> Dp = { eased(ride?.let { androidx.compose.ui.unit.lerp(box.y.value, restRideY, it.progress()) } ?: box.y.value, 1) }

    // Publish only the RESTING rect to the shared anchor. Never the dragged position, so a drag
    // never invalidates anything that reads the anchor.
    val anchor = LocalSearchAnchor.current
    val density = LocalDensity.current
    DisposableEffect(anchor) { onDispose { anchor.publish(null, dock) } }
    SideEffect {
        // Beside a Settings column, toasts lift above the pill where it is shown.
        if (ride != null && shownForm == SearchForm.PILL) {
            with(density) {
                anchor.publish(Rect(ride.x().toPx(), restRideY.toPx(), (ride.x() + ride.width()).toPx(), (restRideY + targetH).toPx()), SearchDock.CENTER)
            }
            return@SideEffect
        }
        // Pinned beside the mode tab, the whole row is published: it is centred, so toasts lift above it
        // instead of slotting beside the pill and over the tab.
        val left = with(density) { (if (pinned) laneLeft + rowInset else restX).toPx() }
        val top = with(density) { restY.toPx() }
        val right = with(density) { (if (pinned) laneLeft + containerWidth - rowInset else restX + targetW).toPx() }
        val bottom = top + with(density) { targetH.toPx() }
        anchor.publish(Rect(left, top, right, bottom), SearchDock.CENTER)
    }

    SearchPill(
        query = query,
        focused = focused,
        form = shownForm,
        width = { wNow() },
        height = { h.value },
        onQueryChange = onQueryChange,
        onFocusChange = onFocusChange,
        onSubmit = onSubmit,
        onDrag = if ((form == SearchForm.BUBBLE || form == SearchForm.PILL) && !pinned && !(ride != null && shownForm != form)) {
            { dx, _ ->
                dragX = ((if (dragX.isNaN()) box.x.value else dragX.dp) + dx).coerceIn(laneLeft + minX, laneLeft + dragMaxX).value
                lastDx = dx.value
            }
        } else null,
        onDragStart = {
            dragging = true
            dragX = Float.NaN
            lastDx = 0f
        },
        onDragEnd = {
            val widthNow = if (form == SearchForm.PILL) pillWidth else bubble
            val center = (if (dragX.isNaN()) box.x.value else dragX.dp) + widthNow / 2
            onDockChange(SearchDock.landing(((center - laneLeft) / containerWidth).coerceIn(0f, 1f), lastDx, dock))
            dragX = Float.NaN
            dragging = false
        },
        // Positions are absolute (left edge from the left of the screen); offset() and TopStart both flip in a mirrored layout,
        // so convert to the distance from the right edge there.
        modifier = Modifier.align(Alignment.TopStart).offset {
            val left = xNow().roundToPx()
            IntOffset(if (mirrored) screenWidth.roundToPx() - left - wNow().roundToPx() else left, yNow().roundToPx())
        }.testTag("search"),
        hazeState = hazeState,
    )
}

/** Beside a Settings column riding on screen: the pill's place, width and row, and how far toward it the element is. */
private class SearchRide(val progress: () -> Float, val x: () -> Dp, val width: () -> Dp)

/** The narrowest strip beside a cover screen's lenses the mode tab fits in. */
private val FlipStripMin = androidx.compose.ui.unit.Dp(150f)

/** Past this much of Settings' column on screen the element shows as a pill. */
private const val RidePillAt = 0.5f

/** Below this much presence the mode tab is taken out of the tree. */
private const val TabGone = 0.01f
