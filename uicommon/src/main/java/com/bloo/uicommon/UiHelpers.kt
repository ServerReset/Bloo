package com.bloo.uicommon

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Three small things the button system reads: a battery-saver-aware spring, the hairline, and the
// floating-button glass tint.

/** A spring of the caller's own that still takes the form in force. Prefer a [BlooMotion] role. */
@Composable
fun <T> lowPowerAwareSpring(dampingRatio: Float, stiffness: Float) = BlooMotion.current.move<T>(dampingRatio, stiffness)

/**
 * The one hairline: the outline of an inner box, a disabled button's rim, a divider-weight edge.
 */
const val HairlineAlpha = 0.14f

@Composable
fun hairlineColor(): androidx.compose.ui.graphics.Color =
    androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = HairlineAlpha)

/**
 * A glass fill's colour as dark mode draws it: neutral, and lifted a step toward white, since the dark containers over a dark page
 * read as black holes rather than glass. Light mode takes the colour as it is.
 */
@Composable
fun Color.liftedGlass(): Color = if (LocalIsDarkTheme.current) androidx.compose.ui.graphics.lerp(untinted(), Color.White, BlooGlass.DarkLift).copy(alpha = alpha) else this

/**
 * The palette's faint cast taken out of a surface colour, so glass tints nothing. A colour that is plainly a colour (an accent or
 * warning card) is meant, and is left alone.
 */
fun Color.untinted(): Color {
    if (maxOf(red, green, blue) - minOf(red, green, blue) > SurfaceCastLimit) return this
    val grey = 0.2126f * red + 0.7152f * green + 0.0722f * blue
    return Color(grey, grey, grey, alpha)
}

/** The widest spread between a colour's channels that still counts as a surface's cast rather than a colour. */
private const val SurfaceCastLimit = 0.12f

/** The one fill of floating glass, over its blur; [unfrostedGlass] where there is no blur. Every [GlassSurface] wears it, and nothing else picks. */
@Composable
internal fun glassVeil(blurred: Boolean): Color =
    if (blurred) MaterialTheme.colorScheme.surfaceContainerHigh.liftedGlass().copy(alpha = BlooGlass.Veil) else unfrostedGlass()

/**
 * The fill of floating glass where nothing is blurred (low power, a hot phone, Android below 12): the same see-through grey the
 * frost ends up as, only without the frost and refraction. A near-solid dark surface here read as a black slab.
 */
@Composable
fun unfrostedGlass(): Color {
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val tone = if (LocalIsDarkTheme.current) androidx.compose.ui.graphics.lerp(surface.liftedGlass(), Color.White, BlooGlass.UnfrostedLift) else surface
    return tone.copy(alpha = BlooGlass.VeilUnfrosted)
}

/** The fill of floating glass over its blur (see [GlassSurface]), for a surface that draws its own glass: the status bar. */
@Composable
fun floatingGlassVeil(blurred: Boolean): Color = glassVeil(blurred)
