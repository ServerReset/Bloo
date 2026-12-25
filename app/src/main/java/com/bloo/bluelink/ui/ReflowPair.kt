package com.bloo.bluelink.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.util.lerp
import com.bloo.uicommon.BlooSize
import com.bloo.uicommon.GapPage
import com.bloo.uicommon.GapSection
import kotlin.math.roundToInt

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

/** Where the sideways part of the column change ends, and where the upward part starts: the trail clears the lead before it rises beside it. */
private const val SlideEnd = 0.7f
private const val RiseStart = 0.3f

/** Taller than any car page: the one-column lead shows whole and never scrolls inside itself. */
private const val LeadUnboundedPx = 200_000

private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** How far the trail has moved sideways into the second column at [progress]. */
internal fun reflowSlide(progress: Float): Float = smooth(progress / SlideEnd)

/** How far the trail has risen from under the lead to the top of the page at [progress]. */
internal fun reflowRise(progress: Float): Float = smooth((progress - RiseStart) / (1f - RiseStart))

/**
 * Keeps what is being read in place while the space above the trail shrinks or grows with the column change: the page's
 * scroll gives up exactly what the space loses. What it cannot give (the page is at its top) is kept as [owed] and paid
 * back first on the way home, so turning round half way, or going there and back, returns to the same place.
 */
internal class ReflowAnchor {
    /** The space above the trail that one column has and two do not, in px. */
    var distancePx = 0
    private var lastRise = Float.NaN
    private var owed = 0f
    private var exact = 0f

    /** The scroll for [rise], given the [scroll] of the last frame. */
    fun scrollAt(rise: Float, scroll: Int): Int {
        val from = lastRise
        lastRise = rise
        if (from.isNaN() || from == rise) return scroll
        // The fraction the whole-pixel scroll dropped last frame, unless a finger has moved the page since.
        val now = if (exact.roundToInt() == scroll) exact else scroll.toFloat()
        val shrink = (rise - from) * distancePx
        if (shrink > 0f) {
            exact = (now - shrink).coerceAtLeast(0f)
            owed += (shrink - now).coerceAtLeast(0f)
        } else {
            // At the very top of two columns, one column opens at its top too, with the hero in view.
            if (from == 1f && scroll == 0 && owed == 0f) owed = distancePx.toFloat()
            if (scroll > 0) owed = 0f
            val repaid = minOf(owed, -shrink)
            owed -= repaid
            exact = now - shrink - repaid
        }
        if (rise == 0f) owed = 0f
        return exact.roundToInt()
    }
}

/**
 * A car page's two blocks, [lead] (the car itself, with [seat] under it) and [trail] (its pebbles), as one page or side by side.
 * Both arrangements are the same composition: at [progress] 0 the trail follows the lead in one scroll, at 1 the lead stays put
 * in the first column (scrolling by [leadScroll] only when it is taller than the page) while the trail scrolls in the second.
 * [progress] and [columnWidth] are read in measure and draw only, so the change recomposes nothing, keeps every block's state
 * and can turn round at any point.
 *
 * The page is one scroll, [scroll]; two columns hold the lead in place by moving it with the scroll.
 */
@Composable
internal fun ReflowPair(
    progress: State<Float>,
    columnWidth: () -> Dp,
    scroll: ScrollState,
    leadScroll: ScrollState,
    /** Whether the lead takes drags for its own scroll (two columns). */
    leadScrolls: Boolean,
    topInset: Dp,
    bottomInset: Dp,
    /** Read in placement: the lead is drawn over the trail, for a pebble being carried out of it. */
    leadOnTop: () -> Boolean,
    lead: @Composable () -> Unit,
    seat: @Composable () -> Unit,
    trail: @Composable () -> Unit,
) {
    val anchor = remember { ReflowAnchor() }
    // The lead alone, its seat, and the whole block with its end space.
    val leadPx = remember { mutableIntStateOf(0) }
    val seatPx = remember { mutableIntStateOf(0) }
    val leadFullPx = remember { mutableIntStateOf(0) }
    val gutter = BlooSize.ScreenGutter
    val gap = GapSection
    val wideTop = topInset + GapPage
    Layout(
        contents = listOf(
            {
                Box(
                    Modifier.semantics { isTraversalGroup = true; traversalIndex = -1f }
                        .verticalScroll(leadScroll, enabled = leadScrolls),
                ) {
                    Column(Modifier.reportHeight(leadFullPx::intValue::set)) {
                        Column(Modifier.reportHeight(leadPx::intValue::set)) {
                            Spacer(Modifier.height(topInset))
                            lead()
                        }
                        Box(Modifier.reportHeight(seatPx::intValue::set)) { seat() }
                        Spacer(Modifier.height(bottomInset + gap))
                    }
                }
            },
            { Box(Modifier.semantics { isTraversalGroup = true }) { trail() } },
        ),
        modifier = Modifier.fillMaxSize()
            .layout { measurable, constraints ->
                val before = Snapshot.withoutReadObservation { scroll.value }
                // Measuring the page sets the scroll's new range, so the anchored scroll below is kept within it and is in place
                // before the page is.
                val page = measurable.measure(constraints)
                val target = anchor.scrollAt(reflowRise(progress.value), before)
                if (target != before) {
                    Snapshot.withoutReadObservation { scroll.dispatchRawDelta((target - scroll.value).toFloat()) }
                }
                layout(page.width, page.height) { page.place(0, 0) }
            }
            .verticalScroll(scroll),
    ) { (leadParts, trailParts), constraints ->
        val p = progress.value
        val slide = reflowSlide(p)
        val rise = reflowRise(p)
        val viewport = constraints.minHeight
        val gutterPx = gutter.roundToPx()
        val gapPx = gap.roundToPx()
        val inner = constraints.maxWidth - gutterPx * 2
        val column = columnWidth().toPx()
        val leadWidth = (if (p == 0f) inner else column.roundToInt() - gutterPx * 2).coerceAtLeast(1)
        // The page is still growing to both columns while they part, so the second column's width comes from the page it will be.
        val trailWidth = when (p) {
            0f -> inner
            1f -> inner - gapPx - leadWidth
            else -> lerp(leadWidth.toFloat(), column * 2f - gutterPx * 2 - gapPx - leadWidth, slide).roundToInt()
        }.coerceAtLeast(1)
        // Whole in one column, the page's height in two; in between it closes in gradually, and a scrolled lead with it.
        val leadLimit = when (rise) {
            0f -> LeadUnboundedPx
            1f -> viewport
            else -> lerp(maxOf(leadFullPx.intValue, viewport), viewport, rise)
        }
        val leadBlock = leadParts.first().measure(Constraints.fitPrioritizingWidth(leadWidth, leadWidth, 0, leadLimit))
        val trailBlock = trailParts.first().measure(Constraints(minWidth = trailWidth, maxWidth = trailWidth))
        val narrowTop = leadPx.intValue + gapPx
        anchor.distancePx = narrowTop - wideTop.roundToPx()
        // A seat still open under the lead holds the trail off it. Its pebbles return to (or leave) the top of the trail as it closes
        // (or opens), so the two heights cancel and the pebbles below stay put; the scroll has nothing to make up for.
        val trailTop = narrowTop + (seatPx.intValue * (1f - rise) - anchor.distancePx * rise).roundToInt()
        val trailX = gutterPx + ((leadWidth + gapPx) * slide).roundToInt()
        layout(constraints.maxWidth, maxOf(viewport, trailTop + trailBlock.height)) {
            // A layer, so holding the lead still while the trail scrolls only moves it, and one column does not even read the scroll.
            leadBlock.placeRelativeWithLayer(gutterPx, 0, zIndex = if (leadOnTop()) 1f else 0f) {
                translationY = if (rise == 0f) 0f else scroll.value - (minOf(scroll.value, leadBlock.height) * (1f - rise)).roundToInt().toFloat()
            }
            trailBlock.placeRelative(trailX, trailTop)
        }
    }
}

/** Hands this element's height to [report] as it is measured, in time for the parent that places its neighbour by it. */
private fun Modifier.reportHeight(report: (Int) -> Unit): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    report(placeable.height)
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}
