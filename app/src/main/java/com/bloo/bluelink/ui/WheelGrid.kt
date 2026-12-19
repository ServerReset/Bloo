package com.bloo.bluelink.ui

import com.bloo.uicommon.DsLabel

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import com.bloo.uicommon.PanelTone
import com.bloo.uicommon.tonePanel

import com.bloo.uicommon.PanelShape


import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.SectionHeading
import androidx.compose.ui.graphics.Color

/** Four wheels as a two-by-two grid (front pair above rear pair), each a label over its state, a warning in the error colour. */
@Composable
internal fun WheelGrid(wheels: List<DiagRow>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
        wheels.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                pair.forEach { wheel ->
                    Column(Modifier.weight(1f)) {
                        DsText(
                            wheel.label,
                            role = DsTextRole.Secondary,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        com.bloo.uicommon.DsLabel(wheel.value,
                            color = if (wheel.value == com.bloo.bluelink.ui.strings.LocalBlooStrings.current.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                            maxLines = 1,
                        )
                    }
                }
                // A lone wheel keeps its half of the row.
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
