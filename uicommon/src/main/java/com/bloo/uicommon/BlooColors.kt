package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Compose colour helpers. Not `com.bloo.bluelink.data.BlooColors` in :shared (packed-ARGB Int constants for
 * non-Compose surfaces); this one needs compose.ui.graphics so the two cannot merge. Foundation-only:
 * bare `Color`, never `MaterialTheme`.
 */
object BlooColors {
    /**
     * The default [MorphButton] fill: the highest surface tone pushed toward `onSurface` (more in dark
     * themes) so idle buttons contrast any surface without a border.
     */
    fun buttonContainer(surface: Color, onSurface: Color): Color {
        val dark = surface.luminance() < 0.5f
        return if (dark) lerp(surface, onSurface, 0.18f)
        else lerp(surface, onSurface, 0.20f)
    }

    /** The hero's two text colours, matching the dark and light tones the card has always used. */
    val HeroDarkText = Color(com.bloo.bluelink.data.BlooColors.heroDarkText)
    val HeroLightText = Color(com.bloo.bluelink.data.BlooColors.heroLightText)
}

/**
 * The container colour for a tonal button, from the theme's own surface and ink.
 * Lives here (not in the app theme) so components of this module can use it.
 */
@androidx.compose.runtime.Composable
fun buttonContainer(): Color = BlooColors.buttonContainer(
    androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest,
    androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
)
