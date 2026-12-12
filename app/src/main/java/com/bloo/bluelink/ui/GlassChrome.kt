package com.bloo.bluelink.ui

import com.bloo.uicommon.liquidRim

import com.bloo.uicommon.LocalTilt
import com.bloo.uicommon.TiltMax

import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Box
import dev.chrisbanes.haze.HazePerformanceMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.ambientRing as sharedAmbientRing
import com.bloo.uicommon.dropShadow
import com.bloo.uicommon.frostedRim as sharedFrostedRim
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import com.bloo.uicommon.blurCapable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.LocalReduceMotion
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

@Composable
fun Modifier.ambientRing(shape: Shape): Modifier =
    if (appIsDarkTheme()) {
        this.sharedAmbientRing(shape)
    } else {
        this.dropShadow(shape, color = Color.Black.copy(alpha = com.bloo.uicommon.BlooGlass.Shadow.HaloLight.alpha), blurRadius = com.bloo.uicommon.BlooGlass.Shadow.HaloLight.blur, offsetY = com.bloo.uicommon.BlooGlass.Shadow.HaloLight.dropY, offsetX = 0.dp)
    }
