package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

/** A drop shadow at the theme's weight: full in dark, a soft contact shadow in light (heavy black on pale smudges). */
fun Modifier.themedDropShadow(
    shape: Shape,
    dark: Boolean,
    blurRadius: Dp = BlooGlass.Shadow.DarkRaised.blur,
    offsetY: Dp = BlooGlass.Shadow.DarkRaised.dropY,
): Modifier = this.dropShadow(
    shape,
    color = Color.Black.copy(alpha = if (dark) BlooGlass.Shadow.DarkRaised.alpha else BlooGlass.Shadow.LightContact.alpha),
    blurRadius = blurRadius,
    offsetY = offsetY,
)
