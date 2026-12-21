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

/**
 * The garage's in-place expand/collapse reflow: a "lead" block (header, hero, controls, hot-seat slot)
 * and a "trail" block (the pebble list) sit under each other at [expandedT] 0 and beside each other at 1.
 *
 * Both are measured at one column's [blockWidth] so they never re-wrap; only positions animate. The caller
 * eases the width when a car widens to full screen, and owns the scrolling.
 *
 * [expandedT] is a SUPPLIER read only in measure, so a running reflow re-lays-out without recomposing.
 */
@Composable
internal fun ReflowPair(
    expandedT: () -> Float,
    /** One column's width, read in the measure phase: it may change every frame (a car widening to full screen). */
    blockWidth: () -> Dp,
    modifier: Modifier = Modifier,
    gap: Dp = GapSection,
    /** Extra space above the trail block when it sits BESIDE the lead (scaled by the reflow), so it does not start flush with the page top. */
    trailInset: Dp = com.bloo.uicommon.BlooSize.Zero,
    lead: @Composable () -> Unit,
    trail: @Composable () -> Unit,
) {
    Layout(
        modifier = modifier,
        content = {
            lead()
            trail()
        },
    ) { measurables, constraints ->
        val t = expandedT().coerceIn(0f, 1f)
        val gapPx = gap.roundToPx()
        // Snapped to 6 dp steps so wrapping texts re-lay out only about a sixth as often while a car widens.
        val stepPx = WidthStep.roundToPx()
        val rawW = blockWidth().roundToPx()
        val w = ((rawW + stepPx / 2) / stepPx * stepPx).coerceIn(0, constraints.maxWidth)
        val blockConstraints = constraints.copy(minWidth = w, maxWidth = w, minHeight = 0)
        val leadPlaceable = measurables[0].measure(blockConstraints)
        val trailPlaceable = measurables[1].measure(blockConstraints)
        // Under the lead when collapsed (0), even with it when expanded (1).
        val stackedY = leadPlaceable.height + gapPx
        val y = (stackedY * (1f - t) + trailInset.toPx() * t).roundToInt()
        val x = ((w + gapPx) * t).roundToInt()
        val height = maxOf(leadPlaceable.height, y + trailPlaceable.height)
        layout(constraints.maxWidth, height) {
            leadPlaceable.place(0, 0)
            trailPlaceable.place(x, y)
        }
    }
}

/** The width step, in dp, that a block's measured width snaps to while a car widens (see [ReflowPair]). */
private val WidthStep = com.bloo.uicommon.BlooSize.MicroGap6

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
