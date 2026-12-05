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
