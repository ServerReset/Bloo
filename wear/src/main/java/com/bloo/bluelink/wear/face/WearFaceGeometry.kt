package com.bloo.bluelink.wear

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntSize
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * The face's geometry: the quarter layout, the hub's press offset and the touch map, shared by the
 * drawing, the glyphs, the hub and the input. Kept apart from WearFaceGrid's composables so the
 * maths can be read (and tested) without Compose, and so the draw path and the layout path agree
 * on one definition.
 */

/** How far every quarter's outer edge is kept in from the face's edge: past the ring and its gap. */
internal const val OuterInset = 13f

/** The hub's radius, and the gap between the hub and the quarters. */
internal const val HubRadius = 38f
internal const val InnerGap = 4f

/** The gap between two neighbouring quarters, measured along the arc. */
internal const val QuarterGap = 3f

/** How far a glyph moves toward the hub to clear its quarter's second line. */
internal const val DetailedGlyphShift = 9f

/** How round each quarter's corners are. */
internal const val CornerRadius = 8f

/** How far a press pushes the hub away from the pressed quarter, in face units (only the hub moves). */
internal const val PushCentre = 5f

/** The quarters' sides, by quadrant: x and y sign from the hub, so top-left is (-1, -1). */
internal val QuarterSignX = floatArrayOf(-1f, 1f, -1f, 1f)
internal val QuarterSignY = floatArrayOf(-1f, -1f, 1f, 1f)

/** The quarters' first angle, by quadrant: top-left, top-right, bottom-left, bottom-right. Each quarter sweeps 90 degrees. */
internal val QuarterStart = floatArrayOf(180f, -90f, 90f, 0f)

/**
 * The face's geometry for one frame: centre and outer edges fixed, the hub pushed away from the pressed quarter.
 * Shared by the drawing, the glyphs, the hub and the touch.
 */
internal class FaceGeometry(width: Float, height: Float, val pxU: Float, press: QuadrantPress?) {
    val centre = Offset(width / 2f, height / 2f)
    private val radius = min(width, height) / 2f
    val pressed: Int = press?.pressed ?: QuadrantPress.NONE
    private val grow: Float = press?.grow?.value ?: 0f

    /** Where the hub sits: the middle, pushed away from the pressed quarter. */
    val hub: Offset = if (pressed in 0..3) {
        val push = grow * PushCentre * pxU / kotlin.math.sqrt(2f)
        Offset(centre.x - QuarterSignX[pressed] * push, centre.y - QuarterSignY[pressed] * push)
    } else centre

    /** The hub's inner edge: the gap the quarters keep from the hub. */
    val inner: Float get() = (HubRadius + InnerGap) * pxU

    /** The outer edge of every quarter, measured from the face's centre. It never moves, so the rim stays consistent through a press. */
    val outer: Float = radius - OuterInset * pxU

    /**
     * Where the glyph of quarter [q] sits: the middle of its band, on the quarter's diagonal from the hub. With a second line
     * under the name ([detailed]: "Locked", "80%") it moves in, clear of that line.
     */
    fun glyphCentre(q: Int, detailed: Boolean = false): Offset {
        val r = (inner + outer) / 2f - if (detailed) DetailedGlyphShift * pxU else 0f
        val k = r / kotlin.math.sqrt(2f)
        return Offset(hub.x + QuarterSignX[q] * k, hub.y + QuarterSignY[q] * k)
    }
}

/**
 * The rounded quarter [q] between the hub's gap and the face's edge: a polygon whose corners are rounded by a
 * round-joined stroke of the same colour. Fills [out] (and returns it) so a frame reuses one Path.
 */
internal fun quarterPath(g: FaceGeometry, q: Int, out: Path): Path {
    val sx = QuarterSignX[q]
    val sy = QuarterSignY[q]
    val round = CornerRadius * g.pxU
    // The lines sit half a gap in from the hub's cross, and the arcs are pulled in by the round, so the grown shape keeps the gap.
    val gap = QuarterGap * g.pxU / 2f + round
    val c = g.hub
    val f = g.centre
    val ro = g.outer - round
    val ri = g.inner + round
    val xL = c.x + sx * gap
    val yL = c.y + sy * gap
    // Where the outer edge meets each line, on the quarter's side.
    val l1 = Offset(xL, f.y + sy * kotlin.math.sqrt(max(0f, ro * ro - (xL - f.x) * (xL - f.x))))
    val l2 = Offset(f.x + sx * kotlin.math.sqrt(max(0f, ro * ro - (yL - f.y) * (yL - f.y))), yL)
    // Where the hub's edge meets each line.
    val i1 = Offset(xL, c.y + sy * kotlin.math.sqrt(max(0f, ri * ri - (xL - c.x) * (xL - c.x))))
    val i2 = Offset(c.x + sx * kotlin.math.sqrt(max(0f, ri * ri - (yL - c.y) * (yL - c.y))), yL)
    out.reset()
    out.moveTo(l1.x, l1.y)
    out.arcSamples(f, ro, l1, l2)
    out.lineTo(i2.x, i2.y)
    out.arcSamples(c, ri, i2, i1)
    out.close()
    return out
}

private const val HalfTurn = 3.1415927f
private const val FullTurn = 6.2831855f

/** Adds the short arc of a circle from [from] to [to] (both on it), as straight segments. */
internal fun Path.arcSamples(centre: Offset, radius: Float, from: Offset, to: Offset) {
    val a0 = atan2(from.y - centre.y, from.x - centre.x)
    var sweep = atan2(to.y - centre.y, to.x - centre.x) - a0
    // The short way round: the quarter's corner is never more than a half turn.
    if (sweep > HalfTurn) sweep -= FullTurn
    if (sweep < -HalfTurn) sweep += FullTurn
    val steps = 16
    for (i in 1..steps) {
        val a = a0 + sweep * i / steps
        lineTo(centre.x + radius * cos(a), centre.y + radius * sin(a))
    }
}

/** The hub's offset for the current press, in pixels: where [WearCarFace] draws the hub so it moves with the quarters. */
internal fun quadrantHubOffset(press: QuadrantPress?, width: Float, height: Float, pxU: Float): Offset {
    // The same offset FaceGeometry.hub computes, without building the geometry: this runs in the
    // hub's offset lambda on every press frame.
    val pressed = press?.pressed ?: QuadrantPress.NONE
    if (pressed !in 0..3) return Offset.Zero
    val push = (press?.grow?.value ?: 0f) * PushCentre * pxU / kotlin.math.sqrt(2f)
    return Offset(-QuarterSignX[pressed] * push, -QuarterSignY[pressed] * push)
}

/** The quarter under [at], [QuadrantPress.HUB] for the hub, or [QuadrantPress.NONE] for the gaps and the ring. */
internal fun quarterAt(at: Offset, size: IntSize, pxU: Float): Int {
    if (size.width == 0 || size.height == 0) return QuadrantPress.NONE
    val dx = at.x - size.width / 2f
    val dy = at.y - size.height / 2f
    val d = hypot(dx, dy)
    if (d < HubRadius * pxU) return QuadrantPress.HUB
    if (d < (HubRadius + InnerGap) * pxU) return QuadrantPress.NONE
    val q = (if (dy < 0) 0 else 2) + (if (dx < 0) 0 else 1)
    val outer = min(size.width, size.height) / 2f - OuterInset * pxU
    return if (d > outer) QuadrantPress.NONE else q
}
