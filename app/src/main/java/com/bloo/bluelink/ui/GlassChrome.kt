package com.bloo.bluelink.ui



import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.bloo.uicommon.dropShadow
import androidx.compose.ui.unit.Dp

/** Unified glass system: every floating surface's tint, blur, rim and shadow; [GlassSurface] is the panel, [pebbleCardEdge] the opaque card edge. */


// ---- One floating-glass surface, everywhere -------------------------------

/** The two alphas every neutral glass fill shares: no real blur behind (pre-S, battery saver), and lighter with real blur. */

/** [GlassSurface]'s fill colour, also used directly where only a `Color` or `Modifier.background()` is available. */


/** A drop shadow at the theme's weight: full in dark, a soft contact shadow in light (heavy black on pale smudges). */
@Composable
internal fun Modifier.themedDropShadow(shape: Shape, blurRadius: Dp = com.bloo.uicommon.BlooGlass.Shadow.DarkRaised.blur, offsetY: Dp = com.bloo.uicommon.BlooGlass.Shadow.DarkRaised.dropY): Modifier = this.dropShadow(
    shape,
    color = Color.Black.copy(alpha = if (appIsDarkTheme()) com.bloo.uicommon.BlooGlass.Shadow.DarkRaised.alpha else com.bloo.uicommon.BlooGlass.Shadow.LightContact.alpha),
    blurRadius = blurRadius,
    offsetY = offsetY,
)

