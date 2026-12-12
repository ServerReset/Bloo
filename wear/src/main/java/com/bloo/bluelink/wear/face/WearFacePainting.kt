package com.bloo.bluelink.wear

import android.graphics.Paint
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt

/*
 * Canvas painting for the watch face, apart from the composables that arrange it: the name along
 * each quarter's outer edge, with the buffers it needs kept across frames.
 */

/** The name's distance in from the quarter's outer edge, and the name's size, in face units. */
internal const val NameInset = 3f
internal const val NameSize = 10.5f

/**
 * The quarter's name along its outer edge, never upside down (tops outward on top, toward the middle on the bottom),
 * inside the edge and clear of the ring.
 *
 * One instance is remembered by the grid and reused: the Path, RectF and PathMeasure are the same
 * objects every frame instead of fresh allocations per quarter per draw.
 */
internal class NameArcPainter {
    private val rect = RectF()
    private val path = android.graphics.Path()
    private val measure = PathMeasure()

    fun draw(scope: DrawScope, name: String, g: FaceGeometry, q: Int, ink: Color, paint: Paint, alpha: Float) = with(scope) {
        val top = q < 2
        val inset = NameInset * g.pxU
        val size = NameSize * g.pxU
        paint.color = ink.toArgb()
        paint.textSize = size
        paint.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
        // Top letters rise outward, so the baseline sits inside the edge by their height; bottom ones rise inward from the edge.
        val baseline = if (top) g.outer - inset - size * 0.72f else g.outer - inset
        val halfGapDeg = Math.toDegrees(((QuarterGap * g.pxU / 2f) / baseline).toDouble()).toFloat()
        val centreAngle = QuarterStart[q]
        rect.set(g.centre.x - baseline, g.centre.y - baseline, g.centre.x + baseline, g.centre.y + baseline)
        path.reset()
        if (top) path.arcTo(rect, centreAngle + halfGapDeg, 90f - 2f * halfGapDeg, true)
        else path.arcTo(rect, centreAngle + 90f - halfGapDeg, -(90f - 2f * halfGapDeg), true)
        measure.setPath(path, false)
        val length = measure.length
        val width = paint.measureText(name)
        // A name too long for its quarter shrinks to fit, rather than running off the edge.
        if (width > length * 0.9f) paint.textSize = size * (length * 0.9f / width)
        val offset = (length - paint.measureText(name)) / 2f
        drawIntoCanvas { it.nativeCanvas.drawTextOnPath(name, path, offset, 0f, paint) }
    }
}
