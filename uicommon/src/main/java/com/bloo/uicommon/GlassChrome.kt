package com.bloo.uicommon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.dropShadow

/**
 * The hairline rim every piece of frosted chrome (floating pills, dialogs, pebbles) should share --
 * brighter along the top, fading down the sides, like a real card's edge catching ambient light.
 */
fun Modifier.frostedRim(shape: Shape, onSurface: Color): Modifier =
    // A 1dp border with a vertical gradient (see BlooGlass.Rim*): the top-lit asymmetry
    // reads as a physical highlight. The stroke is made once per colour, not on every recomposition of every rim.
    this.border(rimStroke(onSurface), shape)

/** One rim stroke per content colour (a theme has one or two), kept: every glass surface recomposing built its own. */
private val rimStrokes = java.util.concurrent.ConcurrentHashMap<Color, BorderStroke>()

private fun rimStroke(onSurface: Color): BorderStroke = rimStrokes.getOrPut(onSurface) {
    BorderStroke(
        1.dp,
        Brush.verticalGradient(
            listOf(
                onSurface.copy(alpha = BlooGlass.RimTop),
                onSurface.copy(alpha = BlooGlass.RimMiddle),
                onSurface.copy(alpha = BlooGlass.RimBottom),
            ),
        ),
    )
}

/**
 * Meant to be chained before dropShadow/ frostedRim on anything that floats over an unpredictable
 * photo background.
 */
fun Modifier.ambientRing(shape: Shape): Modifier =
    this.dropShadow(shape, color = Color.Black.copy(alpha = BlooShadow.HaloDark.alpha), blurRadius = BlooShadow.HaloDark.blur, offsetY = BlooShadow.HaloDark.dropY, offsetX = 0.dp)
