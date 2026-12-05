package com.bloo.uicommon

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Every size an icon is drawn at, so the same kind of icon is the same size on every screen. */
object IconSize {
    /** Inside a small chip. */
    val Chip: Dp = 12.dp

    /** Beside a line of text. */
    val Inline: Dp = 16.dp

    /** Inside a button (the same as [ButtonIconSize]). */
    val Button: Dp = ButtonIconSize

    /** At the start of a row, a field or a pill. */
    val Row: Dp = 20.dp

    /** A control's or a card header's own glyph. */
    val Feature: Dp = 22.dp

    /** Material's own default, for an icon that sets no size of its own (a field's trailing toggle, a chip's mark). */
    val Standard: Dp = 24.dp

    /** A watch control's glyph, read at arm's length. */
    val Large: Dp = 26.dp

    /** The one big glyph of a screen or a tile. */
    val Hero: Dp = 36.dp
}

/** An icon at one of the [IconSize] steps: the one way to put an icon on screen. [description] null marks it decorative. */
@Composable
fun BlooIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = IconSize.Row,
    tint: Color = LocalContentColor.current,
    description: String? = null,
) {
    Icon(icon, contentDescription = description, modifier = modifier.size(size), tint = tint)
}
