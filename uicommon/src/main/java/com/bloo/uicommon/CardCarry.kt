package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/*
 * Picking a card up and carrying it: out of the stack and into the pinned place, or back. A long press on a card's header lifts it and
 * it follows the finger anywhere on the page. The stack closes over the place it left; over the stack the stack opens a drop zone under
 * the finger; over the car's column the pinned place opens one. Let go, and it settles into whichever zone is showing.
 */

/** A card carried between the stack and the pinned place of one page. */
@Stable
class CardCarry internal constructor(private val scope: CoroutineScope) {
    /** The card in the air, or null. */
    var key by mutableStateOf<String?>(null)
        private set

    /** It was lifted from the pinned place (so dropping it in the stack unpins it). */
    var fromPinned by mutableStateOf(false)
        private set

    /** The finger is over the car's column, so the pinned place is the drop zone; otherwise the stack is. */
    var overPinned by mutableStateOf(false)
        private set

    /** Where the finger is, in the window. */
    var finger by mutableStateOf(Offset.Zero)
        private set

    /** The lifted card's size, so a drop zone can be made for it. */
    var cardSize by mutableStateOf(IntSize.Zero)
        private set

    /** The card just put down, for a frame or two: its new place shows it at once instead of animating it in again. */
    var landed by mutableStateOf<String?>(null)
        private set

    /** The card's top-left in the window, following the finger, then flying home to its drop zone. */
    internal val position = Animatable(Offset.Zero, Offset.VectorConverter)
    private var grab = Offset.Zero
    private var settling = false

    // A card can be composed in two places at once (its hidden row in the stack and its pinned copy), so each is kept by side.
    internal val layers = HashMap<Pair<String, Boolean>, GraphicsLayer>()
    internal val cards = HashMap<Pair<String, Boolean>, LayoutCoordinates>()

    /** Which cards may be dropped in the pinned place. */
    var pinnable: (String) -> Boolean = { true }

    /** The car's column (the pinned side): a finger within its width drops into the pinned place. */
    var pinnedColumn: LayoutCoordinates? = null

    /** Where the pinned drop zone is drawn, and where the stack's gap is, in the window. Set by whoever draws them. */
    var pinnedZone: (() -> Rect?)? = null
    var stackZone: (() -> Rect?)? = null

    /** Keeps the stack's new order, called once when a card is put down in it. */
    var commitStack: (() -> Unit)? = null

    /** Pins the card, and takes the pin off it. */
    var onPin: (String) -> Unit = {}
    var onUnpin: (String) -> Unit = {}

    /** Haptics for the pick-up, the side changing, and the drop. */
    var onPickUp: () -> Unit = {}
    var onCross: () -> Unit = {}
    var onDrop: () -> Unit = {}

    /** The spring a released card flies on. */
    internal var settleSpec: AnimationSpec<Offset>? = null

    /** Lifts [card]; [at] is the finger in the window. False when something is already in the air or the card is not laid out. */
    fun lift(card: String, pinned: Boolean, at: Offset): Boolean {
        if (key != null) return false
        val coords = cards[card to pinned]?.takeIf { it.isAttached } ?: return false
        val topLeft = coords.positionInWindow()
        cardSize = coords.size
        grab = at - topLeft
        finger = at
        fromPinned = pinned
        overPinned = pinned
        landed = null
        scope.launch { position.snapTo(topLeft) }
        key = card
        onPickUp()
        return true
    }

    fun move(at: Offset) {
        if (key == null || settling) return
        finger = at
        scope.launch { position.snapTo(at - grab) }
        val column = pinnedColumn?.takeIf { it.isAttached }
        val card = key ?: return
        val over = column != null && (fromPinned || pinnable(card)) && run {
            val left = column.positionInWindow().x
            at.x >= left && at.x <= left + column.size.width
        }
        if (over != overPinned) {
            overPinned = over
            onCross()
        }
    }

    /** Puts the card down into the zone showing; [cancelled] sends it back where it came from. */
    fun release(cancelled: Boolean = false) {
        val card = key ?: return
        if (settling) return
        settling = true
        if (cancelled) overPinned = fromPinned
        scope.launch {
            // The zone may only just have opened on this side: give it a frame to be laid out before flying to it.
            withFrameNanos { }
            val target = (if (overPinned) pinnedZone else stackZone)?.invoke()
            if (target != null) position.animateTo(target.topLeft, settleSpec ?: androidx.compose.animation.core.spring())
            if (overPinned) {
                if (!fromPinned) onPin(card)
            } else {
                commitStack?.invoke()
                if (fromPinned) onUnpin(card)
            }
            landed = card
            key = null
            settling = false
            onDrop()
            withFrameNanos { }
            withFrameNanos { }
            withFrameNanos { }
            if (landed == card && key == null) landed = null
        }
    }
}

/** This page's carry, where there are two columns to carry between; null elsewhere. */
val LocalCardCarry = compositionLocalOf<CardCarry?> { null }

@Composable
fun rememberCardCarry(): CardCarry {
    val scope = rememberCoroutineScope()
    val carry = remember { CardCarry(scope) }
    val spec = BlooMotion.current.arrive<Offset>()
    carry.settleSpec = spec
    return carry
}

/**
 * Marks [key]'s card, in the pinned place or the stack: it is recorded as drawn, so the carried copy is the card as it is, and it is
 * not drawn in its place while it is up.
 */
fun Modifier.carryCard(carry: CardCarry, key: String, pinned: Boolean): Modifier = composed {
    val layer = rememberGraphicsLayer()
    val side = key to pinned
    carry.layers[side] = layer
    onGloballyPositioned { carry.cards[side] = it }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            if (carry.key != key || carry.fromPinned != pinned) drawLayer(layer)
        }
}

/** The part of a card it is picked up by (its header): a long press lifts it, and it follows the finger until let go. */
fun Modifier.carryHandle(carry: CardCarry, key: String, fromPinned: Boolean): Modifier = composed {
    val here = remember { mutableStateOf<LayoutCoordinates?>(null) }
    onGloballyPositioned { here.value = it }
        .pointerInput(carry, key, fromPinned) {
            var holding = false
            detectDragGesturesAfterLongPress(
                onDragStart = { local ->
                    val c = here.value?.takeIf { it.isAttached }
                    holding = c != null && carry.lift(key, fromPinned, c.localToWindow(local))
                },
                onDragEnd = { if (holding) carry.release(); holding = false },
                onDragCancel = { if (holding) carry.release(cancelled = true); holding = false },
                onDrag = { change, _ ->
                    change.consume()
                    // In window terms: the card's row moves as the stack closes over it, and a relative drag would jump with it.
                    val c = here.value?.takeIf { it.isAttached }
                    if (holding && c != null) carry.move(c.localToWindow(change.position))
                },
            )
        }
}

/** How much a lifted card grows. */
private const val CarryLift = 1.04f

/** The page the card is carried over: draws it above everything, so neither column's clip can cut it off. */
@Composable
fun CardCarryHost(carry: CardCarry, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val origin = remember { mutableStateOf(Offset.Zero) }
    val backing = unfrostedGlass()
    Box(
        modifier.onGloballyPositioned { origin.value = it.positionInWindow() }.drawWithContent {
            drawContent()
            val card = carry.key ?: return@drawWithContent
            val layer = carry.layers[card to carry.fromPinned] ?: return@drawWithContent
            val at = carry.position.value - origin.value
            val size = layer.size.toSize()
            translate(at.x, at.y) {
                scale(CarryLift, pivot = Offset(size.width / 2f, size.height / 2f)) {
                    val corner = BlooShape.CardCorner.toPx()
                    drawRoundRect(backing, size = size, cornerRadius = CornerRadius(corner, corner))
                    drawLayer(layer)
                }
            }
        },
    ) { content() }
}

/** The place a carried card will go: a soft tinted card-shaped hole with an edge. */
@Composable
fun CarryDropZone(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier.drawBehind {
            val corner = CornerRadius(BlooShape.CardCorner.toPx(), BlooShape.CardCorner.toPx())
            drawRoundRect(color.copy(alpha = ZoneFill), cornerRadius = corner)
            val stroke = BlooSize.RingStroke.toPx()
            drawRoundRect(
                color.copy(alpha = ZoneEdge),
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = corner,
                style = Stroke(stroke),
            )
        },
    )
}

private const val ZoneFill = 0.14f
private const val ZoneEdge = 0.7f

/** A rectangle in the window for [coords], or null once it is gone. */
fun LayoutCoordinates.windowRect(): Rect? = takeIf { it.isAttached }?.let { Rect(it.positionInWindow(), it.size.toSize()) }
