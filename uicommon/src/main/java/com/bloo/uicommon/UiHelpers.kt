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

const val GlassBlurredTintAlpha = 0.03f
const val GlassTintAlpha = 0.10f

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

@Composable
fun glassTint(blurred: Boolean): Color {
    // Resolve dark via the app's override (Theme.kt), not the system setting.
    val dark = LocalIsDarkTheme.current
    return if (dark) {
        val alpha = if (blurred) GlassBlurredTintAlpha else GlassTintAlpha
        Color.White.copy(alpha = alpha)
    } else {
        // Theme-aware surface colour keeps floating buttons from reading as black overlays.
        val scheme = MaterialTheme.colorScheme
        // Blurred needs less alpha; unblurred needs more visual weight.
        val surfaceColor = scheme.surfaceContainer
        val alpha = if (blurred) 0.06f else 0.09f
        surfaceColor.copy(alpha = alpha)
    }
}
