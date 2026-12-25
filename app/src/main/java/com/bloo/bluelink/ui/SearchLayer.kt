package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.appHazeEffect

import com.bloo.uicommon.noRippleClickable

import com.bloo.uicommon.LocalSearchAnchor

import com.bloo.uicommon.SearchDock

import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import com.bloo.uicommon.lowPowerBounce
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.MotionMedium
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
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.union(WindowInsets.ime)
        .asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // A cover screen or a short window with the keyboard up: the bar and its spacing shrink so results stay in view.
        val tight = open && keyboardUp && maxHeight - topInset - bottomInset < com.bloo.uicommon.BlooSize.SearchTightHeight
        val barH = if (tight) com.bloo.uicommon.ButtonTargetHeight else com.bloo.uicommon.BlooSize.ChromeBar
        val barEdge = if (tight) com.bloo.uicommon.GapHairline else com.bloo.uicommon.BlooSize.SearchEdge
        val fadeH = if (tight) GapRow else com.bloo.uicommon.BlooSize.SearchFadeHeight
        val barW = minOf(maxWidth - com.bloo.uicommon.BlooSize.SearchEdge * 2, com.bloo.uicommon.BlooSize.SearchBarMaxWidth)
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
        val row = com.bloo.uicommon.searchRowGeometry(maxWidth, settingsModeTabNaturalWidth(), GapRow, pillLabelW)
        if (settingsRow && !row.pillLabelled) form = SearchForm.BUBBLE
        // Which absolute side the mode tab lives on (its end edge), for the direction it slides in from.
        val edgeSign = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1 else 1
        // Restore the persisted dock once.
        LaunchedEffect(Unit) {
            vm.searchBubblePosition()?.let { (xFrac, _) -> dockName = SearchDock.fromFrac(xFrac).name }
        }

        val frostScrim = hazeState != null && canBlurBackdrops()
        // Dismiss scrim, below the element so it never eats the element's taps.
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec<Float>()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec<Float>()),
        ) {
            // The whole search interface sits on ONE uniform frost: a full blur of the page plus an even veil of the theme's own
            // surface, so whatever is behind (pebbles, photos, the aurora) is softened the same everywhere and the pills read
            // cleanly on top of it. Without the blur (older phones, battery saver) the veil alone is denser.
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (frostScrim) Modifier.appHazeEffect(hazeState) else Modifier)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = if (frostScrim) com.bloo.uicommon.BlooGlass.SearchScrimFrosted else com.bloo.uicommon.BlooGlass.SearchScrimSolid))
                    .noRippleClickable { query = ""; focused = false },
            )
        }

        // Results anchored to the bottom (the element is bottom-centre while open). Every result is its own floating
        // pill (see SearchPills.kt); there is no panel.
        AnimatedVisibility(
            visible = open,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec<Float>()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec<Float>()),
            modifier = Modifier.fillMaxSize(),
        ) {
            val frostVeil = MaterialTheme.colorScheme.surface.copy(alpha = if (frostScrim) com.bloo.uicommon.BlooGlass.SearchScrimFrosted else com.bloo.uicommon.BlooGlass.SearchScrimSolid)
            val panelPadding = androidx.compose.foundation.layout.PaddingValues(
                top = topInset + if (tight) com.bloo.uicommon.GapHairline else GapSection,
                bottom = barH + barEdge + bottomInset + if (tight) com.bloo.uicommon.GapHairline else GapRow,
            )
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.width(barW).fillMaxHeight()) {
                val panel = Modifier.fillMaxSize()
            // Suggestions and results are two states of one list: they cross-fade into each other.
            AnimatedContent(
                targetState = query.isNotBlank(),
                transitionSpec = {
                    (fadeIn(tween(MotionMedium, delayMillis = com.bloo.uicommon.MotionFast)) +
                        slideInVertically(tween(MotionMedium, delayMillis = com.bloo.uicommon.MotionFast)) { it / 14 }) togetherWith
                        fadeOut(tween(com.bloo.uicommon.MotionFast)) using SizeTransform(clip = false)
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

        AnimatedVisibility(
            visible = settingsRow,
            // Grows out of its own bottom corner on the app's one bounce (the search morph's spring), sliding a short
            // way in from its edge as it fades up. It leaves the same way, quicker and without the bounce.
            enter = slideInHorizontally(tween(MotionMedium)) { full -> (full * com.bloo.uicommon.MotionTabSlideFraction).toInt() * edgeSign } +
                scaleIn(com.bloo.uicommon.lowPowerBounce(Spring.StiffnessLow), initialScale = com.bloo.uicommon.MotionPopScale, transformOrigin = TransformOrigin(if (edgeSign > 0) 1f else 0f, 1f)) +
                fadeIn(tween(MotionMedium)),
            exit = slideOutHorizontally(tween(com.bloo.uicommon.MotionFast)) { full -> (full * com.bloo.uicommon.MotionTabSlideFraction).toInt() * edgeSign } +
                scaleOut(tween(com.bloo.uicommon.MotionFast), targetScale = com.bloo.uicommon.MotionExitScale, transformOrigin = TransformOrigin(if (edgeSign > 0) 1f else 0f, 1f)) +
                fadeOut(tween(com.bloo.uicommon.MotionFast)),
            modifier = Modifier.align(Alignment.BottomEnd)
                .padding(end = row.sideInset, bottom = com.bloo.uicommon.BlooSize.SearchEdge + bottomInset),
        ) {
            val mode by vm.settingsMode.collectAsStateWithLifecycle()
            SettingsModeTab(
                settingsMode = mode,
                onSettingsModeChange = { vm.setSettingsMode(it) },
                maxWidth = row.tabWidth,
                hazeState = hazeState,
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
            containerWidth = maxWidth,
            containerHeight = maxHeight,
            bottomInset = bottomInset,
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
    containerWidth: Dp,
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
    val restX = if (form == SearchForm.BUBBLE && !pinned) bubbleX else barX
    val restY = if (form == SearchForm.BUBBLE) bubbleY else barY

    // Drag: a plain float written straight from the gesture, local to this element.
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(Float.NaN) }
    var lastDx by remember { mutableFloatStateOf(0f) }

    // The springs are read in layout/draw lambdas, never here, so morphs and drags don't recompose the pill.
    // SIZE overshoots a little; POSITION is bouncier so the edge-snap reads as landing.
    val sizeSpec = lowPowerBounce<Dp>(stiffness = Spring.StiffnessLow)
    val w = animateDpAsState(targetW, sizeSpec, label = "searchW")
    val h = animateDpAsState(targetH, sizeSpec, label = "searchH")
    // A spring is wrong for a drag (it trails the finger); position snaps 1:1 while the finger is
    // down.
    val posSpec = if (dragging) snap<Dp>() else {
        lowPowerBounce<Dp>(stiffness = Spring.StiffnessLow)
    }
    val targetX = if (dragging && !dragX.isNaN()) dragX.dp.coerceIn(minX, dragMaxX) else restX
    val x = animateDpAsState(targetX, posSpec, label = "searchX")
    val y = animateDpAsState(restY, posSpec, label = "searchY")

    // Publish only the RESTING rect to the shared anchor. Never the dragged position, so a drag
    // never invalidates anything that reads the anchor.
    val anchor = LocalSearchAnchor.current
    val density = LocalDensity.current
    DisposableEffect(anchor) { onDispose { anchor.publish(null, dock) } }
    SideEffect {
        // Pinned beside the mode tab, the whole row is published: it is centred, so toasts lift above it
        // instead of slotting beside the pill and over the tab.
        val left = with(density) { (if (pinned) rowInset else restX).toPx() }
        val top = with(density) { restY.toPx() }
        val right = with(density) { (if (pinned) containerWidth - rowInset else restX + targetW).toPx() }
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
                dragX = ((if (dragX.isNaN()) x.value else dragX.dp) + dx).coerceIn(minX, dragMaxX).value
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
            onDockChange(SearchDock.landing((center / containerWidth).coerceIn(0f, 1f), lastDx, dock))
            dragX = Float.NaN
            dragging = false
        },
        // Positions are absolute (left edge from the left of the screen); offset() and TopStart both flip in a mirrored layout,
        // so convert to the distance from the right edge there.
        modifier = Modifier.align(Alignment.TopStart).offset {
            val left = x.value.roundToPx()
            IntOffset(if (mirrored) containerWidth.roundToPx() - left - w.value.roundToPx() else left, y.value.roundToPx())
        },
        hazeState = hazeState,
    )
}
