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
            Column(
                Modifier.tonePanel(PanelTone.Subtle, PanelShape, PaddingValues(GapGroup)),
                verticalArrangement = Arrangement.spacedBy(GapGroup),
                content = content,
            )
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow), content = content)
        }
    }
}
