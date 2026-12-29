package com.bloo.uicommon


import dev.chrisbanes.haze.HazePerformanceMode
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.ChromaticAberrationMode
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass

/** Real glass: the backdrop blurred and refracted, displaced and colour-split along the curved edge, with a specular rim. */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.appGlassEffect(
    state: HazeState,
    shape: Shape,
    /** Bare glass: no backing and the clearest blur, so only the bending rim and the specular show. */
    clear: Boolean = false,
    /**
     * Samples the pixels already drawn behind it (Android 37's native backdrop, enabled in BlooApplication) instead of drawing
     * [state]'s sources into a layer of its own every frame; [state] is the fallback wherever that is unavailable. Only for glass
     * whose sources are everything behind it anyway (the search pill), so the look is the same; glass inside a card would also
     * sample the card.
     */
    backdrop: Boolean = false,
    /** The user's Ultra-glass and clarity settings, passed in so this stays free of the app. */
    ultraGlass: Boolean = false,
    glassClarity: Float = 0.8f,
    /**
     * A thick pane with words on it (a dialog): blurred enough at any clarity that text behind cannot be read through it, and bent
     * harder at the edge, so it needs no grey sheet over it to be legible.
     */
    pane: Boolean = false,
): Modifier {
    if (shape !is RoundedCornerShape) return this.appHazeEffect(state)
    // A theme-matched backing so a floating element is never a black hole over an empty backdrop. The clarity setting
    // drives its opacity and blur: frosted is thick and soft, clear is thin with refraction showing.
    // Ultra glass: no backing (pure refraction) and the clearest blur.
    val ultra = ultraGlass
    val clarity = if (ultra || clear) 1f else glassClarity
    // `surface` matches the base tone, so the backing only lifts or matches, never darkens; ~0 alpha at high clarity.
    val backing = MaterialTheme.colorScheme.surface.copy(alpha = com.bloo.uicommon.BlooGlass.Refraction.BackingMax * (1f - clarity))
    val asked = (com.bloo.uicommon.BlooGlass.Refraction.BlurFrosty - (com.bloo.uicommon.BlooGlass.Refraction.BlurFrosty - com.bloo.uicommon.BlooGlass.Refraction.BlurClear) * clarity).dp
    val blur = if (pane) maxOf(asked, com.bloo.uicommon.BlooGlass.Refraction.BlurPane.dp) else asked
    val style = remember(shape, backing, blur, ultra, pane) { glassStyle(shape, backing, blur, ultra, deepEdge = ultra || pane) }
    // A fixed middle quality rather than Adaptive, so the resolution cannot change mid-gesture.
    val input = if (backdrop) HazeInput.Backdrop(state) else HazeInput.Sources(state)
    return this.hazeGlass(input = input, style = style, performanceMode = HazePerformanceMode.Performance)
}

@OptIn(ExperimentalHazeApi::class)
private fun glassStyle(
    shape: RoundedCornerShape,
    backing: Color,
    blur: androidx.compose.ui.unit.Dp,
    ultra: Boolean,
    deepEdge: Boolean,
): GlassStyle = GlassStyle.clear.then {
    // Liquid glass: nearly clear in the middle (no milky lift), bending at the edge and a specular glint on top.
    shape(shape)
    backgroundColor(backing)
    optics(
        GlassOptics(
            // The bending rides a bezel at the shape's own boundary; Ultra pushes every part of it to its ceiling.
            refractionStrength = if (ultra) 1f else com.bloo.uicommon.BlooGlass.Refraction.Strength,
            refractionHeightFraction = com.bloo.uicommon.BlooGlass.Refraction.HeightFraction,
            refractionDisplacement = (if (deepEdge) com.bloo.uicommon.BlooGlass.Refraction.UltraDisplacementDp else com.bloo.uicommon.BlooGlass.Refraction.DisplacementDp).dp,
            depth = OpticalSizeValue.Fixed(1f),
            blurRadius = OpticalSizeValue.Fixed(blur),
            refractionFoldStrength = 0f,
            refractionDetailIntensity = com.bloo.uicommon.BlooGlass.Refraction.DetailIntensity,
            refractionProfile = RefractionProfile.Edge((if (deepEdge) com.bloo.uicommon.BlooGlass.Refraction.UltraEdgeDp else com.bloo.uicommon.BlooGlass.Refraction.EdgeDp).dp),
        ),
    )
    // A visible colour fringe along the edge, where the glass bends the light.
    chromaticAberrationStrength(if (ultra) 1f else com.bloo.uicommon.BlooGlass.Refraction.ColourFringe)
    chromaticAberrationMode(ChromaticAberrationMode.Simple)
    specularIntensity(if (ultra) 1f else com.bloo.uicommon.BlooGlass.Refraction.Specular)
    ambientResponse(com.bloo.uicommon.BlooGlass.Refraction.AmbientResponse)
    whitePoint(com.bloo.uicommon.BlooGlass.Refraction.WhitePoint)
    chromaMultiplier(com.bloo.uicommon.BlooGlass.Refraction.ChromaMultiplier)
    contrast(com.bloo.uicommon.BlooGlass.Refraction.Contrast)
}
