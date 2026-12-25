package com.bloo.bluelink.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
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
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import kotlin.math.roundToInt

/** How wide, in dp, the band is over which a car's columns turn into two: the reflow eases across it rather than switching at its edge. */
private const val TwoColumnRampDp = 12f

/**
 * The garage's column change as one motion from the car count it started at ([from]) to the one it is
 * going to ([to]), with [columns] easing between. The reflow and block width are eased between their
 * values in the two end layouts, not derived from the in-between count, so a width equal at both ends
 * stays constant (no squash and stretch opening to full screen). At rest both read the live window width.
 *
 * Over that grid lies [open], 0 (the cars share the window) to 1 (one car fills it). Everything is a plain function of it, so
 * closing is opening backwards and it can turn round anywhere. The car grows out of its own slot: the pager holds its page at
 * [slotPx] while the page widens, and the cars beside it step aside at their own width, drawing back and fading as they near the window's edge.
 */
@androidx.compose.runtime.Stable
internal class ColumnMotion(
    private val columns: State<Float>,
    private val from: State<Float>,
    private val to: State<Float>,
    private val widthDp: () -> Float,
    private val open: State<Float> = mutableFloatStateOf(0f),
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

    /** How far the opening car has spread over the window: in step with its pebbles' way to the side, so they never leave its page. */
    private fun spread(): Float = reflowSlide(open.value)

    /** The reflow the cars have side by side, which the ones stepping aside keep. */
    private val gridReflow: Float get() = lerp(reflowAt(from.value), reflowAt(to.value), progress())

    private fun gridBlockDp(): Float = lerp(blockAt(from.value), blockAt(to.value), progress())

    /** The reflow, 0 (one column) to 1 (two): read only in measure and draw, so driving it never recomposes the car. */
    val reflow: State<Float> = object : State<Float> {
        override val value: Float get() = lerp(gridReflow, reflowAt(1f), open.value)
    }

    /** [reflow] for one page: a car stepping [aside] keeps the arrangement it has beside the others. */
    fun reflowOf(aside: () -> Boolean): State<Float> = object : State<Float> {
        override val value: Float get() = if (aside()) gridReflow else reflow.value
    }

    /** The width, in dp, each of a car's blocks is laid out at right now. Read in the measure phase. */
    fun blockWidthDp(aside: Boolean = false): Float = if (aside) gridBlockDp() else lerp(gridBlockDp(), blockAt(1f), spread())

    /** One car's width beside the others, in a window [available] px wide. */
    fun gridPagePx(available: Int): Int = (available / columns.value.coerceAtLeast(1f)).roundToInt().coerceAtLeast(1)

    /** The window's width in px, for a page that only knows its own. */
    fun windowPx(density: androidx.compose.ui.unit.Density): Int = (widthDp() * density.density).roundToInt()

    /** The pager's page width right now. */
    fun pagePx(available: Int): Int = lerp(gridPagePx(available).toFloat(), available.toFloat(), spread()).roundToInt()

    /** Where the car opened from [slot] starts: in its slot, moving to the window's edge as it opens. */
    fun slotPx(slot: Int, available: Int): Int = lerp((slot * gridPagePx(available)).toFloat(), 0f, spread()).roundToInt()

    /** Whether a car is on its way to or from the full window. */
    val moving: Boolean get() = open.value > 0f && open.value < 1f

    /** How much of the car [ahead] pages from the one opening out of [slot] the window's edge would cut off, 0 to 1. */
    fun asideCut(ahead: Int, slot: Int, available: Int): Float {
        val own = gridPagePx(available)
        val page = pagePx(available)
        val anchor = slotPx(slot, available)
        val shown = if (ahead > 0) available - (anchor + ahead * page) else anchor + (ahead + 1) * page
        return (1f - shown / own.toFloat()).coerceIn(0f, 1f)
    }
    /** How visible a car stepping aside is: it fades as the opening car spreads, and sooner where the edge would [cut] it. */
    fun asideAlpha(cut: Float): Float = minOf(1f - smooth(spread() / AsideGone), 1f - smooth(cut / AsideCutGone))
}

/** How far the opening car has spread when the cars beside it are gone. */
private const val AsideGone = 0.7f
/** How much of a car stepping aside the window's edge may reach before it is gone, and how far it draws back meanwhile. */
private const val AsideCutGone = 0.55f
internal const val AsideRecede = 0.35f

/** Where the sideways part of the column change ends, and where the upward part starts: the trail clears the lead before it rises beside it. */
private const val SlideEnd = 0.68f
private const val RiseStart = 0.38f

/** Taller than any car page: the one-column lead shows whole and never scrolls inside itself. */
private const val LeadUnboundedPx = 200_000

private fun smooth(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

/** How far the trail has moved sideways into the second column at [progress]. */
internal fun reflowSlide(progress: Float): Float = smooth(progress / SlideEnd)

/** How far the trail has risen from under the lead to the top of the page at [progress]. */
internal fun reflowRise(progress: Float): Float = smooth((progress - RiseStart) / (1f - RiseStart))

/** How far each pebble follows the one above it on the way up, and how many do: a ripple through the stack, not a parade. */
private const val LagStep = 0.035f
private const val LagRows = 4

/** The progress the pebble at [index] is at when the stack is at [progress]: behind it on the way, together at both ends. */
internal fun laggedProgress(progress: Float, index: Int): Float =
    progress - index.coerceIn(0, LagRows) * LagStep * 4f * progress * (1f - progress)

/** The trail's rows read how far they hang below their place while the stack rises (see [laggedProgress]). Null outside a [ReflowPair]. */
internal val LocalReflowLag = androidx.compose.runtime.staticCompositionLocalOf<((Int) -> Int)?> { null }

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

    /** The part of the trail's rise at [rise] that is seen, in px of a whole one: what the scroll makes up for does not move. */
    fun seenPx(rise: Float): Float = if (rise <= 0f) 0f else (owed / rise).coerceIn(0f, distancePx.coerceAtLeast(0).toFloat())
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
    val rowGap = GapRow
    val lag: (Int) -> Int = remember(progress) {
        { index ->
            val p = progress.value
            if (p <= 0f || p >= 1f) 0
            else ((reflowRise(p) - reflowRise(laggedProgress(p, index))) * anchor.seenPx(reflowRise(p))).roundToInt()
        }
    }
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
            { Box(Modifier.semantics { isTraversalGroup = true }) { CompositionLocalProvider(LocalReflowLag provides lag, content = trail) } },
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
        // The seat's own top gap stands in for the trail's, which then follows it at the stack's row gap.
        val seatHold = (seatPx.intValue - gapPx + rowGap.roundToPx()).coerceAtLeast(0)
        val trailTop = narrowTop + (seatHold * (1f - rise) - anchor.distancePx * rise).roundToInt()
        val trailX = gutterPx + ((leadWidth + gapPx) * slide).roundToInt()
        layout(constraints.maxWidth, maxOf(viewport, trailTop + trailBlock.height)) {
            // A layer, so holding the lead still while the trail scrolls only moves it, and one column does not even read the scroll.
            // Over the trail while they part, so the pebbles come out from under the car and never cross it.
            leadBlock.placeRelativeWithLayer(gutterPx, 0, zIndex = if (leadOnTop() || (p > 0f && p < 1f)) 1f else 0f) {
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
