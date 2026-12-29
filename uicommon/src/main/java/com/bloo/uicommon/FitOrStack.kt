package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * The app's one answer to a row that is too narrow (a small phone, a split window, the largest text): words stay whole, so
 * what does not fit moves to its own line or drops to its icon, never squeezes. Ask [rememberWordWidth] what a text needs,
 * then lay the pair out with [FitOrStack].
 */

/** The width of the widest single word in [text]: the least a text needs to wrap only between words. */
@Composable
fun rememberWordWidth(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, density) {
        val widest = text.split(' ', '\n').maxOfOrNull { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width } ?: 0
        with(density) { widest.toDp() }
    }
}

/** The width [text] takes on one line. */
@Composable
fun rememberLineWidth(text: String, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, density) {
        with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() }
    }
}

/**
 * [start] and [end] side by side, centred on each other, while [start] can still have [startMin]; otherwise [end] drops
 * below, against the far edge. Side by side, [start] takes what [end] leaves, and [end] may shrink down to [endMin] (a
 * button group that compacts to icons); null for an end that cannot shrink. A null [startMin] is [start]'s own one-line width.
 */
@Composable
fun FitOrStack(
    startMin: Dp?,
    modifier: Modifier = Modifier,
    endMin: Dp? = null,
    /** What [start] is given instead of [startMin] where [end] at its smallest leaves that much: a short name whole on one line. */
    startWant: Dp? = null,
    gap: Dp = 0.dp,
    /** Stacked, [end] sits under the middle of [start] rather than at its end edge. */
    centerStacked: Boolean = false,
    /** Stacked, the space above, between and under the two, so neither sits on the card's edge and the gaps match. */
    stackedSpacing: Dp = 0.dp,
    /** Told whether the two are stacked, for what sits beside this and has to line up differently then. */
    onStacked: ((Boolean) -> Unit)? = null,
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
) {
    Layout(contents = listOf(start, end), modifier = modifier) { (startMeasurables, endMeasurables), constraints ->
        // Unbounded when a parent asks how wide this wants to be: then the two simply sit side by side.
        val width = constraints.maxWidth
        val bounded = constraints.hasBoundedWidth
        fun left(taken: Int) = if (bounded) (width - taken).coerceAtLeast(0) else Constraints.Infinity
        val gapPx = if (endMeasurables.isEmpty()) 0 else gap.roundToPx()
        val least = startMin?.roundToPx() ?: startMeasurables.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val endNeeds = endMin?.roundToPx() ?: endMeasurables.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val liked = startWant?.roundToPx() ?: 0
        val wanted = if (liked > least && (!bounded || liked + gapPx + endNeeds <= width)) liked else least
        val stacked = bounded && endNeeds > 0 && wanted + gapPx + endNeeds > width
        val ends = endMeasurables.map {
            it.measure(Constraints(maxWidth = if (stacked) width else left(wanted + gapPx)))
        }
        val endWidth = ends.maxOfOrNull { it.width } ?: 0
        val endHeight = ends.maxOfOrNull { it.height } ?: 0
        val room = if (stacked || endWidth == 0) width else left(endWidth + gapPx)
        val starts = startMeasurables.map { it.measure(Constraints(minWidth = constraints.minWidth.coerceAtMost(room), maxWidth = room)) }
        val startWidth = starts.maxOfOrNull { it.width } ?: 0
        val startHeight = starts.maxOfOrNull { it.height } ?: 0
        val natural = if (stacked) maxOf(startWidth, endWidth) else startWidth + gapPx + endWidth
        val outer = natural.coerceIn(constraints.minWidth, width)
        val spacing = if (stacked && startHeight > 0) stackedSpacing.roundToPx() else 0
        val height = if (stacked) startHeight + endHeight + spacing * 3 else maxOf(startHeight, endHeight)
        onStacked?.invoke(stacked)
        layout(outer, height) {
            starts.forEach { it.placeRelative(0, if (stacked) spacing else (height - it.height) / 2) }
            ends.forEach {
                it.placeRelative(if (stacked && centerStacked) (outer - it.width) / 2 else outer - it.width, if (stacked) startHeight + spacing * 2 else (height - it.height) / 2)
            }
        }
    }
}

/** The least width at which [text] sits in two lines at most with its words whole. */
@Composable
fun rememberTwoLineWidth(text: String, style: TextStyle): Dp {
    val word = rememberWordWidth(text, style)
    val line = rememberLineWidth(text, style)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, density) {
        with(density) {
            var low = word.roundToPx()
            var high = maxOf(low, line.roundToPx() + 1)
            while (low < high) {
                val mid = (low + high) / 2
                if (measurer.measure(text, style, constraints = Constraints(maxWidth = mid)).lineCount > 2) low = mid + 1 else high = mid
            }
            high.toDp()
        }
    }
}

/** [rememberLineWidth] for a short phrase, which reads badly broken a word to a line; [rememberTwoLineWidth] for a longer one. */
@Composable
fun rememberPhraseWidth(text: String, style: TextStyle): Dp =
    if (text.trim().count { it == ' ' } < PhraseWords) rememberLineWidth(text, style) else rememberTwoLineWidth(text, style)

/** The most words that count as a short phrase. */
private const val PhraseWords = 3
