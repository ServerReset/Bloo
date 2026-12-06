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
    /** A toggle that is on: the primary fill (a widget's chosen controls). */
    val active: Boolean = false,
    /** A quiet action, a step back from the others (muted text): "Check for updates" beside sign-in's own actions. */
    val quiet: Boolean = false,
    /**
     * Why this action is greyed out, one short line under the group (e.g. "Needs a Kia Connect subscription"). Only read while
     * [enabled] is false: a disabled action stays visible with its reason rather than being hidden.
     */
    val unavailableReason: String? = null,
    val onClick: () -> Unit,
)

/**
 * A set of actions as one group of pill buttons: an optional quiet [title] over them, the buttons sharing lines by label width and
 * wrapping when they do not fit. The app's one way to put a row of actions anywhere: a card's foot, a link list, a dialog's extras.
 * Nothing is drawn for an empty list, so a group whose actions all depend on the car simply disappears.
 */
@Composable
fun ActionButtons(actions: List<UiAction>, modifier: Modifier = Modifier, title: String? = null) {
    // (See below: every action is the one text button.)
    if (actions.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        if (title != null) LabelText(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ExpressiveButtonGroup(modifier = Modifier.fillMaxWidth(), spacing = GapRow, lineSpacing = GapRow) {
            // One button for every action, so they all press the same way (a missing icon is the standard one for the label).
            // A lone button may swell to fill its line when pressed; buttons sharing a line must not shove each other (fillOnPress).
            val alone = actions.size == 1
            val quietInk = MaterialTheme.colorScheme.onSurfaceVariant
            actions.forEach { a ->
                MorphTextButton(
                    text = a.label, onClick = a.onClick, enabled = a.enabled, pending = a.pending, emphasis = a.emphasis, icon = a.icon,
                    active = a.active, fillOnPress = alone,
                    contentColor = if (a.quiet) quietInk else androidx.compose.ui.graphics.Color.Unspecified,
                )
            }
        }
        // The reasons for greyed actions, one line each, under the buttons they explain.
        actions.forEach { a ->
            if (!a.enabled && a.unavailableReason != null) SecondaryText("${a.label}: ${a.unavailableReason}")
        }
    }
}
