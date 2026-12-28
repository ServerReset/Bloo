package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.LocalPebbleFloating

import com.bloo.uicommon.HotSeatDrag
import com.bloo.uicommon.LocalHotSeatDrag

import com.bloo.uicommon.LocalForceExpanded

import com.bloo.uicommon.GentleDamping

import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.LocalContentColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.zIndex
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.calmSpring
import com.bloo.uicommon.bounceSpring
import kotlinx.coroutines.launch
import com.bloo.uicommon.MorphButtonLabel
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapPage
import com.bloo.uicommon.LocalHaptics
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke

/** How far right the pinned pebble must be dragged before releasing unpins it. */

/**
 * The spring an unpinned pebble flies back into its stack slot on. Mirrors the ReorderableRows's own
 * drop-flight spec, so pinning and unpinning are the same motion in opposite directions.
 */
private val UnpinFlightProgressSpec = calmSpring<Float>(Spring.StiffnessMediumLow)

/**
 * The car-info column's "hot seat": the controls pebble pinned under the hero, plus a slot a second
 * pebble can be dragged into (the pin target is the whole column under the hero, [HotSeatDrag.zoneBottom]).
 *
 * The pinned pebble lives in the column and scrolls and turns with the page; while dragged out the column
 * draws above the stack ([HotSeatDrag.pinnedActive]). It is unpinned by long-press dragging it back toward
 * the stack. A pinned pebble is always expanded; unpinned, it returns to its stored state.
 */
@Composable
internal fun HotspotSlot(
    v: Vehicle,
    hotspots: List<String>,
    /** State SOURCE. Reading it here confines that to this slot. */
    stateSource: State<UiState>,
    vm: AppViewModel,
    /** Whether the second slot is there yet: it follows the controls once the page has its two columns. */
    open: Boolean = true,
) {
    // Derived, not `val state = stateSource.value`: a body read subscribes this whole dual-column
    // view to every UiState emission. The list compare below then makes an unrelated emission free.
    // Order, powertrain and head unit from their flows: this runs for the hot seat on every page.
    val sectionOrdersNow by vm.sectionOrders.collectAsStateWithLifecycle()
    val powerNow by vm.powertrains.collectAsStateWithLifecycle()
    val unitsNow by vm.headUnitChoices.collectAsStateWithLifecycle()
    val allAvailable by remember(v.vin, sectionOrdersNow, powerNow, unitsNow) {
        derivedStateOf {
            val state = stateSource.value
            (sectionOrdersNow[v.vin] ?: com.bloo.bluelink.data.DEFAULT_SECTIONS).filter {
                it != "summary" && state.isSectionAvailable(v, it, powerNow, unitsNow)
            }
        }
    }
    val hotDrag = LocalHotSeatDrag.current
    // Derived, so pointer moves during a drag recompose the seat only when the boolean flips.
    val hovered by remember(hotDrag) { derivedStateOf { hotDrag?.overSlot == true } }
    // A soft tick the moment a dragged pebble first crosses into the seat, so the drop is felt as
    // well as seen (the seat leans and the empty zone fills in the same beat).
    val haptics = LocalHaptics.current
    LaunchedEffect(hovered) { if (hovered) haptics?.tick() }

    // Primary slot pebble (defaults to "controls" with lights/horn); permanently pinned.
    val primaryPebble = hotspots.firstOrNull() ?: "controls"
    // Secondary slot pebble (if any).
    val secondaryPebble = hotspots.getOrNull(1)
    // Available pebbles not yet pinned.
    val unpinned = remember(primaryPebble, secondaryPebble, allAvailable) {
        allAvailable.filter { it != primaryPebble && it != secondaryPebble }
    }

    // The seat leans toward the finger while a dragged pebble is over it, then springs back.
    val seatScale by animateFloatAsState(
        targetValue = if (hovered) 1.015f else 1f,
        animationSpec = bounceSpring(stiffness = Spring.StiffnessLow),
        label = "hotSeatScale",
    )
    // No spacedBy: it still inserts gaps around a zero-height child. Each slot carries its own gap instead.
    Column(
        Modifier.fillMaxWidth().graphicsLayer { scaleX = seatScale; scaleY = seatScale },
    ) {
        // PRIMARY SLOT: always "controls" (lights/horn), hardcoded, no removal. Force-expanded.
        // Drawn above the second slot (zIndex) so the drop zone slides out from behind it.
        Box(Modifier.zIndex(1f)) {
            CompositionLocalProvider(LocalForceExpanded provides true) {
                SinglePebble(primaryPebble, v, stateSource, vm, Modifier)
            }
        }

        // SECOND SLOT: a reservation holding the second pinned pebble's space and reporting its position for the drop
        // target and flight home. It stays put; only the drop-zone CONTENT retreats.
        AnimatedVisibility(
            visible = open && (secondaryPebble != null || unpinned.isNotEmpty()),
            enter = fadeIn(tween(com.bloo.uicommon.MotionMedium)) + expandVertically(calmSpring(Spring.StiffnessMediumLow), expandFrom = Alignment.Top),
            exit = fadeOut(tween(com.bloo.uicommon.MotionFast)) + shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = spring(dampingRatio = GentleDamping, stiffness = Spring.StiffnessMedium),
            ),
        ) {
            Column {
                // The same gap the stack uses between pebbles, so the hot seat reads as the same
                // column of pebbles -- not two cards jammed together.
                Spacer(Modifier.height(GapGroup))
                Box(
                    Modifier.fillMaxWidth().heightIn(min = com.bloo.uicommon.BlooSize.Control)
                        .onGloballyPositioned {
                            hotDrag?.let { d ->
                                d.slotTopLeft = it.localToWindow(Offset.Zero)
                                d.slotSize = it.size
                            }
                        },
                ) {
                    // The pinned pebble lives IN the column, so it scrolls and turns with the page (see HotSeatDrag.pinnedActive).
                    if (secondaryPebble != null) PinnedPebble(v, stateSource, vm, secondaryPebble, hotDrag)
                    androidx.compose.animation.AnimatedVisibility(
                        // Retreats as soon as a released pebble starts flying in (pendingPin), not after it lands.
                        visible = secondaryPebble == null && hotDrag?.pendingPin == null,
                        enter = expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = bounceSpring(stiffness = Spring.StiffnessLow),
                        ),
                        exit = shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = spring(dampingRatio = GentleDamping, stiffness = Spring.StiffnessMedium),
                        ),
                    ) {
                        EmptyDropZone(hovered)
                    }
                }
            }
        }
    }
}

/**
 * The one pinned (secondary) pebble, in the hot seat's second slot. It is the only node for that pebble, so it is never
 * duplicated, and the column is drawn above the stack while it is dragged out, so it never slides behind it. Long-press and drag it right to unpin: it collapses back to the state it came from,
 * flies to its own slot in the stack, and only then commits the unpin.
 */
@Composable
internal fun PinnedPebble(v: Vehicle, stateSource: State<UiState>, vm: AppViewModel, section: String, hotDrag: HotSeatDrag?) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val unpinPx = with(LocalDensity.current) { com.bloo.uicommon.BlooSize.UnpinTravel.toPx() }
    // A pinned pebble is always open: it lives in the hot seat, so it stays expanded on every page the wearer swipes to. The
    // stored state (what it was in the stack) is only read to decide, on the way home, whether it folds back up.
    val storedExpanded = remember(v.vin, section) { stateSource.value.isPebbleExpanded(v.vin, section) }
    var revealed by remember(v.vin, section) { mutableStateOf(true) }
    var dragging by remember(section) { mutableStateOf(false) }
    val dragX = remember(section) { mutableFloatStateOf(0f) }
    val dragY = remember(section) { mutableFloatStateOf(0f) }
    val settleX = remember(section) { Animatable(0f) }
    val settleY = remember(section) { Animatable(0f) }
    // 0..1 flight progress toward the stack slot. The target is read LIVE every frame, so a column
    // that scrolls or reflows mid-flight cannot leave the pebble landing at a stale position.
    val flight = remember(section) { Animatable(0f) }
    var flightFrom by remember(section) { mutableStateOf(Offset.Zero) }
    var flying by remember(section) { mutableStateOf(false) }
    // One resolver for both axes: dragging follows the finger, flying lerps to the live slot, else settles.
    fun axis(drag: Float, settle: Float, from: Float, pick: (Offset) -> Float): Float {
        if (dragging) return drag
        val to = hotDrag?.stackSlot?.get(section)
        val seat = hotDrag?.slotTopLeft
        if (!flying || to == null || seat == null) return settle
        return from + (pick(to) - pick(seat) - from) * flight.value
    }
    val x by remember { derivedStateOf { axis(dragX.floatValue, settleX.value, flightFrom.x) { it.x } } }
    val y by remember { derivedStateOf { axis(dragY.floatValue, settleY.value, flightFrom.y) { it.y } } }
    // The stack the pebble goes back to is to the right of the seat, or to its left when the layout is mirrored.
    val towardStack = if (androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) -1f else 1f
    // Grows a little as you pick it up, and more once you have dragged it far enough that releasing
    // WILL unpin it -- so the drop is not a surprise.
    val pastUnpin = dragging && x * towardStack > unpinPx
    val pickScale by animateFloatAsState(
        when {
            !dragging -> 1f
            pastUnpin -> 1.08f
            else -> 1.04f
        },
        bounceSpring(stiffness = Spring.StiffnessLow),
        label = "pickScale",
    )
    fun release() {
        dragging = false
        val dx = dragX.floatValue
        val dy = dragY.floatValue
        if (dx * towardStack > unpinPx) {
            haptics?.heavy()
            // Collapse back, fly to its own slot in the stack, then commit the unpin, so it lands in the right place.
            if (!storedExpanded) revealed = false
            val from = hotDrag?.slotTopLeft
            val to = hotDrag?.stackSlot?.get(section)
            scope.launch {
                settleX.snapTo(dx)
                settleY.snapTo(dy)
                if (from != null && to != null) {
                    flightFrom = Offset(dx, dy)
                    flight.snapTo(0f)
                    flying = true
                    hotDrag.returning = section
                    flight.animateTo(1f, UnpinFlightProgressSpec)
                }
                vm.setHotspot(v, section)
            }
        } else {
            scope.launch {
                settleX.snapTo(dx)
                settleY.snapTo(dy)
                launch { settleX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                settleY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
            }
        }
    }
    // The column is drawn above the stack for as long as the pebble is dragged or flying, and its own drag state is the cue.
    LaunchedEffect(dragging, flying) { hotDrag?.pinnedActive = dragging || flying }
    DisposableEffect(hotDrag) { onDispose { hotDrag?.pinnedActive = false } }
    Box(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                translationX = x
                translationY = y
                scaleX = pickScale
                scaleY = pickScale
                // Scale about the CENTRE so the pick-up grows symmetrically; pickScale is back to 1.0 before an unpin flight lands.
                transformOrigin = TransformOrigin.Center
            }
            // Keyed on the direction too: release() is captured by the gesture, and it decides by direction.
            .pointerInput(section, towardStack) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true
                        dragX.floatValue = settleX.value
                        dragY.floatValue = settleY.value
                        haptics?.tick()
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragX.floatValue += amount.x
                        dragY.floatValue += amount.y
                    },
                    onDragEnd = { release() },
                    onDragCancel = { release() },
                )
            },
    ) {
        CompositionLocalProvider(LocalForceExpanded provides revealed, LocalPebbleFloating provides dragging) {
            SinglePebble(section, v, stateSource, vm, Modifier)
        }
    }
}

/** The empty second slot: a dashed outline that wakes up into a soft primary glow while a pebble hovers it. */
@Composable
private fun EmptyDropZone(hovered: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val glow by animateFloatAsState(if (hovered) 1f else 0f, bounceSpring(stiffness = Spring.StiffnessLow), label = "hotseatGlow")
    val tone = lerp(scheme.onSurfaceVariant, scheme.primary, glow)
    val outline = lerp(scheme.outline.copy(alpha = com.bloo.uicommon.BlooAlpha.DropTargetRim), scheme.primary, glow)
    val fill = scheme.primary.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill * glow)
    val shape = RoundedCornerShape((com.bloo.uicommon.BlooSize.Control / 2))
    val dash = with(LocalDensity.current) { floatArrayOf(com.bloo.uicommon.BlooSize.MicroGap8.toPx(), com.bloo.uicommon.BlooSize.MicroGap6.toPx()) }
    // The dash effect is a native Skia object: made once per dash array, not once per draw
    // (the glow animates the stroke width, so the Stroke itself still follows it).
    val dashEffect = remember(dash) { PathEffect.dashPathEffect(dash) }
    val stroke = with(LocalDensity.current) { (1f + glow).dp.toPx() }
    Box(
        Modifier.fillMaxWidth().heightIn(min = com.bloo.uicommon.BlooSize.Control)
            .graphicsLayer {
                val s = 1f + 0.02f * glow
                scaleX = s
                scaleY = s
            }
            .clip(shape)
            .background(fill)
            .drawBehind {
                val r = size.height.coerceAtMost((com.bloo.uicommon.BlooSize.Control / 2).toPx() * 2) / 2f
                drawRoundRect(
                    color = outline,
                    cornerRadius = CornerRadius(r),
                    style = Stroke(width = stroke, pathEffect = dashEffect))
            }
            .padding(vertical = GapPage, horizontal = GapGroup),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides tone) {
            MorphButtonLabel(Icons.Filled.PushPin, if (hovered) strings.pinReleaseHint else strings.pinDropHint, pending = false)
        }
    }
}
