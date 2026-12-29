package com.bloo.uicommon

import androidx.compose.ui.layout.layoutId
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One headed group inside a pebble (Car info, Diagnostics): a heading with its glyph and, optionally, a one-word verdict at the
 * right, then the group's rows on a faint inset panel so groups read as groups and not as one long list. With [panel] false
 * the content (a row of buttons) sits directly under the heading.
 */
@Composable
fun PebbleSection(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    panel: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        SectionHeading(title, icon, trailing = trailing, trailingColor = trailingColor)
        if (panel) {
            // Its facts are tiles, two across where they fit, rather than a column of label and value lines.
            androidx.compose.runtime.CompositionLocalProvider(LocalFactTiles provides true) {
                TileColumns(GapRow) { content(TileScope) }
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow), content = content)
        }
    }
}

/** True inside a section's panel, where a label-and-value row draws itself as a tile (see [TileColumns]). */
val LocalFactTiles = androidx.compose.runtime.compositionLocalOf { false }

private object TileScope : ColumnScope {
    override fun Modifier.align(alignment: androidx.compose.ui.Alignment.Horizontal): Modifier = this
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier = this
    override fun Modifier.alignBy(alignmentLineBlock: (androidx.compose.ui.layout.Measured) -> Int): Modifier = this
    override fun Modifier.alignBy(alignmentLine: androidx.compose.ui.layout.VerticalAlignmentLine): Modifier = this
}

/** Marks a [FactTile][StatusRow]: the only children asked how wide they would like to be. */
internal const val FactTileId = "factTile"

/**
 * Two equal columns of fact tiles in reading order; a tile too wide for half takes a whole line, and tiles on a line share its
 * height. Anything else in the panel gets a line of its own and is simply measured: asking an arbitrary layout for its preferred
 * size crashes some (anything that composes while measuring, and grids written for a known width).
 */
@Composable
private fun TileColumns(gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val half = ((width - gapPx) / 2).coerceAtLeast(0)
        fun narrow(i: Int) = measurables[i].layoutId == FactTileId &&
            measurables[i].maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) <= half
        val fits = BooleanArray(measurables.size) { narrow(it) }
        val placed = mutableListOf<List<androidx.compose.ui.layout.Placeable>>()
        var i = 0
        while (i < measurables.size) {
            if (fits[i] && i + 1 < measurables.size && fits[i + 1]) {
                val pair = listOf(measurables[i], measurables[i + 1])
                val h = pair.maxOf { it.minIntrinsicHeight(half) }
                placed += pair.map { it.measure(androidx.compose.ui.unit.Constraints(minWidth = half, maxWidth = half, minHeight = h)) }
                i += 2
            } else {
                // Alone on its line it takes all of it: half a line left empty read as something missing.
                placed += listOf(measurables[i].measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width)))
                i += 1
            }
        }
        val height = placed.sumOf { line -> line.maxOf { it.height } } + gapPx * (placed.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            placed.forEach { line ->
                line.forEachIndexed { column, p -> p.placeRelative(column * (half + gapPx), y) }
                y += line.maxOf { it.height } + gapPx
            }
        }
    }
}
