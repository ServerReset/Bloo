package com.bloo.bluelink.ui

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

import androidx.compose.ui.graphics.TransformOrigin
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.statusBars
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
        var form = searchFormFor(open, onSettings, dock)
        val settingsRow = onSettings && !open
        // Settings' bottom row, closed: the search pill and the mode tab, side by side (see searchRowGeometry).
        // Open, the bar takes over and the tab leaves. Worked out on every screen, so the leaving tab keeps its width.
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val word = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.searchWord
        val wordStyle = MaterialTheme.typography.bodyLarge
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
        val span = vm.settingsSpan.collectAsStateWithLifecycle().value.takeIf { onSettings }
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
        val laneLeft = if (column || open) stageLeft else with(LocalDensity.current) { lane.left.toDp() }
        val laneW = if (column || open) stageW else with(LocalDensity.current) { lane.width.toDp() }
        val barW = minOf(stageW - com.bloo.uicommon.BlooSize.SearchEdge * 2, com.bloo.uicommon.BlooSize.SearchBarMaxWidth)
        val rowBottom = if (open) bottomInset else with(LocalDensity.current) { lane.bottom.toDp() }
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
        val tabWidth = minOf(settingsModeTabNaturalWidth(), row.tabWidth)
        val tabBox = rememberChromeBox(
            x = if (mirroredRow) laneLeft + row.sideInset else laneLeft + laneW - row.sideInset,
            y = maxHeight - com.bloo.uicommon.BlooSize.SearchEdge - rowBottom,
            width = if (settingsRow) tabWidth else com.bloo.uicommon.BlooSize.ChromeBar,
            height = com.bloo.uicommon.BlooSize.ChromeBar,
        )
        val tabPresence = androidx.compose.animation.core.animateFloatAsState(
            if (settingsRow) 1f else 0f, BlooMotion.current.arrive(), label = "modeTabPresence",
        )
        val tabShown by remember { derivedStateOf { tabPresence.value > TabGone } }
        if (settingsRow || tabShown) {
            val mode by vm.settingsMode.collectAsStateWithLifecycle()
            SettingsModeTab(
                settingsMode = mode,
                onSettingsModeChange = { vm.setSettingsMode(it) },
                maxWidth = row.tabWidth,
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.TopStart)
                    .chromeCorner(tabBox, fromRight = !mirroredRow, mirrored = mirroredRow, screenWidth = maxWidth)
                    .graphicsLayer { alpha = tabPresence.value.coerceIn(0f, 1f) },
            )
        }

        SearchElement(
            form = form,
            height = barH,
            edge = barEdge,
            // The mode tab takes the end side (the thumb side); the search bubble takes the start side.
            dock = if (settingsRow) {
                if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) SearchDock.RIGHT else SearchDock.LEFT
            } else dock,
            pinned = settingsRow,
            rowInset = row.sideInset,
            query = query,
            focused = focused,
            laneLeft = laneLeft,
            containerWidth = laneW,
            screenWidth = maxWidth,
            containerHeight = maxHeight,
            bottomInset = rowBottom,
            barWidth = barW,
            pillWidth = if (settingsRow) row.pillWidth else minOf(com.bloo.uicommon.BlooSize.SearchPillWidth, barW),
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
    form: SearchForm,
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
    val w = box.width
    val h = box.height
    val x = box.x
    val y = box.y

    // Publish only the RESTING rect to the shared anchor. Never the dragged position, so a drag
    // never invalidates anything that reads the anchor.
    val anchor = LocalSearchAnchor.current
    val density = LocalDensity.current
    DisposableEffect(anchor) { onDispose { anchor.publish(null, dock) } }
    SideEffect {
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
        form = form,
        width = { w.value },
        height = { h.value },
        onQueryChange = onQueryChange,
        onFocusChange = onFocusChange,
        onSubmit = onSubmit,
        onDrag = if ((form == SearchForm.BUBBLE || form == SearchForm.PILL) && !pinned) {
            { dx, _ ->
                dragX = ((if (dragX.isNaN()) x.value else dragX.dp) + dx).coerceIn(laneLeft + minX, laneLeft + dragMaxX).value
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
            val center = (if (dragX.isNaN()) x.value else dragX.dp) + widthNow / 2
            onDockChange(SearchDock.landing(((center - laneLeft) / containerWidth).coerceIn(0f, 1f), lastDx, dock))
            dragX = Float.NaN
            dragging = false
        },
        // Positions are absolute (left edge from the left of the screen); offset() and TopStart both flip in a mirrored layout,
        // so convert to the distance from the right edge there.
        modifier = Modifier.align(Alignment.TopStart).offset {
            val left = x.value.roundToPx()
            IntOffset(if (mirrored) screenWidth.roundToPx() - left - w.value.roundToPx() else left, y.value.roundToPx())
        },
        hazeState = hazeState,
    )
}

/** Below this much presence the mode tab is taken out of the tree. */
private const val TabGone = 0.01f
