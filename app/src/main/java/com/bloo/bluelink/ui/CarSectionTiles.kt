package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.BlooIcon
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.GapHairline
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.IconSize
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.rememberWordWidth
import com.bloo.uicommon.roomForTextIsNarrow

/** One part of a car's settings, opened by its tile. */
internal class CarSection(val label: String, val icon: ImageVector)

/**
 * A car's settings as a row of tiles, one per part, with the chosen part below: everything the car has is in view at once
 * instead of one long column. The tiles share the width; where a name would not fit whole they wrap to three a row, and at very
 * large text they are their symbols alone (still named for a screen reader).
 */
@Composable
internal fun CarSectionTiles(sections: List<CarSection>, selected: Int, onSelect: (Int) -> Unit) {
    val symbols = roomForTextIsNarrow()
    val style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    val widest = sections.map { rememberWordWidth(it.label, style) }.max()
    val haptics = LocalHaptics.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = widest + GapHairline * 2
        val perRow = when {
            symbols -> if (maxWidth >= ButtonTargetHeight * sections.size) sections.size else 3
            cell * sections.size + GapHairline * (sections.size - 1) <= maxWidth -> sections.size
            else -> 3
        }
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(GapHairline)) {
            sections.indices.chunked(perRow).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapHairline)) {
                    row.forEach { i ->
                        val on = i == selected
                        val section = sections[i]
                        Surface(
                            modifier = Modifier.weight(1f)
                                .selectable(selected = on, role = Role.Tab) { haptics?.tick(); onSelect(i) }
                                .then(if (symbols) Modifier.semantics { contentDescription = section.label } else Modifier),
                            shape = if (on) MaterialTheme.shapes.large else MaterialTheme.shapes.small,
                            color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            Column(
                                Modifier.fillMaxWidth().heightIn(min = ButtonTargetHeight).padding(vertical = GapRow),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(GapHairline, Alignment.CenterVertically),
                            ) {
                                BlooIcon(section.icon, size = IconSize.Feature)
                                if (!symbols) androidx.compose.material3.Text(section.label, style = style, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}
