package com.bloo.bluelink.ui

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow
import com.bloo.bluelink.data.Powertrain

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.LocalPebbleFloating

import com.bloo.uicommon.cullOffscreenDraw

import com.bloo.uicommon.LocalHotSeatDrag

import com.bloo.uicommon.glassEdgeFocus
import com.bloo.uicommon.LocalPagerIdle
import com.bloo.uicommon.awaitIdle


import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.Spring
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.calmSpring
import com.bloo.uicommon.ReorderableRows
import com.bloo.uicommon.mergeShownOrder
import com.bloo.uicommon.rememberDisplayedItems
import com.bloo.bluelink.data.AppLog
import com.bloo.uicommon.LocalHaptics

private const val DropZoneRestoreDelayMs = 1500L

/**
 * The reorderable pebble stack for a car. With [pinHotspot] (the wide [ExpandedCar]), "controls" and any
 * secondary pin are left to [HotspotSlot]; a one-column car passes false so they flow in at their
 * [DEFAULT_SECTIONS] position.
 */
@Composable
internal fun PebbleList(
    v: Vehicle,
    state: State<UiState>,
    vm: AppViewModel,
    scroll: ScrollState,
    exclude: Set<String> = emptySet(),
    pinHotspot: Boolean = true,
    /** Whether the hot seat has the controls: with [swapControls] it takes them before the rest of the change (see [ExpandedCar]). */
    controlsSeated: Boolean = pinHotspot,
    /** The controls lie in the same place here and in the seat, so they come and go at once, with no row closing up. */
    swapControls: Boolean = false,
) {
    // These three come from their own flows now: the pebble stack is the hottest aggregate reader,
    // and a status or settings change must not re-read UiState for the order, the pin or the folds.
    val sectionOrdersNow by vm.sectionOrders.collectAsStateWithLifecycle()
    val hotspotNow by vm.hotspotSections.collectAsStateWithLifecycle()
    // Derived, so the stack invalidates only when the resulting LIST differs, not on every emission.
    val allSections by remember(v.vin, sectionOrdersNow) {
        derivedStateOf { sectionOrdersNow[v.vin] ?: com.bloo.bluelink.data.DEFAULT_SECTIONS }
    }
    // Powertrain and head unit from their flows: this filter runs for every pebble list.
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val unitsNow by vm.headUnitChoices.collectAsStateWithLifecycle()
    val sections by remember(v.vin, exclude, allSections, powerNow, unitsNow) {
        derivedStateOf {
            val sel = state.value
            allSections.filter { it !in exclude && sel.isSectionAvailable(v, it, powerNow, unitsNow) }
        }
    }
    // Pinned pebbles stay in the list but are collapsed to zero height here (the list's own layout
    // adds no gap around a zero-height row); the hot seat renders them. Keeping them in the list is
    // what lets the RELEASE fly the dragged node into the slot before the pin commits.
    val pinned by remember(v.vin, pinHotspot, controlsSeated, hotspotNow) {
        derivedStateOf {
            setOfNotNull(if (controlsSeated) "controls" else null, if (pinHotspot) hotspotNow[v.vin] else null)
        }
    }
    val hotDrag = if (pinHotspot) LocalHotSeatDrag.current else null
    val haptics = LocalHaptics.current
    // The unpin commit removes the flying overlay (and its scope), so the list clears the flag itself
    // once the section has left the pinned set.
    val returningNow = hotDrag?.returning
    LaunchedEffect(returningNow, pinned) {
        if (returningNow != null && returningNow !in pinned) hotDrag.returning = null
    }
    val pendingNow = hotDrag?.pendingPin
    LaunchedEffect(pendingNow, pinned) {
        if (pendingNow == null) return@LaunchedEffect
        if (pendingNow in pinned) {
            hotDrag.pendingPin = null
        } else {
            // A drop that was never committed must not leave the drop zone hidden.
            delay(DropZoneRestoreDelayMs)
            hotDrag.pendingPin = null
        }
    }
    // PERF: each pager page composes this stack; composing every pebble eagerly on the fling-settle frame is the
    // biggest car-swipe cost.
    val filledSections = remember(v.vin) { mutableStateSetOf<String>() }
    val pagerIdle = com.bloo.uicommon.LocalPagerIdle.current
    val pageLive = LocalPageLive.current
    val eagerCount = com.bloo.uicommon.PerfOverrides.eagerPebbles
    val estimatePx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.PagerDefaultEstimate.roundToPx() }
    LaunchedEffect(v.vin, sections) {
        // The rest fill one per frame in list order once the pager is idle. A page at the side only fills what its first
        // screenful holds; the rest waits until it is the one shown. A filled pebble is never taken out again. The time to
        // fill is logged ("page-fill") so completion speed stays read off a report, not felt.
        val order = sections.toList()
        var startedAt = 0L
        var filled = 0
        for (i in eagerCount.coerceAtLeast(0) until order.size) {
            if (order[i] in filledSections) continue
            val inReach = {
                pageLive?.value != false ||
                    pebbleInReach(i, { PebbleHeights.of(v.vin, order[it]) }, estimatePx, scroll.value + scroll.viewportSize)
            }
            if (!inReach()) {
                snapshotFlow { inReach() }.first { it }
                startedAt = 0L
            }
            pagerIdle.awaitIdle()
            if (startedAt == 0L) startedAt = android.os.SystemClock.uptimeMillis()
            // One shared budget across every composed page, so preloaded neighbours cannot all
            // compose a pebble in the same frame: wait for a frame with room instead.
            var frame = withFrameNanos { it }
            while (!com.bloo.uicommon.sharedFillBudget.claim(frame)) frame = withFrameNanos { it }
            filledSections.add(order[i])
            filled++
        }
        if (filled > 0) {
            com.bloo.bluelink.perf.PerfMonitor.event("page-fill", "$filled pebbles filled in ${android.os.SystemClock.uptimeMillis() - startedAt} ms")
        }
    }
    val eager = remember(sections) { sections.take(eagerCount).toSet() }
    // Pebbles that just left (advanced to simple mode) stay in the list while their row shrinks and fades, then drop out.
    val displayed = rememberDisplayedItems(sections, v.vin)
    // False until the column has composed once: rows that arrive after that (simple to advanced mode)
    // grow in, rows of the first composition simply are there.
    // A plain cell, not snapshot state: rows read it only to seed their transition state, and a
    // state flip here invalidated every row's scope, recomposing the whole stack inside the
    // arriving page's first measure (Perfetto, launch + landing frames).
    val columnSettled = remember(v.vin) { booleanArrayOf(false) }
    LaunchedEffect(v.vin) { columnSettled[0] = true }
    val density = LocalDensity.current
    val lag = LocalReflowLag.current
    val reflowRows = LocalReflowRows.current
    ReorderableRows(
        items = displayed,
        keyOf = { it },
        autoScroll = scroll,
        // Only the full-screen view lets a pebble be carried sideways (to the hot seat); in the
        // grid/single column it reorders vertically only.
        allowHorizontalDrag = pinHotspot,
        onReorder = { newVisible ->
            // Excluded pebbles (the pinned hot-spot ones, summary, hidden) keep their slots.
            val full = (allSections + com.bloo.bluelink.data.DEFAULT_SECTIONS).distinct()
            vm.setSectionOrder(v, mergeShownOrder(full, sections, newVisible))
        },
        // In the dual-column view, dragging a pebble onto the hot-spot slot pins it.
        onDragMove = hotDrag?.let { d ->
            { key, pointer -> d.section = key as String; d.pointer = pointer }
        },
        onDragRelease = hotDrag?.let { d ->
            { key ->
                val pin = d.overSlot
                d.section = null
                // Handled means "pin": record which key, so the fly-in target and the commit know. The
                // pin is committed only once the node has FLOWN into the slot (onDragReleaseCommit),
                // never at the drop point -- where it would hang in free space.
                d.pendingPin = if (pin) key as String else null
                pin
            }
        },
        dragReleaseTarget = hotDrag?.let { d -> { _ -> if (d.pendingPin != null) d.slotTopLeft else null } },
        onDragReleaseCommit = hotDrag?.let { d ->
            { _ ->
                d.pendingPin?.let { pinned ->
                    haptics?.heavy()
                    vm.setHotspot(v, pinned)
                }
                // pendingPin stays set until the pin shows up in state (cleared below), so the stack
                // row still sees "this is a pin" when it hides, and exits instantly instead of
                // shrinking as a ghost under the pebble that just landed.
            }
        },
        onDragCancel = hotDrag?.let { d ->
            { _ -> d.section = null; d.pendingPin = null }
        },
        onPickUp = { haptics?.click() },
        onSwap = { haptics?.tick() },
        // Hot/cold placement guidance: the closer the pebble is to a clean drop, the stronger the
        // pulse, so the hand is led to a good spot.
        onDragProximity = { haptics?.ramp(it) },
        onLanded = { haptics?.tick() },
        staggerInOnColdStart = true,
        introKey = v.vin,
    ) { section, itemDragHandle, isDragging ->
        // Register this row's slot in the STACK for the hot seat. The wrapper is composed for every
        // row (the AnimatedVisibility inside may render nothing), so a pinned row's slot stays live
        // even collapsed to zero -- the unpin flight targets exactly this point.
        Box(
            // Only where there is a hot seat to fly to (the full-screen view); elsewhere it is a no-op per row per scroll frame.
            (if (hotDrag != null) {
                Modifier.onGloballyPositioned { coords -> hotDrag.stackSlot[section] = coords.localToWindow(Offset.Zero) }
            } else {
                Modifier
            }).then(if (lag != null) Modifier.offset { IntOffset(0, lag(displayed.indexOf(section))) } else Modifier)
                .reflowRow(reflowRows, section) { displayed.indexOf(section) }
                .glassEdgeFocus().cullOffscreenDraw(),
        ) {
            if (swapControls && section == "controls" && section in pinned) return@Box
            val rowVisible = section in sections && (section !in pinned || hotDrag?.returning == section)
            val rowState = remember(section) { MutableTransitionState((!columnSettled[0] || swapControls && section == "controls") && rowVisible) }
            rowState.targetState = rowVisible
            AnimatedVisibility(
                visibleState = rowState,
                // Fade the row back in when a pinned pebble RETURNS (unpin). On PIN the row must
                // vanish INSTANTLY (exit = None): the dropped node has just FLOWN to the hot seat, so
                // a fade-out here would draw a second copy behind the flight.
                enter = fadeIn(tween(com.bloo.uicommon.MotionFast / 2)) + expandVertically(
                    expandFrom = Alignment.Top,
                    animationSpec = calmSpring(Spring.StiffnessMedium),
                ),
                exit = if (hotDrag?.pendingPin == section) {
                    ExitTransition.None
                } else {
                    shrinkVertically(calmSpring(Spring.StiffnessMedium)) + fadeOut(tween(com.bloo.uicommon.MotionFast))
                },
            ) {
                val ready by remember(section) {
                    derivedStateOf {
                        section in eager || section in filledSections
                    }
                }
                if (ready) {
                    // A pebble filled in after the swipe fades up instead of popping: a quarter-visible start, so the row never reads as a hole.
                    // One of the first (eager) ones is already there when its page arrives and does not fade. Read in the layer, so it
                    // recomposes nothing.
                    val reveal = remember(section) { androidx.compose.animation.core.Animatable(if (section in eager) 1f else 0.25f) }
                    LaunchedEffect(section) { if (reveal.value < 1f) reveal.animateTo(1f, tween(com.bloo.uicommon.MotionFast)) }
                    // Open but unseen while its pebble is still flying home; shown the frame it lands.
                    Box(
                        Modifier.graphicsLayer { alpha = (if (hotDrag?.returning == section) 0f else 1f) * reveal.value }
                            .onSizeChanged { PebbleHeights.record(v.vin, section, it.height) },
                    ) {
                        CompositionLocalProvider(LocalPebbleFloating provides isDragging) {
                            com.bloo.uicommon.Traced(section) { SinglePebble(section, v, state, vm, itemDragHandle) }
                        }
                    }
                } else {
                    // A row whose pebble isn't built yet. heightIn(min), not a fixed height, so large-font header text isn't clipped.
                    val estPx = PebbleHeights.of(v.vin, section)
                    Box(
                        Modifier.fillMaxWidth()
                            .then(if (estPx != null) Modifier.height(with(density) { estPx.toDp() }) else Modifier.heightIn(min = com.bloo.uicommon.BlooSize.Control))
                            // A quiet pill, not a hole: on a tall screen these rows ARE on screen for the
                            // length of a swipe, and an empty gap reads as broken.
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = com.bloo.uicommon.BlooAlpha.Wash), RoundedCornerShape((com.bloo.uicommon.BlooSize.Control / 2)))
                            .then(itemDragHandle),
                    )
                }
            }
        }
    }
}

/**
 * A UiState slice whose identity is the fields the row reads. Slices with equal [key] compare
 * equal, so Compose skips a pebble when none of its fields moved.
 */
internal class KeyedSlice(val state: UiState, private val key: Any?) {
    override fun equals(other: Any?): Boolean = other is KeyedSlice && key == other.key
    override fun hashCode(): Int = key?.hashCode() ?: 0
}

/**
 * Memoized slice of [state] keyed on exactly what the row reads (see [KeyedSlice]). [keys] builds
 * the key from the passed [UiState] so the read happens here, not in the caller's scope (which
 * would subscribe it to every emission). [contextKey] covers anything else the lambda closes over
 * (the car).
 */
/**
 * Last measured pebble heights (px), per car and section, process-wide so a page's placeholders start from the previous
 * visit's real heights. Per car: two cars' cards differ, and shared entries overwrote each other on every swipe.
 */
internal object PebbleHeights {
    private val heights = mutableMapOf<String, Int>()

    fun of(vin: String, section: String): Int? = heights["$vin|$section"]

    fun record(vin: String, section: String, heightPx: Int) {
        if (heightPx > 0) heights["$vin|$section"] = heightPx
    }
}

/** Whether the pebble at [index] starts within [limitPx] of the list's top; an unmeasured one counts as [estimatePx]. */
internal fun pebbleInReach(index: Int, heightOf: (Int) -> Int?, estimatePx: Int, limitPx: Int): Boolean =
    (0 until index).sumOf { heightOf(it) ?: estimatePx } <= limitPx

/** True while this pager page is one of those on screen at rest; null outside a pager, which counts as on screen. */
internal val LocalPageLive = androidx.compose.runtime.compositionLocalOf<State<Boolean>?> { null }

@Composable
internal fun stateSlice(state: State<UiState>, contextKey: Any?, keys: (UiState) -> Any?): UiState {
    // Diagnostic: which part of the slice changed, so a performance log names what keeps a pebble recomposing. Rate-limited per row.
    val lastKey = remember(contextKey) { arrayOfNulls<Any?>(1) }
    val lastLogAt = remember(contextKey) { longArrayOf(0L) }
    // Structural equality keeps the OLD slice while the key is unchanged; otherwise a row recomposing for another
    // reason hands its pebble a new UiState and the pebble's skip check fails.
    val slice by remember(state, contextKey) {
        derivedStateOf(androidx.compose.runtime.structuralEqualityPolicy()) {
            val s = state.value
            val key = keys(s)
            val before = lastKey[0]
            lastKey[0] = key
            if (before != null && before != key && System.currentTimeMillis() - lastLogAt[0] > 5_000L) {
                lastLogAt[0] = System.currentTimeMillis()
                val a = (before as? List<*>)
                val b = (key as? List<*>)
                val changed = if (a != null && b != null) a.indices.filter { a[it] != b.getOrNull(it) }.joinToString(",") else "key"
                AppLog.log("slice[$contextKey] changed: $changed")
            }
            KeyedSlice(s, key)
        }
    }
    return slice.state
}

/** Renders one pebble by section name (used by the list and the hot spot). */
@Composable
internal fun SinglePebble(section: String, v: Vehicle, state: State<UiState>, vm: AppViewModel, modifier: Modifier) {
    // From the status flow, not the aggregate: a status change no longer re-reads the whole UiState
    // here, and this one place feeds every pebble's status parameter.
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    val status = statuses[v.vin]
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val metric = LocalAppearance.current.metricDistance
    // Registered pebbles first; the legacy branches below cover the rest while they move over.
    PebbleRegistry.ensureDefaults()
    if (PebbleRegistry.content(section, PebbleContext(v, state, vm, modifier, status))) return
    // Unknown section: the same empty spacer the legacy fallback drew.
    Spacer(Modifier.fillMaxWidth())
}


/**
 * Skips this element's draw while it is wholly off the window (with a margin): a long car page composes every pebble, but only the ones
 * on screen are drawn, so the glass of the rest costs no draw operations. Layout and composition are unchanged, and the flag is read in
 * draw, so a scroll never recomposes the row.
 */
