package com.bloo.bluelink.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.content

/** How wide, in dp, the band is over which a car's columns turn into two: the reflow eases across it rather than switching at its edge. */
private const val TwoColumnRampDp = 12f


/**
 * The garage's column change as one motion from the car count it started at ([from]) to the one it is
 * going to ([to]), with [columns] easing between. The reflow and block width are eased between their
 * values in the two end layouts, not derived from the in-between count, so a width equal at both ends
 * stays constant (no squash and stretch opening to full screen). At rest both read the live window width.
 */
@androidx.compose.runtime.Stable
internal class ColumnMotion(
    private val columns: State<Float>,
    private val from: State<Float>,
    private val to: State<Float>,
    private val widthDp: () -> Float,
) {
    private fun reflowAt(count: Float): Float {
        val column = widthDp() / count.coerceAtLeast(1f)
        val low = TWO_COLUMN_MIN_DP - TwoColumnRampDp
        return ((column - low) / (2f * TwoColumnRampDp)).coerceIn(0f, 1f)
    }

    private fun blockAt(count: Float): Float = widthDp() / count.coerceAtLeast(1f) / (1f + reflowAt(count))

    /** How far the motion has gone, 0 (the starting layout) to 1 (the final one). */
    private fun progress(): Float {
        val a = from.value
        val b = to.value
        if (kotlin.math.abs(b - a) < com.bloo.uicommon.MotionLiveEpsilon) return 1f
        return ((columns.value - a) / (b - a)).coerceIn(0f, 1f)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

    /** The reflow, 0 (one column) to 1 (two): read only in measure and draw, so driving it never recomposes the car. */
    val reflow: State<Float> = object : State<Float> {
        override val value: Float get() = lerp(reflowAt(from.value), reflowAt(to.value), progress())
    }

    /** The width, in dp, each of a car's blocks is laid out at right now. Read in the measure phase. */
    fun blockWidthDp(): Float = lerp(blockAt(from.value), blockAt(to.value), progress())
}
