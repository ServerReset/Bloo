package com.bloo.uicommon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One headline figure: [value] large, [label] under it, in the error colour when [alert]. */
data class StatTile(val label: String, val value: String, val alert: Boolean = false)

/**
 * The few figures that matter most, large, side by side: the top of a panel, above its detail rows. Three to a line, so each stays
 * readable; four make a two-by-two grid (a lone fourth tile looked stranded, and a long figure fits half the width).
 */
@Composable
fun StatTiles(tiles: List<StatTile>, modifier: Modifier = Modifier) {
    if (tiles.isEmpty()) return
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        val perLine = if (tiles.size == 4) 2 else 3
        tiles.chunked(perLine).forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                line.forEach { tile ->
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(BlooShape.InnerCorner))
                            .background(
                                if (tile.alert) scheme.errorContainer.copy(alpha = BlooAlpha.Panel)
                                else scheme.surfaceContainerHighest.copy(alpha = BlooAlpha.Wash),
                            )
                            .padding(horizontal = GapGroup, vertical = GapRow),
                    ) {
                        RevealText(
                            tile.value,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (tile.alert) scheme.error else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        RevealText(tile.label, style = SecondaryTextStyle(), color = secondaryTextColor(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // A short last line keeps the tiles their width, rather than stretching to fill.
                repeat(perLine - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
