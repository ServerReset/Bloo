package com.bloo.uicommon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * The icon-only button: a [MorphButton] with a 40dp target and no padding. Quiet by default; [filled]
 * gives it the tonal circle (or the [emphasis] colour).
 */
@Composable
fun MorphIconButton(
    onClick: () -> Unit,
    /**
     * What a screen reader says for the button. Required: an icon has no words of its own.
     */
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    filled: Boolean = false,
    emphasis: ButtonEmphasis = ButtonEmphasis.Tonal,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    MorphButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = IconButtonMinWidth, minHeight = IconButtonMinWidth)
            .semantics(mergeDescendants = true) { contentDescription = description },
        enabled = enabled,
        interactionSource = interactionSource,
        containerColor = if (filled) emphasis.container() else Color.Transparent,
        contentColor = if (filled) emphasis.content() else LocalContentColor.current,
        border = if (filled) BorderStroke(BlooSize.HairlineStroke, scheme.outline.copy(alpha = BlooAlpha.Hairline)) else null,
        contentPadding = PaddingValues(BlooSize.Zero),
        minHeight = BlooSize.Zero,
        groupWeight = 0f,
    ) { content() }
}

/**
 * A unified selectable chip: a pill when unselected, morphing into a filled rounded box when
 * selected.
 */
@Composable
fun MorphChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val haptics = LocalHaptics.current
    val chipSelected = selected
    // Wrapped like every other button so a chip presses the same way.
    val chipSource = remember { MutableInteractionSource() }
    SafeExpansiveButton(interactionSource = chipSource, enabled = true) {
    // Pill when idle, primary fill + rounded box when selected.
    MorphButton(
        onClick = { onClick() },
        onClickHaptic = { haptics?.tick() },
        interactionSource = chipSource,
        active = selected,
        contentPadding = PaddingValues(horizontal = ChipPaddingH, vertical = GapRow),
        // Same target height as every other button.
        minHeight = ButtonTargetHeight,
        // `selected` semantics for TalkBack. Captured into a differently-named local because inside
        // semantics{} `selected` resolves to the SemanticsPropertyReceiver's property.
        modifier = modifier.semantics { this.selected = chipSelected },
    ) {
        // The shared label (compacts to glyphs when short on room); the filled container signals selection.
        if (icon != null) {
            MorphButtonLabel(icon, label, pending = false)
        } else {
            ButtonLabelText(label)
        }
    }
    }
}
