package com.bloo.uicommon

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp

/*
 * How every dialog fits its window: a bounded card when there is room, the whole (safe) window when there is not. Inside, the
 * buttons stay pinned under a scrolling body; only when even that does not fit does the whole card scroll, so an action is
 * never out of reach.
 */

/** True where a window is too small to spend any of it on margins around a dialog: split screen, a cover screen, a phone on its side. */
public fun isTinyWindow(width: Dp, height: Dp): Boolean = width < 300.dp || height < 440.dp

/** True inside a dialog that fills its window (see [isTinyWindow]): it drops its ornament and tightens its padding. */
public val LocalDialogTiny = staticCompositionLocalOf { false }

/** The share of the room a bounded dialog may take, so the page behind stays visible above and below. */
private const val BoundedHeightShare = 0.9f

/**
 * [header], a scrolling [body] and [buttons], in the height the parent offers. The body gets whatever the other two leave, but
 * never less than [BlooSize.DialogMinBody]; past that the whole column scrolls. [fill] takes all the height, buttons at the foot.
 */
@Composable
internal fun DialogSections(
    fill: Boolean,
    padding: Dp,
    gap: Dp,
    modifier: Modifier,
    scroll: ScrollState,
    header: @Composable () -> Unit,
    body: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    // Written by the measure pass outside the scroll, read by the one inside it, in the same frame.
    val room = remember { IntArray(1) }
    Layout(
        contents = listOf(header, body, buttons),
        modifier = modifier
            .layout { measurable, c ->
                val limit = if (!c.hasBoundedHeight || fill) c.maxHeight else (c.maxHeight * BoundedHeightShare).toInt()
                room[0] = limit
                val min = if (fill && c.hasBoundedHeight) limit else 0
                val p = measurable.measure(c.copy(minHeight = min, maxHeight = limit))
                layout(p.width, p.height) { p.place(0, 0) }
            }
            .blooScrollbar(scroll)
            .verticalScroll(scroll),
    ) { (headers, bodies, actions), c ->
        val pad = padding.roundToPx()
        val space = gap.roundToPx()
        val width = (c.maxWidth - pad * 2).coerceAtLeast(0)
        val loose = Constraints(minWidth = width, maxWidth = width)
        val top = headers.first().measure(loose)
        val foot = actions.first().measure(loose)
        val rest = top.height + foot.height + space * 2 + pad * 2
        val bodyMax = if (room[0] == Constraints.Infinity) {
            Constraints.Infinity
        } else {
            maxOf(BlooSize.DialogMinBody.roundToPx(), room[0] - rest)
        }
        val middle = bodies.first().measure(loose.copy(maxHeight = bodyMax))
        val height = maxOf(c.minHeight, rest + middle.height)
        layout(c.maxWidth, height) {
            top.place(pad, pad)
            middle.place(pad, pad + top.height + space)
            foot.place(pad, height - pad - foot.height)
        }
    }
}
