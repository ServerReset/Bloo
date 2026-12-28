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

const val GlassBlurredTintAlpha = 0.07f
const val GlassTintAlpha = 0.15f

/**
 * A glass fill's colour as dark mode draws it: lifted a step toward white, since the dark containers over a dark page read as black
 * holes rather than glass. Light mode takes the colour as it is.
 */
@Composable
fun Color.liftedGlass(): Color = if (LocalIsDarkTheme.current) androidx.compose.ui.graphics.lerp(this, Color.White, BlooGlass.DarkLift).copy(alpha = alpha) else this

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
