package com.bloo.uicommon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue


import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// --- Soft scroll edges and edge bleed for horizontal strips ---

/** How wide the strip's soft edge is: cells blur and fade as they slide into it and sharpen as they leave it. */

/**
 * A cell of a horizontally scrolling strip that melts into blur as it nears an edge that has more
 * content past it, and comes back into focus as it scrolls toward the middle -- the same soft edge
 * a faded list has, with focus going as well as opacity.
 */
@Composable
fun Modifier.scrollEdgeBlur(scroll: ScrollState, viewportPx: androidx.compose.runtime.State<Int>, blur: Boolean): Modifier {
    var x by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var w by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fadePx = with(density) { BlooSize.ScrollEdgeFade.toPx() }
    val maxBlurPx = with(density) { com.bloo.uicommon.BlooGlass.EdgeBlurStrip.toPx() }
    return this
        .onPlaced { x = it.positionInParent().x; w = it.size.width.toFloat() }
        .graphicsLayer {
            val vp = viewportPx.value.toFloat()
            if (vp <= 0f) return@graphicsLayer
            val left = x - scroll.value
            val right = left + w
            val leftGate = (scroll.value / fadePx).coerceIn(0f, 1f)
            val rightGate = ((scroll.maxValue - scroll.value) / fadePx).coerceIn(0f, 1f)
            val intoLeft = ((fadePx - left) / fadePx).coerceIn(0f, 1f) * leftGate
            val intoRight = ((right - (vp - fadePx)) / fadePx).coerceIn(0f, 1f) * rightGate
            val t = maxOf(intoLeft, intoRight)
            alpha = 1f - MotionEdgeFadeDim * t
            renderEffect = if (blur && t > MotionEdgeBlurGate) {
                softBlur(maxBlurPx * t)
            } else {
                null
            }
        }
}

/** Lets a child extend [inset] past both sides of the space its parent gives it, so it can reach the parent's own edges. */
fun Modifier.bleedHorizontally(inset: Dp): Modifier = layout { measurable, constraints ->
    val extra = inset.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** The scroll state and viewport height of the search list, so each row can soften near its top and bottom edge. */
class EdgeScroll(
    val scroll: ScrollState,
    val viewportPx: androidx.compose.runtime.State<Int>,
    /** The list viewport's top edge in window coordinates, so a row at any depth can find its place in it. */
    val windowTop: androidx.compose.runtime.State<Float>,
)

val LocalEdgeScroll = androidx.compose.runtime.staticCompositionLocalOf<EdgeScroll?> { null }

/**
 * A row of a vertically scrolling glass list that bends as it nears an edge with more content past
 * it: it flattens, narrows, blurs and fades, then straightens toward the middle. The vertical counterpart of
 * [scrollEdgeBlur].
 */
@Composable
fun Modifier.glassEdgeFocus(): Modifier {
    val edge = LocalEdgeScroll.current ?: return this
    var y by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var h by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fadePx = with(density) { com.bloo.uicommon.BlooGlass.EdgeFadeRows.toPx() }
    val maxBlurPx = with(density) { com.bloo.uicommon.BlooGlass.EdgeBlurRows.toPx() }
    val screenH = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toFloat()
    // The device's capability here; the per-frame edge math is read in the layer block below, so a swipe or scroll never recomposes every row.
    val blurOk = blurCapable() && !com.bloo.uicommon.PerfOverrides.noEdgeBlur

    /**
     * How far into an edge the row is, 0..1, signed: positive (or zero) for the top edge, negative for the bottom. One float rather than
     * a pair, because this runs for every row on every scroll frame, and a pair and a boxed float per call were garbage on that path.
     */
    fun edgeSigned(): Float {
        val vp = edge.viewportPx.value.toFloat()
        val scroll = edge.scroll
        if (vp <= 0f || h <= 0f) return 0f
        val top = y - edge.windowTop.value
        val bottom = top + h
        val topGate = (scroll.value / fadePx).coerceIn(0f, 1f)
        val bottomGate = ((scroll.maxValue - scroll.value) / fadePx).coerceIn(0f, 1f)
        // A row bends only as its trailing edge slides off the top or its leading edge enters at the
        // bottom, so a tall block stays crisp until it is almost gone, not for its whole length.
        val intoTop = ((fadePx - bottom) / fadePx).coerceIn(0f, 1f) * topGate
        val intoBottom = ((top - (vp - fadePx)) / fadePx).coerceIn(0f, 1f) * bottomGate
        return if (intoTop >= intoBottom) intoTop else -intoBottom
    }

    /** The blur radius at [t], rounded to quarter pixels so a slow scroll does not build a new effect each frame. */
    fun blurAt(t: Float): Float = if (blurOk && t > MotionEdgeBlurGate) kotlin.math.round(maxBlurPx * t * 4f) / 4f else 0f

    /** Whether the row reaches past the screen (a tall card): its blur is then drawn for the part on screen only. */
    fun reachesOffScreen(): Boolean = h > 0f && (y < -0.5f || y + h > screenH + 0.5f)

    // A tall card under an edge shows only a strip, yet blurring it as a whole drew the whole card offscreen every frame (the emulator's
    // render-thread markers: 1016 x 2177 several times a frame, during swipes too). Blurring just the part on screen, with room for the
    // blur to reach past its ends, gives the same pixels. Null unless a blur is drawn for a row that reaches off screen, so a row away from
    // the edges is not redrawn as the page scrolls.
    val band = remember {
        androidx.compose.runtime.derivedStateOf {
            val r = blurAt(kotlin.math.abs(edgeSigned()))
            if (r <= 0f || !reachesOffScreen()) {
                null
            } else {
                val pad = r * 3f
                val visTop = (-y).coerceAtLeast(0f)
                val visBottom = (screenH - y).coerceAtMost(h)
                floatArrayOf(r, (visTop - pad).coerceAtLeast(0f), (visBottom + pad).coerceAtMost(h))
            }
        }
    }
    val whole = androidx.compose.ui.graphics.rememberGraphicsLayer()
    val strip = androidx.compose.ui.graphics.rememberGraphicsLayer()
    // The strip's blur radius as last set: a new effect object on every draw counts as a change and asks for another frame, which drew
    // the page about 30 times a second at rest whenever a tall card sat at an edge (the owner's Pixel log on build 4626).
    val stripRadius = remember { floatArrayOf(-1f) }
    return this
        .onGloballyPositioned {
            y = it.positionInWindow().y; h = it.size.height.toFloat()
        }
        .graphicsLayer {
            val signed = edgeSigned()
            val t = kotlin.math.abs(signed)
            val fromTop = signed >= 0f
            alpha = 1f - MotionEdgeFadeDimStrong * t
            // The fade modulates each draw rather than going through an offscreen copy of the row: a tall card spends a scroll crossing
            // an edge, and as an alpha layer it was redrawn offscreen at full size every frame (the owner's Pixel trace, and the
            // emulator's). A blur still needs the layer, and a render effect makes one whatever this says.
            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            // The pane bends the row as it slides under the edge: it flattens toward that edge and narrows a
            // little, so it reads as curving away like glass, not as being cropped or just going out of focus.
            scaleY = 1f - 0.22f * t
            scaleX = 1f - 0.07f * t
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, if (fromTop) 0f else 1f)
            // A row wholly on screen blurs as a whole, as it always has; a tall one's blur is drawn below, for its strip on screen.
            val r = blurAt(t)
            renderEffect = if (r > 0f && !reachesOffScreen()) softBlur(r) else null
        }
        .drawWithContent {
            val b = band.value
            if (b == null) {
                drawContent()
                return@drawWithContent
            }
            val top = b[1]
            val stripH = (b[2] - top).toInt().coerceAtLeast(1)
            whole.record { this@drawWithContent.drawContent() }
            if (b[0] != stripRadius[0]) {
                stripRadius[0] = b[0]
                strip.renderEffect = softBlur(b[0])
            }
            strip.record(size = androidx.compose.ui.unit.IntSize(size.width.toInt().coerceAtLeast(1), stripH)) {
                translate(0f, -top) { drawLayer(whole) }
            }
            translate(0f, top) { drawLayer(strip) }
        }
}
@Composable
fun Modifier.cullOffscreenDraw(): Modifier {
    // Both axes: the car pager swipes sideways, so a page that has left the window to the left or right draws nothing either.
    val windowSize = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val windowW = windowSize.width.toFloat()
    val windowH = windowSize.height.toFloat()
    val marginPx = with(androidx.compose.ui.platform.LocalDensity.current) { BlooSize.MicroGap48.toPx() }
    var onScreen by remember { mutableStateOf(true) }
    return this
        .onGloballyPositioned { c ->
            val p = c.positionInWindow()
            val now = isNearWindow(p.x, p.y, c.size.width.toFloat(), c.size.height.toFloat(), windowW, windowH, marginPx)
            if (now != onScreen) onScreen = now
        }
        .drawWithContent { if (onScreen) drawContent() }
}

/**
 * Whether a box at ([x], [y]) of [w] by [h] window pixels can show in a [windowW] by [windowH] window, [marginPx] past each edge
 * (so a shadow or rim just outside the window still draws). Pure, so it is unit-tested.
 */
internal fun isNearWindow(x: Float, y: Float, w: Float, h: Float, windowW: Float, windowH: Float, marginPx: Float): Boolean =
    x < windowW + marginPx && x + w > -marginPx && y < windowH + marginPx && y + h > -marginPx

/**
 * Fades what scrolls off the bottom of a viewport into nothing over [fade], instead of cutting it with a hard edge where a bar begins.
 * Drawn as a mask over the content only, so no colour is needed behind it.
 */
fun Modifier.fadeBottomEdge(fade: androidx.compose.ui.unit.Dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val f = fade.toPx().coerceAtMost(size.height)
        drawRect(
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(androidx.compose.ui.graphics.Color.Black, androidx.compose.ui.graphics.Color.Transparent),
                startY = size.height - f,
                endY = size.height,
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }
