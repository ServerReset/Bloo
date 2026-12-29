package com.bloo.bluelink.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.bloo.uicommon.DsTile
import com.bloo.uicommon.DsTileGrid
import com.bloo.uicommon.roomForTextIsNarrow

/** One part of a car's settings, opened by its tile. */
internal class CarSection(val label: String, val icon: ImageVector)

/** A set of parts as tiles, the chosen one's content below: everything there is to set is in view at once instead of one long column. */
@Composable
internal fun CarSectionTiles(sections: List<CarSection>, selected: Int, onSelect: (Int) -> Unit) = DsTileGrid(
    sections.mapIndexed { i, section -> DsTile(section.label, section.icon, selected = i == selected) { onSelect(i) } },
    maxPerRow = sections.size,
    symbolsOnly = roomForTextIsNarrow(),
)
