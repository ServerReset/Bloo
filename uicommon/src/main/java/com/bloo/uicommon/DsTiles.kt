package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
            tiles.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(GapHairline)) {
                    row.forEach { tile ->
                        Box(Modifier.weight(1f).fillMaxHeight(), propagateMinConstraints = true) { TileButton(tile, symbolsOnly) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TileButton(tile: DsTile, symbolsOnly: Boolean) {
    MorphButton(
        onClick = tile.onClick,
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
