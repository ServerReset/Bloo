package com.bloo.uicommon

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

/** Two equal columns in reading order; a child too wide for half the width takes a whole line. Tiles on a line share its height. */
@Composable
private fun TileColumns(gap: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val half = ((width - gapPx) / 2).coerceAtLeast(0)
        val wide = measurables.map { it.maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) > half }
        val lines = mutableListOf<List<Int>>()
        var i = 0
        while (i < measurables.size) {
            if (!wide[i] && i + 1 < measurables.size && !wide[i + 1]) {
                lines += listOf(i, i + 1)
                i += 2
            } else {
                lines += listOf(i)
                i += 1
            }
        }
        val placed = lines.map { line ->
            // A tile alone on its line takes all of it: half a line left empty read as something missing.
            val w = if (line.size == 1) width else half
            val h = line.maxOf { measurables[it].minIntrinsicHeight(w) }
            line.map { measurables[it].measure(androidx.compose.ui.unit.Constraints(minWidth = w, maxWidth = w, minHeight = h)) }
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
