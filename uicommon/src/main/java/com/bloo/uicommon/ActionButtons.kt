package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One thing a person can do: what the button says, its glyph, how much it should stand out, and what it does. A screen describes its
 * actions as a list of these and [ActionButtons] lays them out, so no screen places buttons one by one.
 */
data class UiAction(
    val label: String,
    val icon: ImageVector? = null,
    val emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    val enabled: Boolean = true,
    val pending: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * A set of actions as one group of pill buttons: an optional quiet [title] over them, the buttons sharing lines by label width and
 * wrapping when they do not fit. The app's one way to put a row of actions anywhere: a card's foot, a link list, a dialog's extras.
 * Nothing is drawn for an empty list, so a group whose actions all depend on the car simply disappears.
 */
@Composable
fun ActionButtons(actions: List<UiAction>, modifier: Modifier = Modifier, title: String? = null) {
    if (actions.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        if (title != null) LabelText(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExpressiveButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = GapRow, lineSpacing = GapRow) {
            actions.forEach { a ->
                if (a.icon != null) {
                    MorphActionButton(label = a.label, icon = a.icon, onClick = a.onClick, enabled = a.enabled, pending = a.pending, emphasis = a.emphasis)
                } else {
                    MorphTextButton(text = a.label, onClick = a.onClick, enabled = a.enabled, pending = a.pending, emphasis = a.emphasis)
                }
            }
        }
    }
}
