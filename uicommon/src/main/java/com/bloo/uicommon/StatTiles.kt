package com.bloo.uicommon

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints

/** One headline figure: [value] large, [label] under it, in the error colour when [alert]. */
data class StatTile(val label: String, val value: String, val alert: Boolean = false)

/**
 * The few figures that matter most, large, side by side: the top of a panel, above its detail rows. Three to a line, so each stays
 * readable; four make a two-by-two grid (a lone fourth tile looked stranded, and a long figure fits half the width). Fewer to a
 * line when a figure or its name would be cut off there (narrow card, large text, long translation).
 */
@Composable
fun StatTiles(tiles: List<StatTile>, modifier: Modifier = Modifier) {
    if (tiles.isEmpty()) return
    val gapDp = GapRow
    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            tiles.forEach { tile ->
                FactTile(tile.label, tile.value, alert = tile.alert)
            }
        },
    ) { measurables, constraints ->
        val gap = gapDp.roundToPx()
        var perLine = if (measurables.size == 4) 2 else 3
        val widest = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        // Asked for its preferred size, a parent gives no width limit: the tiles' own widths are the answer then.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else widest * perLine + gap * (perLine - 1)
        while (perLine > 1 && widest * perLine + gap * (perLine - 1) > width) perLine--
        // A short last line keeps the tiles their width, rather than stretching to fill.
        val tileWidth = (width - gap * (perLine - 1)) / perLine
        val lines = measurables.chunked(perLine).map { line ->
            val height = line.maxOf { it.maxIntrinsicHeight(tileWidth) }
            line.map { it.measure(Constraints.fixed(tileWidth, height)) }
        }
        layout(width, lines.sumOf { it.first().height } + gap * (lines.size - 1)) {
            var y = 0
            lines.forEach { line ->
                line.forEachIndexed { i, tile -> tile.placeRelative(i * (tileWidth + gap), y) }
                y += line.first().height + gap
            }
        }
    }
}
