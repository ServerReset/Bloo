package com.bloo.uicommon

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The track's layout: [n] children sharing the width by [weights], read only in measure and draw so
 * the spring re-lays-out the track every frame without recomposing it.
 */
@Composable
internal fun SegmentTrack(
    n: Int,
    weights: () -> FloatArray,
    gap: Dp,
    height: Dp,
    widths: FloatArray,
    position: () -> Float,
    shown: () -> Float,
    indicatorColor: Color,
    segmentShape: RoundedCornerShape,
    modifier: Modifier,
    segment: @Composable (Int) -> Unit,
) {
    // The highlight, the drag maths and the hit-testing all count segments from the left, so the track stays left-to-right
    // in a mirrored layout (the order of the labels is the one thing that does not flip).
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) { SegmentTrackLtr(n, weights, gap, height, widths, position, shown, indicatorColor, segmentShape, modifier, segment) }
}

@Composable
private fun SegmentTrackLtr(
    n: Int,
    weights: () -> FloatArray,
    gap: Dp,
    height: Dp,
    widths: FloatArray,
    position: () -> Float,
    shown: () -> Float,
    indicatorColor: Color,
    segmentShape: RoundedCornerShape,
    modifier: Modifier,
    segment: @Composable (Int) -> Unit,
) {
    // Reused by every draw: the indicator animates frame by frame, and two fresh FloatArrays per frame
    // were pure garbage on the watch and the phone alike.
    val lefts = remember(n) { FloatArray(n) }
    val rights = remember(n) { FloatArray(n) }
    Layout(
        content = { for (i in 0 until n) Box(Modifier.layoutId(i)) { segment(i) } },
        modifier = modifier
            .height(height)
            // Brushes are cached by size and the per-frame fade is the draw alpha: the sheen and rim
            // used to be rebuilt (with their colour lists) on every frame of the selection spring.
            .drawWithCache {
                val sheen = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.White.copy(alpha = BlooGlass.PillSheen),
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = BlooGlass.PillShade),
                    startY = 0f,
                    endY = size.height,
                )
                val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to Color.White.copy(alpha = BlooGlass.PillRimTop),
                    1f to Color.White.copy(alpha = BlooGlass.PillRimBottom),
                    startY = 0f,
                    endY = size.height,
                )
                onDrawBehind {
                val vis = shown()
                if (vis <= 0.01f) return@onDrawBehind
                val g = gap.toPx()
                // Left and right edge of every segment, from the widths the last layout settled on.
                var x = 0f
                for (i in 0 until n) {
                    lefts[i] = x
                    x += widths[i]
                    rights[i] = x
                    x += g
                }
                // The highlight: edges blended between the two segments it is travelling across.
                val p = position().coerceIn(0f, (n - 1).toFloat())
                val i = p.toInt().coerceAtMost(n - 1)
                val j = (i + 1).coerceAtMost(n - 1)
                val f = p - i
                val l = lefts[i] + (lefts[j] - lefts[i]) * f
                val r = rights[i] + (rights[j] - rights[i]) * f
                // Tinted glass, not a flat chip: the slider's own fill treatment — a horizontal gradient
                // from the fill-tail alpha to the full derived colour, under a top sheen and a bright rim.
                val topLeft = Offset(l, 0f)
                val sz = Size((r - l).coerceAtLeast(0f), size.height)
                // From the shape, so a full pill gets a pill highlight (every picker defaults to a full pill).
                val corner = CornerRadius(segmentShape.topStart.toPx(sz, this))
                val fill = androidx.compose.ui.graphics.Brush.horizontalGradient(
                    listOf(indicatorColor.copy(alpha = BlooGlass.SliderFillTail), indicatorColor),
                    startX = l,
                    endX = r.coerceAtLeast(l + 1f),
                )
                drawRoundRect(fill, topLeft, sz, corner, alpha = vis)
                drawRoundRect(sheen, topLeft, sz, corner, alpha = vis)
                drawRoundRect(
                    rim,
                    topLeft, sz, corner,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                    alpha = vis,
                )
                }
            },
    ) { measurables, constraints ->
        val g = gap.roundToPx()
        val full = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
        val free = (full - g * (n - 1)).coerceAtLeast(0)
        val h = constraints.maxHeight.takeIf { it != Constraints.Infinity } ?: height.roundToPx()
        val naturals = FloatArray(n) { measurables[it].maxIntrinsicWidth(h).toFloat() }
        val fitted = fitSegmentWidths(free.toFloat(), weights(), naturals)
        for (i in 0 until n) widths[i] = fitted[i]
        var left = 0
        val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(fitted[i].toInt().coerceAtLeast(0), h)) }
        layout(full, h) {
            placeables.forEachIndexed { i, p ->
                p.placeRelative(left, 0)
                left += p.width + g
            }
        }
    }
}
