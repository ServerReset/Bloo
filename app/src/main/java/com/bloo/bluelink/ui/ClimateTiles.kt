package com.bloo.bluelink.ui

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.panelColor

import com.bloo.uicommon.PanelShape



import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.lowPowerCalm
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow

/** A feature in the tile grid: what it is, whether it is on, and a line of detail under its name. */
internal class ClimateTile(val label: String, val icon: ImageVector, val active: Boolean, val detail: String?, val onTap: () -> Unit)

/** The feature tiles, two to a row (one when a word would break), each the same height; an odd one out takes the row's full width. */
@Composable
internal fun ClimateTileGrid(tiles: List<ClimateTile>) {
    // The widest word any tile shows: under it, half the width would break that word, so each tile takes a row.
    var widest = 0.dp
    tiles.forEach { tile ->
        widest = maxOf(widest, com.bloo.uicommon.rememberWordWidth(tile.label, com.bloo.uicommon.SecondaryTextStyle()))
        tile.detail?.let { widest = maxOf(widest, com.bloo.uicommon.rememberWordWidth(it, com.bloo.uicommon.SecondaryTextStyle())) }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val perRow = if (widest <= (maxWidth - GapRow) / 2 - GapHairline * 2) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
            tiles.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                    row.forEach { tile -> ClimateTileCell(tile, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ClimateTileCell(tile: ClimateTile, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    // Read in the draw phase, not here: the fill's animation then repaints the tile without recomposing it every frame.
    val fill = animateColorAsState(
        targetValue = if (tile.active) scheme.primaryContainer else panelColor(PanelTone.Neutral),
        animationSpec = lowPowerCalm(Spring.StiffnessMediumLow),
        label = "climateTileFill",
    )
    val ink = if (tile.active) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Column(
        modifier
            .heightIn(min = com.bloo.uicommon.BlooSize.ClimateTileMinH)
            .clip(PanelShape)
            .drawBehind { drawRect(fill.value) }
            .clickable(role = Role.Button, onClickLabel = tile.label, onClick = tile.onTap)
            .padding(horizontal = GapHairline, vertical = GapGroup),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        com.bloo.uicommon.BlooIcon(tile.icon, size = com.bloo.uicommon.IconSize.Feature, tint = ink)
        Spacer(Modifier.height(GapHairline))
        DsText(tile.label, role = DsTextRole.Secondary, color = ink, textAlign = TextAlign.Center, maxLines = 3)
        tile.detail?.let { DsCaption(it, color = ink) }
    }
}
