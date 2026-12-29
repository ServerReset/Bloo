package com.bloo.bluelink.ui

import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.PaddingValues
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
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
                        // Material 3 Expressive's toggle button: round at rest, it squeezes under the finger and squares when chosen.
                        ToggleButton(
                            checked = on,
                            onCheckedChange = { haptics?.tick(); onSelect(i) },
                            modifier = Modifier.weight(1f)
                                .semantics { role = Role.Tab; if (symbols) contentDescription = section.label },
                            shapes = ToggleButtonDefaults.shapesFor(ButtonTargetHeight),
                            colors = ToggleButtonDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ),
                            contentPadding = PaddingValues(0.dp),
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
