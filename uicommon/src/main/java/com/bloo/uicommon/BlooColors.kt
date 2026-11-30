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
}
