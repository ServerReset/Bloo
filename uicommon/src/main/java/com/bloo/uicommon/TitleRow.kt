package com.bloo.uicommon

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * A title on one line: an optional [leading] mark (a badge), the [title] taking the width, and an optional [trailing] control (a
 * delete, a save, a chevron) at the end. The one header row for a dialog, an editor, a sub-card and a preview card.
 */
@Composable
fun TitleRow(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = PrimaryTextStyle(),
    color: Color = Color.Unspecified,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(GapRow))
        }
        // A trailing control drops under the title before it would break one of the title's words.
        FitOrStack(
            startMin = rememberWordWidth(title, style.copy(fontWeight = FontWeight.Bold)),
            modifier = Modifier.weight(1f),
            gap = GapRow,
            start = { RevealText(title, style = style, fontWeight = FontWeight.Bold, color = color, modifier = Modifier.fillMaxWidth()) },
            end = { if (trailing != null) Row(verticalAlignment = Alignment.CenterVertically, content = trailing) },
        )
    }
}
