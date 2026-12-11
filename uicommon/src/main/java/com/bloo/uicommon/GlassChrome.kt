package com.bloo.uicommon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.dropShadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope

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
    this.dropShadow(shape, color = Color.Black.copy(alpha = BlooGlass.Shadow.HaloDark.alpha), blurRadius = BlooGlass.Shadow.HaloDark.blur, offsetY = BlooGlass.Shadow.HaloDark.dropY, offsetX = 0.dp)

/**
 * The liquid-glass edge: a thin line brightest at the top-left, fainter at the bottom-right, plus a soft inner glow
 * along the top lip, so a frosted card reads as glass over the page. Static part drawn once per size; turning the phone
 * glides a shimmer ([sheenBrush]) along the edge. Nothing extra under battery saver.
 */
@Composable
fun Modifier.liquidRim(shape: Shape, dark: Boolean = LocalIsDarkTheme.current): Modifier {
    val scheme = MaterialTheme.colorScheme
    val highlight = Color.White
    val edge = scheme.outline
    // Resolved here and read in the draw phase, so a tilt sample redraws the rim without recomposing anything.
    val motion = LocalPowerPolicy.current.ambientMotion && !LocalReduceMotion.current
    val tilt = if (motion) LocalTilt.current else null
    return this.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val line = com.bloo.uicommon.BlooGlass.LiquidLineDp.dp.toPx()
        val stops = if (dark) com.bloo.uicommon.BlooGlass.LiquidRimDark else com.bloo.uicommon.BlooGlass.LiquidRimLight
        val rim = Brush.linearGradient(
            0f to highlight.copy(alpha = stops[0]),
            0.38f to edge.copy(alpha = stops[1]),
            0.62f to edge.copy(alpha = stops[2]),
            1f to highlight.copy(alpha = stops[3]),
            start = Offset.Zero,
            end = Offset(size.width, size.height),
        )
        // The light fades to nothing within this many pixels of the top; below it the gradient is transparent.
        val lipEnd = minOf(size.height, com.bloo.uicommon.BlooGlass.LipReachDp.dp.toPx())
        val lip = Brush.verticalGradient(
            0f to highlight.copy(alpha = if (dark) com.bloo.uicommon.BlooGlass.LipDark else com.bloo.uicommon.BlooGlass.LipLight),
            1f to Color.Transparent,
            endY = lipEnd,
        )
        val noRims = com.bloo.uicommon.PerfOverrides.rimsOff
        val rimStroke = Stroke(line)
        // The shimmer's two brushes are built here, not on every draw: the tilt is read in this block, so a change of tilt (published
        // at most ten times a second) or of size rebuilds them, and every frame in between draws the same two brushes again. A shimmer
        // on the edge only (a broad glow with a brighter core) sliding over the pebble; the face is untouched.
        var sheenGlow: Brush? = null
        var sheenCore: Brush? = null
        if (tilt != null && !noRims) {
            val centre = sheenCentre(tilt.holdX, tilt.holdY)
            val strength = sheenStrength(glintStrength(tilt.x, tilt.y))
            // White on a dark pebble; on a pale one white would vanish, so the light is the theme's own colour there.
            val light = if (dark) Color.White else scheme.primary
            val soften = if (dark) 1f else com.bloo.uicommon.BlooGlass.SheenLightSoften
            sheenGlow = sheenBrush(size, centre, BlooGlass.SheenGlowHalfWidth, BlooGlass.SheenGlowPeak * soften * strength, light)
            sheenCore = sheenBrush(size, centre, BlooGlass.SheenCoreHalfWidth, BlooGlass.SheenCorePeak * soften * strength, light)
        }
        val glowStroke = Stroke(line * 3f)
        val coreStroke = Stroke(line * 1.5f)
        onDrawWithContent {
            drawContent()
            if (noRims) return@onDrawWithContent
            // The lip is clipped to the shape's outline by drawing it as the outline's own fill, and to its own band: the gradient is
            // transparent below it, so filling the whole card was shading every pixel of every card for nothing.
            clipRect(0f, 0f, size.width, lipEnd) { drawOutline(outline, lip) }
            drawOutline(outline, rim, style = rimStroke)
            val glow = sheenGlow
            val core = sheenCore
            if (glow != null && core != null) {
                drawOutline(outline, glow, style = glowStroke)
                drawOutline(outline, core, style = coreStroke)
            }
        }
    }
}

/** How bright the shimmer is at its middle along the edge: a broad soft glow, and a brighter core inside it. */

/** Half-width of each band, as a fraction of the pebble's length along the sweep. */

/** How far the band's stripes lean from upright (rise over run): a slanted reflection, not a vertical bar. */

/** How far past either end the band's middle may travel, so it can sweep right off the pebble and the whole face gets its turn. */

/**
 * Where the band's middle sits along the sweep, 0..1 and a little beyond so it leaves the pebble: mostly from turning
 * about the long axis, a little from tipping. Level is the middle.
 */
fun sheenCentre(holdX: Float, holdY: Float): Float =
    (0.5f + (holdX * 0.8f + holdY * 0.35f) * 0.65f).coerceIn(-BlooGlass.SheenReach, 1f + BlooGlass.SheenReach)

/** The sheen's strength: a steady base from the held angle, swelling with recent motion (0..1). */
fun sheenStrength(motion: Float): Float = 0.55f + 0.45f * motion.coerceIn(0f, 1f)

/** A soft slanted band of light, [halfWidth] either side of [centre] along the sweep, for filling or stroking the pebble's outline. */
private fun sheenBrush(size: androidx.compose.ui.geometry.Size, centre: Float, halfWidth: Float, peak: Float, light: Color): Brush {
    val clear = light.copy(alpha = 0f)
    // The sweep runs along a direction leaning BlooGlass.SheenSlant, so the band's stripes slant; 0..1 spans the pebble corner to corner along it.
    val norm = kotlin.math.sqrt(1f + BlooGlass.SheenSlant * BlooGlass.SheenSlant)
    val ux = 1f / norm
    val uy = BlooGlass.SheenSlant / norm
    val extent = size.width * ux + size.height * uy
    return Brush.linearGradient(
        0f to clear,
        (centre - halfWidth).coerceIn(0f, 1f) to clear,
        centre.coerceIn(0f, 1f) to light.copy(alpha = peak),
        (centre + halfWidth).coerceIn(0f, 1f) to clear,
        1f to clear,
        start = Offset.Zero,
        end = Offset(ux * extent, uy * extent),
    )
}

/** How hard the phone is moving, 0 (held still) to 1 (the most the tilt reaches): how far the sheen swells. */
fun glintStrength(tiltX: Float, tiltY: Float): Float = (kotlin.math.hypot(tiltX, tiltY) / TiltMax).coerceIn(0f, 1f)

/** The standard opaque pebble/card edge: an outline always, plus a drop shadow in dark mode. */
@Composable
fun Modifier.pebbleCardEdge(shape: Shape): Modifier {
    val dark = LocalIsDarkTheme.current
    return (if (dark) this.dropShadow(shape) else this)
        .liquidRim(shape, dark)
}
