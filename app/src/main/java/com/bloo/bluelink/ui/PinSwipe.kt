package com.bloo.bluelink.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.bloo.uicommon.BlooMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Pinning by swiping, where the page has its two columns: a card is dragged by its header into the car's column and, let go, flies to
 * the pinned place under the controls; dragged back out, it returns to the stack. The car's column is at the start, so both directions
 * mirror in a right-to-left layout. The card in flight is drawn above the whole page, or each column's own clip would cut it off.
 */

/** A page's card in flight, and the two places one can land. */
internal class PinFlight {
    /** The pinned place, under the car column's controls, and the stack's column, both in the window. */
    var pinnedSlot: Rect? = null
    var stack: Rect? = null

    /** The lifted card as last drawn, and where it was lifted from. Null when nothing is in the air. */
    var card by mutableStateOf<GraphicsLayer?>(null)
    var from by mutableStateOf(Offset.Zero)
    val travel = Animatable(Offset.Zero, Offset.VectorConverter)

    /** Set as a card lands, so the place it lands in shows it at once rather than growing it in a second time. */
    var landed by mutableStateOf(false)
}

internal val LocalPinFlight = compositionLocalOf<PinFlight?> { null }

/** The page under [PinFlight]'s card: draws whatever is in the air over everything in [content]. */
@Composable
internal fun PinFlightHost(flight: PinFlight, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Under the card in the air, so the column it crosses cannot be read through it.
    val backing = com.bloo.uicommon.unfrostedGlass()
    Box(
        modifier.onGloballyPositioned { origin = it.positionInWindow() }.drawWithContent {
            drawContent()
            val card = flight.card ?: return@drawWithContent
            val at = flight.from - origin + flight.travel.value
            drawContext.canvas.save()
            drawContext.canvas.translate(at.x, at.y)
            val corner = com.bloo.uicommon.BlooShape.CardCorner.toPx()
            drawRoundRect(
                backing,
                size = androidx.compose.ui.geometry.Size(card.size.width.toFloat(), card.size.height.toFloat()),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner, corner),
            )
            drawLayer(card)
            drawContext.canvas.restore()
        },
    ) { content() }
}

/** How far of the way to the other column counts as meaning it, and the flick that does so from less. */
private const val PinCommitFraction = 0.3f
private const val PinFlickPxPerSec = 900f

/**
 * A card that can be swiped between the stack and the pinned place. [card] goes on the card itself, [handle] on the part it is swiped
 * by (its header). A swipe the other way is left alone, so it still reaches the car pager.
 */
internal class PinSwipe(val card: Modifier, val handle: Modifier)

@Composable
internal fun rememberPinSwipe(pinned: Boolean, label: String, onCommit: () -> Unit): PinSwipe? {
    val flight = LocalPinFlight.current ?: return null
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val commit by rememberUpdatedState(onCommit)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // Toward the car's column to pin, away from it to unpin; the column is at the start edge.
    val sign = (if (pinned) 1f else -1f) * (if (rtl) -1f else 1f)
    val arrive = BlooMotion.current.arrive<Offset>()
    val lifted = flight.card === layer
    val card = Modifier
        .onGloballyPositioned { bounds = Rect(it.positionInWindow(), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        .drawWithContent {
            // Recorded every time, so the lifted copy is the card as it is now; while lifted only the copy above is seen.
            layer.record { this@drawWithContent.drawContent() }
            if (flight.card !== layer) drawLayer(layer)
        }
    val handle = Modifier
        .semantics { customActions = listOf(CustomAccessibilityAction(label) { commit(); true }) }
        .pointerInput(sign) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val velocity = VelocityTracker()
                var over = 0f
                val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, slop ->
                    // Only the way this card can go is taken.
                    if (slop * sign > 0f) { change.consume(); over = slop }
                } ?: return@awaitEachGesture
                if (flight.card != null) return@awaitEachGesture
                flight.from = bounds.topLeft
                var dx = over
                scope.launch { flight.travel.snapTo(Offset(dx, 0f)) }
                flight.card = layer
                val finished = horizontalDrag(start.id) { change ->
                    dx += change.positionChange().x
                    // Pulled the wrong way it gives only a little.
                    val shown = if (dx * sign >= 0f) dx else dx * 0.2f
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    scope.launch { flight.travel.snapTo(Offset(shown, 0f)) }
                }
                val target = if (pinned) flight.stack else flight.pinnedSlot
                val reach = abs((target?.left ?: bounds.left) - bounds.left).takeIf { it > 1f } ?: bounds.width
                val flick = velocity.calculateVelocity().x * sign > PinFlickPxPerSec
                val dest = target?.takeIf { finished && (dx * sign > reach * PinCommitFraction || flick) }
                scope.launch {
                    if (dest != null) {
                        // Pinning flies to the slot; unpinning goes across to the stack's column, where its row opens for it.
                        val end = Offset(dest.left - bounds.left, if (pinned) 0f else dest.top - bounds.top)
                        flight.travel.animateTo(end, arrive)
                        flight.landed = true
                        commit()
                    } else {
                        flight.travel.animateTo(Offset.Zero, arrive)
                    }
                    flight.card = null
                }
            }
        }
    return PinSwipe(card, handle)
}
