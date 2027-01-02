package com.bloo.uicommon

import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.layoutId
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.fillMaxWidth

/** Reorderable column + shared reorder state, pure Foundation. */

import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How near the window's top or bottom a dragged item starts the list scrolling, and how fast at the very edge (per second). */
private val AutoScrollEdge = 96.dp
private val AutoScrollSpeed = 900.dp

/**
 * [ReorderableRows.introKey]s whose cold-start intro has played, once per key per process. Keyed per
 * vehicle so an off-screen neighbour in the car pager can't use up the intro of the page the user sees.
 */
val coldStartIntroPlayed = mutableSetOf<Any>()

/** A put-down that is not a pin: a short, slightly springy settle into the slot it belongs in. */
private val DragSettleSpec: SpringSpec<Float>
    get() = spring(dampingRatio = calmIfReduced(SettleDamping), stiffness = Spring.StiffnessMediumLow)

/** The spring a released pebble flies into its drop target on (see [ReorderableRows]'s onDragEnd). */

/** The drop zone's own place among the rows. */
private const val CarryZoneId = "carry-drop-zone"

/**
 * The app's one standard reorderable list, so drag, drop and neighbour settling match everywhere.
 * Rows keep their height while dragged: do not animate a row's own size inside [content].
 */
@Composable
fun <T> ReorderableRows(
    items: List<T>,
    keyOf: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = GapRow,
    /** Fired the moment the long-press lifts an item (for a pick-up haptic). */
    onPickUp: (() -> Unit)? = null,
    /** Fired each time the dragged item swaps places with a neighbour. */
    onSwap: (() -> Unit)? = null,
    /**
     * Hot/cold drag guidance: a throttled 0..1 proximity to the nearest drop slot (1 = centred on a
     * slot), which the caller turns into a ramping haptic.
     */
    onDragProximity: ((Float) -> Unit)? = null,
    /** Fired when a put-down finishes settling into its slot. */
    onLanded: (() -> Unit)? = null,
    staggerInOnColdStart: Boolean = false,
    // Identity for the "already played" check above, distinct per logical column (e.g. each car's VIN).
    introKey: Any = Unit,
    /** The scroll the list sits in; given, dragging to the top or bottom of the window scrolls it. */
    autoScroll: androidx.compose.foundation.ScrollState? = null,
    /**
     * Where cards can be carried out of the list (see [CardCarry]): a long press then picks one up to go anywhere, and the list treats
     * the card in the air as a gap (a drop zone, under the finger) while it is over the list, and as gone while it is elsewhere.
     */
    carry: CardCarry? = null,
    /** More screen-reader actions for a row's handle, beside moving it. */
    actionsFor: (T) -> List<CustomAccessibilityAction> = { emptyList() },
    content: @Composable (item: T, dragHandle: Modifier, isDragging: Boolean) -> Unit,
) {
    // Behind rememberUpdatedState so the remembered per-item drag Modifier never captures a stale callback.
    val keyOfNow by rememberUpdatedState(keyOf)
    val onReorderNow by rememberUpdatedState(onReorder)
    val onPickUpNow by rememberUpdatedState(onPickUp)
    val onSwapNow by rememberUpdatedState(onSwap)
    val onDragProximityNow by rememberUpdatedState(onDragProximity)
    val onLandedNow by rememberUpdatedState(onLanded)
    val scope = rememberCoroutineScope()
    // The put-down settle in flight, so a new pick-up can take over from it cleanly.
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var order by remember { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    // Where the finger holding the item is, down the window: what the auto-scroll reads.
    var dragWindowY by remember { mutableFloatStateOf(Float.NaN) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    // Throttle for the drag's hot/cold proximity haptic (see onDragProximity).
    var dragHapticAt by remember { mutableLongStateOf(0L) }
    // Consumed on first read so it never replays; only within ColdStartWindow.
    val playIntro = remember(introKey) {
        staggerInOnColdStart && ColdStartWindow.isOpen() && coldStartIntroPlayed.add(introKey)
    }
    // Set while a released item flies to a drop target: its lift eases back to 1.0 so the landed
    // element matches what the caller then draws in place.
    // Set while a released item settles back into its own slot (no pin), so it can land with a bounce.
    var settlingKey by remember { mutableStateOf<Any?>(null) }

    // Moves the dragged item past a neighbour once it has been carried more than half of it.
    fun swapPastNeighbour(k: Any, gapPx: Float) {
        val cur = order.indexOfFirst { keyOfNow(it) == k }
        if (cur < 0) return
        val step = when {
            offsetY > 0 && cur < order.lastIndex -> 1
            offsetY < 0 && cur > 0 -> -1
            else -> return
        }
        var n = cur + step
        var acc = 0
        // Skip zero-height (collapsed) entries so they never block the drag.
        while (n in 0..order.lastIndex) {
            val h = heights[keyOfNow(order[n])] ?: 0
            acc += h
            if (h > 0) break
            n += step
        }
        if (n in 0..order.lastIndex && acc > 0 && offsetY * step > acc / 2f) {
            order = order.toMutableList().also { it.add(n, it.removeAt(cur)) }
            onSwapNow?.invoke()
            offsetY -= step * (acc + gapPx)
        }
    }

    // Carrying an item to the top or bottom of the window scrolls the list under it, faster the closer to the edge, so it can be
    // moved anywhere in a list longer than the screen. The item stays under the finger.
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    LaunchedEffect(draggingKey, autoScroll) {
        val k = draggingKey ?: return@LaunchedEffect
        val scroller = autoScroll ?: return@LaunchedEffect
        val edge = with(density) { AutoScrollEdge.toPx() }
        val speed = with(density) { AutoScrollSpeed.toPx() }
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            if (settlingKey != null) continue
            val y = dragWindowY
            val push = when {
                y.isNaN() -> 0f
                y < edge -> -((edge - y) / edge).coerceAtMost(1f)
                y > windowHeight - edge -> ((y - (windowHeight - edge)) / edge).coerceAtMost(1f)
                else -> 0f
            }
            if (push == 0f) continue
            val moved = scroller.scrollBy(push * speed * seconds)
            if (moved != 0f) {
                offsetY += moved
                swapPastNeighbour(k, with(density) { spacing.toPx() })
            }
        }
    }

    // Sync with upstream changes only while not actively dragging.
    LaunchedEffect(items) { if (draggingKey == null && carry?.key == null) order = items }

    // Carried cards: this list's place in the window, and the gap's place in it, for the drop.
    val listCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val gapTop = remember { intArrayOf(0) }
    val carried: Any? = carry?.key?.takeIf { k -> order.any { keyOfNow(it) == k } }
    if (carry != null) {
        carry.stackZone = {
            listCoords.value?.takeIf { it.isAttached }?.let { c ->
                val at = c.positionInWindow()
                androidx.compose.ui.geometry.Rect(
                    at.x, at.y + gapTop[0], at.x + c.size.width, at.y + gapTop[0] + carry.cardSize.height,
                )
            }
        }
        carry.commitStack = { onReorderNow(order) }
        val spacingPx = with(density) { spacing.toPx() }
        // Moves the gap to where the finger is: after every other row whose middle is above it.
        LaunchedEffect(carry, carried) {
            if (carried == null) return@LaunchedEffect
            snapshotFlow { if (carry.overPinned) null else carry.finger.y }.collect { y ->
                val coords = listCoords.value?.takeIf { it.isAttached } ?: return@collect
                if (y == null) return@collect
                val local = y - coords.positionInWindow().y
                val mine = order.firstOrNull { keyOfNow(it) == carried } ?: return@collect
                // The finger against the rows where they are drawn now, the gap included: the card goes after every row whose middle the finger
                // has passed. Moving past one takes that row's middle further from the finger, so the order does not chatter. The finger, not
                // the card's middle: an open card is taller than the screen.
                var top = 0f
                var at = 0
                for (item in order) {
                    val own = keyOfNow(item) == carried
                    val h = if (own) carry.cardSize.height else heights[keyOfNow(item)] ?: 0
                    if (h <= 0) continue
                    if (!own && local > top + h / 2f) at = order.filter { keyOfNow(it) != carried }.indexOf(item) + 1
                    top += h + spacingPx
                }
                val others = order.filter { keyOfNow(it) != carried }
                val next = others.toMutableList().also { it.add(at, mine) }
                if (next != order) {
                    order = next
                    onSwapNow?.invoke()
                }
            }
        }
        // A card carried to the top or bottom of the window scrolls the list under it.
        LaunchedEffect(carry, carried, autoScroll) {
            if (carried == null || autoScroll == null) return@LaunchedEffect
            val edge = with(density) { AutoScrollEdge.toPx() }
            val speed = with(density) { AutoScrollSpeed.toPx() }
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = (now - last) / 1_000_000_000f
                last = now
                if (carry.overPinned) continue
                val y = carry.finger.y
                val push = when {
                    y < edge -> -((edge - y) / edge).coerceAtMost(1f)
                    y > windowHeight - edge -> ((y - (windowHeight - edge)) / edge).coerceAtMost(1f)
                    else -> 0f
                }
                if (push != 0f) autoScroll.scrollBy(push * speed * seconds)
            }
        }
    }

    Layout(
        modifier = modifier.fillMaxWidth().onGloballyPositioned { listCoords.value = it },
        content = {
        order.forEachIndexed { index, item ->
            val k = keyOf(item)
            // Identity key so Compose moves the existing node when the order changes.
            key(k) {
                val dragging = draggingKey == k
                val settling = dragging && settlingKey == k
                val lifted = dragging && !settling
                val lift by animateFloatAsState(
                    targetValue = if (lifted) 1.08f else 1f,
                    animationSpec = when {
                        // Picking up / putting back down: a small springy pop.
                        lifted -> spring(dampingRatio = calmIfReduced(BounceDamping), stiffness = Spring.StiffnessMedium)
                        // Settling after an ordinary drop: a touch of overshoot reads as a landing bounce.
                        settling -> spring(dampingRatio = calmIfReduced(WobbleDamping), stiffness = Spring.StiffnessMediumLow)
                        else -> spring(dampingRatio = calmIfReduced(WobbleDamping), stiffness = Spring.StiffnessMediumLow)
                    },
                    label = "lift"
                )
                // Quick top-to-bottom lockstep reveal, once, on a fresh launch.
                val intro = remember { Animatable(if (playIntro) 0f else 1f) }
                LaunchedEffect(Unit) {
                    if (playIntro) {
                        delay(index * 45L)
                        intro.animateTo(1f, tween(MotionIntro, easing = FastOutSlowInEasing))
                    }
                }
                Box(
                    Modifier.layoutId(k)
                        .zIndex(if (dragging) 1f else 0f)
                        // Non-dragged items glide to their new slot; the dragged one is positioned
                        // manually via graphicsLayer below.
                        .then(if (dragging) Modifier else Modifier.animatePlacement { order })
                        .graphicsLayer {
                            // The dragged pebble follows the finger on both axes so it can be carried
                            // to the hot-seat column; the vertical part drives the reorder.
                            translationY = if (dragging) offsetY else (1f - intro.value) * BlooSize.MicroGap28.toPx()
                            scaleX = lift
                            scaleY = lift
                            // Scale about the centre: a top-left pivot made a wide, short pebble look
                            // like it popped out to the right. The flight still aims exactly, since the
                            // lift is back at 1.0 when it lands.
                            transformOrigin = TransformOrigin.Center
                            alpha = intro.value
                        }
                        .onSizeChanged { heights[k] = it.height },
                ) {
                    val handleCoords = remember { mutableStateOf<LayoutCoordinates?>(null) }
                    // Remembered (one instance per item) so pebbles taking it as `dragHandle` can skip
                    // recomposition; an inline chain would be a new argument every time.
                    val handle = remember(k, carry) {
                        Modifier
                        .onGloballyPositioned { handleCoords.value = it }
                        // Semantics-only "Move up"/"Move down" actions, reusing the drag's reorder + commit logic.
                        .semantics {
                            val cur = order.indexOfFirst { keyOfNow(it) == k }
                            customActions = listOfNotNull(
                                if (cur > 0) CustomAccessibilityAction("Move up") {
                                    order = order.toMutableList().also { it.add(cur - 1, it.removeAt(cur)) }
                                    onReorderNow(order)
                                    true
                                } else null,
                                if (cur in 0 until order.lastIndex) CustomAccessibilityAction("Move down") {
                                    order = order.toMutableList().also { it.add(cur + 1, it.removeAt(cur)) }
                                    onReorderNow(order)
                                    true
                                } else null,
                            ) + actionsFor(item)
                        }
                        .then(
                            if (carry != null && k is String) Modifier.carryHandle(carry, k, fromPinned = false)
                            else Modifier.pointerInput(k) {
                    // A swap moves past a neighbour AND the gap, so the drag offset is corrected by both.
                    val gapPx = spacing.toPx()
                    // Springs the item back into its slot from wherever it was let go, then clears the drag.
                    val settleHome: ((() -> Unit)?) -> Unit = { landed ->
                        settlingKey = k
                        settleJob = scope.launch {
                            val ay = Animatable(offsetY)
                            ay.animateTo(0f, DragSettleSpec) { offsetY = value }
                            if (draggingKey == k) {
                                draggingKey = null; settlingKey = null
                                offsetY = 0f
                            }
                            landed?.invoke()
                        }
                    }
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            // Picking up an item that is still settling takes over from where it is.
                            val carryY = if (settleJob?.isActive == true && draggingKey == k) offsetY else 0f
                            settleJob?.cancel()
                            settlingKey = null
                            draggingKey = k; offsetY = carryY
                            dragWindowY = Float.NaN
                            onPickUpNow?.invoke()
                        },
                        onDragEnd = {
                            // Commit now, then settle into the slot from wherever it was let go.
                            onReorderNow(order)
                            settleHome({ onLandedNow?.invoke() })
                        },
                        onDragCancel = { settleHome(null) },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            offsetY += dragAmount.y
                            // Hot/cold: pulse harder the closer the item is centred on its slot; throttled
                            // so it reads as a swelling buzz, not a rattle.
                            val slotH = heights[k] ?: 0
                            if (slotH > 0) {
                                val prox = 1f - (kotlin.math.abs(offsetY) / (slotH * 0.5f)).coerceIn(0f, 1f)
                                val nowMs = android.os.SystemClock.elapsedRealtime()
                                if (nowMs - dragHapticAt > 90L) {
                                    dragHapticAt = nowMs
                                    onDragProximityNow?.invoke(prox)
                                }
                            }
                            handleCoords.value?.takeIf { it.isAttached }?.let { dragWindowY = it.localToWindow(change.position).y }
                            swapPastNeighbour(k, gapPx)
                        },
                    )
                    },
                        )
                    }
                    content(item, handle, dragging)
                }
            }
        }
        if (carried != null && !carry.overPinned) CarryDropZone(Modifier.layoutId(CarryZoneId))
        },
    ) { measurables, constraints ->
        // Add the gap only between items that have height, so a collapsed item contributes nothing.
        val gap = spacing.roundToPx()
        val childConstraints = constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
        val zone = measurables.firstOrNull { it.layoutId == CarryZoneId }
        val rows = measurables.filter { it.layoutId != CarryZoneId }
        val placeables = rows.map { it.measure(childConstraints) }
        val carriedIdx = if (carried == null) -1 else rows.indexOfFirst { it.layoutId == carried }
        // The card in the air takes no room while it is elsewhere, and exactly its own while it is over the list (the drop zone).
        val gapHeight = if (carry != null && !carry.overPinned) carry.cardSize.height else 0
        val pos = IntArray(placeables.size)
        var total = 0
        placeables.forEachIndexed { i, p ->
            val h = if (i == carriedIdx) gapHeight else p.height
            // The gap grows in with the row so an expanding row doesn't pop a whole gap on its first frame.
            if (total > 0 && h > 0) total += (gap * minOf(1f, h / (gap * 4f))).toInt()
            pos[i] = total
            total += h
        }
        val zonePlaceable = zone?.measure(Constraints.fixed(constraints.maxWidth, gapHeight.coerceAtLeast(0)))
        if (carriedIdx >= 0) gapTop[0] = pos[carriedIdx]
        // The dragged item is placed last so it draws on top of its neighbours.
        val dragIdx = order.indexOfFirst { keyOfNow(it) == draggingKey }
        layout(constraints.maxWidth, total) {
            if (carriedIdx >= 0) zonePlaceable?.place(0, pos[carriedIdx])
            placeables.forEachIndexed { i, p -> if (i != dragIdx) p.place(0, pos[i]) }
            if (dragIdx in placeables.indices) placeables[dragIdx].place(0, pos[dragIdx])
        }
    }
}

/**
 * Glides an item to its new placement when siblings reorder. Not for the dragged item, which is
 * offset manually.
 */
fun Modifier.animatePlacement(
    /**
     * The list's order. Only a change of order glides; other moves follow the layout directly, since
     * chasing them made rows rubber-band behind a growing card.
     */
    order: () -> Any? = { null },
): Modifier = composed {
    val scope = rememberCoroutineScope()
    var target by remember { mutableStateOf(IntOffset.Zero) }
    var anim by remember { mutableStateOf<Animatable<IntOffset, *>?>(null) }
    // Plain holder, not state: read and written in placement, it must not invalidate anything.
    val seen = remember { arrayOfNulls<Any?>(1).also { it[0] = order() } }
    this
        .onPlaced { target = it.positionInParent().round() }
        .offset {
            val a = anim ?: Animatable(target, IntOffset.VectorConverter).also { anim = it }
            if (a.targetValue != target) {
                val now = order()
                if (now != seen[0] || a.isRunning) {
                    // A reorder (or a glide still under way): slide there.
                    seen[0] = now
                    scope.launch { a.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow)) }
                } else {
                    // Follow the layout this very frame; the animatable catches up in the background.
                    scope.launch { a.snapTo(target) }
                    return@offset IntOffset.Zero
                }
            }
            a.value - target
        }
}
