package com.bloo.uicommon

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The user's glass choices, as the shared components need them. The app provides it from
 * its own appearance settings; nothing in this module needs to know where they live.
 */
@Immutable
data class GlassSettings(
    /** Ultra glass: no backing, pure refraction, the clearest blur. */
    val ultraGlass: Boolean = false,
    /** How clear the backing is, 0 (frosted) to 1 (clear). */
    val clarity: Float = 0.8f,
)

val LocalGlassSettings = staticCompositionLocalOf { GlassSettings() }
