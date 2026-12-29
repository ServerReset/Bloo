package com.bloo.uicommon

import kotlin.math.roundToInt
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

/** One tile of a [DsTileGrid]: a symbol over its name, with an optional line of [detail]. [selected] fills it with the accent. */
class DsTile(
    val label: String,
    val icon: ImageVector?,
    val selected: Boolean = false,
    val detail: String? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The app's one grid of tiles: the parts of a car's settings, the climate features, the owner's links. Each tile is the app's own button
 * ([MorphButton]) with a panel's corner, which opens to a card's while pressed or chosen. As many share a row as fit whole words, up to
 * [maxPerRow]; the tiles of a row are as tall as its tallest, and a short last row fills the width. [symbolsOnly] drops the names where
 * there is no room for words, still spoken by a screen reader.
 */
@Composable
fun DsTileGrid(tiles: List<DsTile>, modifier: Modifier = Modifier, maxPerRow: Int = 3, symbolsOnly: Boolean = false) {
    if (tiles.isEmpty()) return
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val detailStyle = MaterialTheme.typography.labelSmall
    var widest = ButtonTargetHeight
    if (!symbolsOnly) {
        tiles.forEach { tile ->
            widest = maxOf(widest, rememberWordWidth(tile.label, style) + GapHairline * 2)
            tile.detail?.let { widest = maxOf(widest, rememberWordWidth(it, detailStyle) + GapHairline * 2) }
        }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fits = ((maxWidth + GapHairline) / (widest + GapHairline)).toInt().coerceAtLeast(1)
        // All of them on one row when they fit; otherwise no more than reads as a grid.
        val perRow = if (tiles.size <= minOf(fits, maxPerRow)) tiles.size else minOf(fits, maxPerRow, 3)
        Column(verticalArrangement = Arrangement.spacedBy(GapHairline)) {
            tiles.chunked(perRow).forEach { row -> TileRow(row, symbolsOnly) }
        }
    }
}

/**
 * One row of tiles, equal in width and as tall as the tallest. The pressed one stretches and its neighbours squash by what it takes, as
 * in every button group, so the row keeps its width. A neighbour gives only what its words can spare; a tile alone on
 * its row draws in a little instead. The presses are read in layout, so they recompose nothing.
 */
@Composable
private fun TileRow(row: List<DsTile>, symbolsOnly: Boolean) {
    val sources = remember(row.size) { List(row.size) { MutableInteractionSource() } }
    val presses = row.mapIndexed { i, tile -> expressivePressFraction(sources[i], tile.enabled) }
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val seam = GapHairline
    val pad = seam * 2
    val lines = row.map { if (symbolsOnly) ButtonTargetHeight else rememberLineWidth(it.label, style) + pad }
    val words = row.map { if (symbolsOnly) ButtonTargetHeight else rememberWordWidth(it.label, style) + pad }
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            // The row drives the widths, so the buttons leave their own size springs off.
            CompositionLocalProvider(LocalExpressiveGrowth provides true) {
                row.forEachIndexed { i, tile -> Box(propagateMinConstraints = true) { TileButton(tile, symbolsOnly, sources[i]) } }
            }
        },
    ) { measurables, constraints ->
        val n = measurables.size
        val gap = seam.roundToPx()
        val even = ((constraints.maxWidth - gap * (n - 1)) / n).coerceAtLeast(0)
        val height = measurables.maxOf { it.maxIntrinsicHeight(even) }
        val widths = FloatArray(n) { even.toFloat() }
        if (n == 1) {
            widths[0] = even * (1f - LoneTileSqueeze * presses[0].value)
        } else {
            for (i in 0 until n) {
                val press = presses[i].value
                if (press == 0f) continue
                val beside = listOf(i - 1, i + 1).filter { it in 0 until n }
                for (j in beside) {
                    // One line stays one line; a name already on two keeps its longest word whole.
                    val oneLine = lines[j].toPx()
                    val least = if (oneLine <= even) oneLine else words[j].toPx()
                    val given = minOf(even * TileStretch / beside.size, (even - least).coerceAtLeast(0f)) * press
                    widths[i] += given
                    widths[j] -= given
                }
            }
        }
        val placeables = measurables.mapIndexed { i, it -> it.measure(Constraints.fixed(widths[i].roundToInt().coerceAtLeast(0), height)) }
        layout(constraints.maxWidth, height) {
            var x = if (n == 1) (constraints.maxWidth - placeables[0].width) / 2 else 0
            placeables.forEach { it.placeRelative(x, 0); x += it.width + gap }
        }
    }
}

/** How much of its width a pressed tile takes from its neighbours, and how much one alone on its row draws in. */
private const val TileStretch = 0.24f
private const val LoneTileSqueeze = 0.05f

@Composable
private fun TileButton(tile: DsTile, symbolsOnly: Boolean, source: MutableInteractionSource) {
    MorphButton(
        onClick = tile.onClick,
        interactionSource = source,
        enabled = tile.enabled,
        active = tile.selected,
        shapeForCorner = { morph, _ -> tileShape(if (tile.selected) 1f else morph) },
        contentPadding = PaddingValues(horizontal = GapHairline, vertical = GapGroup),
        modifier = Modifier.fillMaxWidth().fillMaxHeight()
            .then(if (symbolsOnly) Modifier.semantics { contentDescription = tile.label } else Modifier),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(GapHairline, Alignment.CenterVertically)) {
            tile.icon?.let { BlooIcon(it, size = IconSize.Feature) }
            if (!symbolsOnly) {
                // Plain Text: a row sizes its tiles by intrinsics, which the revealing text roles cannot answer.
                Text(tile.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                tile.detail?.let { Text(it, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center) }
            }
        }
    }
}

private fun tileShape(morph: Float) = when (morph) {
    0f -> PanelShape
    1f -> CardShape
    else -> movingCorner(BlooShape.InnerCorner + (BlooShape.CardCorner - BlooShape.InnerCorner) * morph)
}
