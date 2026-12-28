package com.bloo.uicommon

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.SolidColor
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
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
        BlooSize.HairlineStroke,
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
 * photo background. A dark theme gets the dark halo, a light one the soft light contact shadow.
 */
@Composable
fun Modifier.ambientRing(shape: Shape): Modifier {
    val shadow = if (LocalIsDarkTheme.current) BlooGlass.Shadow.HaloDark else BlooGlass.Shadow.HaloLight
    return this.dropShadow(shape, color = Color.Black.copy(alpha = shadow.alpha), blurRadius = shadow.blur, offsetY = shadow.dropY, offsetX = BlooSize.Zero)
}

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

fun Modifier.appHazeEffect(
    state: HazeState,
    progressive: Boolean = false,
    cheap: Boolean = false,
    /** With [progressive]: how much blur is left at the far end (0 fades to none); negative uses the standard taper. */
    progressiveEnd: Float = -1f,
    /**
     * An alpha mask over the whole blur: one blur pass faded by a gradient, Haze's far cheaper stand-in for [progressive], which
     * recomputes the blur at every strength along the taper.
     */
    fadeMask: androidx.compose.ui.graphics.Brush? = null,
): Modifier =
    this.hazeBlur(
        input = HazeInput.Sources(state),
        style = HazeBlurStyle {
            // [cheap] for surfaces there are many of: a smaller kernel and no grain pass.
            blurRadius(if (cheap) com.bloo.uicommon.BlooGlass.CardBlurRadius else com.bloo.uicommon.BlooGlass.BlurRadius)
            if (cheap) noiseFactor(0f)
            if (fadeMask != null) mask(fadeMask)
            if (progressive) {
                this.progressive(
                    if (progressiveEnd < 0f) StandardBlurProgressive
                    else dev.chrisbanes.haze.HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = progressiveEnd),
                )
            }
        },
        // Pinned, not Adaptive: adaptive re-picks sample resolution as the card moves (re-allocation, visible re-sample).
        // Half resolution looks the same on a soft 20dp blur.
        performanceMode = HazePerformanceMode.Performance,
    )

/** The blurred-background source every card sits on: the app's gradient and aurora, marked as a Haze source in Screens. */
/**
 * True while a pebble is lifted, dragged or in flight: a backdrop blur smears under a moving layer, so a floating
 * pebble wears the flat fill until put down.
 */
val LocalPebbleFloating = androidx.compose.runtime.staticCompositionLocalOf { false }

val LocalBackdropHaze = androidx.compose.runtime.staticCompositionLocalOf<HazeState?> { null }

/**
 * True where the glass has no backdrop of its own to blur (an XR spatial panel floating over the
 * environment): cards then use their solid frosted fill, because a blur of nothing is transparent.
 */
val LocalGlassNoBackdrop = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Whether a card takes the blur path: it needs a haze source, no lift, and a backdrop at all. Pure, so it is unit-tested. */
internal fun glassUsesBlur(hazePresent: Boolean, floating: Boolean, noBackdrop: Boolean): Boolean =
    hazePresent && !floating && !noBackdrop

/** Tint kept by a glass card over the blur: enough to read text on, little enough to look frosted. */

/**
 * The one glass-sheen brush: light from the top-left fading across. [glassSheen] lays it behind a surface; the
 * locked-control frost draws it on top. One shared immutable instance, so no per-card allocation.
 */
private val GlassSheen = Brush.linearGradient(
    0f to Color.White.copy(alpha = com.bloo.uicommon.BlooGlass.SheenStart),
    0.45f to Color.White.copy(alpha = com.bloo.uicommon.BlooGlass.SheenMiddle),
    1f to Color.White.copy(alpha = com.bloo.uicommon.BlooGlass.SheenEnd),
)

fun glassSheenBrush(): Brush = GlassSheen

/**
 * The sheen laid over [veil] as one gradient: white at the sheen's alpha composited over the veil at each of its stops ("over":
 * a = as + av(1 - as)), so one fill draws what the veil then the sheen drew.
 */
fun veilWithSheen(veil: Color): Brush {
    fun over(sheenAlpha: Float): Color {
        val av = veil.alpha
        val a = sheenAlpha + av * (1f - sheenAlpha)
        if (a <= 0f) return Color.Transparent
        fun ch(v: Float) = (sheenAlpha * 1f + v * av * (1f - sheenAlpha)) / a
        return Color(ch(veil.red), ch(veil.green), ch(veil.blue), a)
    }
    return Brush.linearGradient(
        0f to over(com.bloo.uicommon.BlooGlass.SheenStart),
        0.45f to over(com.bloo.uicommon.BlooGlass.SheenMiddle),
        1f to over(com.bloo.uicommon.BlooGlass.SheenEnd),
    )
}

/** The shared glass sheen; see [glassSheenBrush]. */
fun Modifier.glassSheen(): Modifier = this.background(glassSheenBrush())

/**
 * A pebble card's glass fill as the card's first child. The blur is skipped while the pager moves (re-blurring ~20
 * cards per frame for no visible gain); the gate sits on a sibling layer, so the card's content always draws.
 */
@Composable
fun BoxScope.GlassCardBackdrop(shape: Shape, tint: Color, ultra: Boolean = false) {
    @Suppress("NAME_SHADOWING") val tint = tint.liftedGlass()
    val floating = LocalPebbleFloating.current
    // A lifted pebble is scaled and moved and a blur smears under it, so it wears a flat but transparent fill.
    val haze = LocalBackdropHaze.current.takeUnless { floating }
    if (glassUsesBlur(haze != null, floating, LocalGlassNoBackdrop.current) && blurCapable()) {
        // No backdrop blur under a card: the aurora behind is already smooth, so a 20dp blur looks identical at full cost.
        // The veil over it is the frosted look; veil and sheen are plain draws and stay on while moving.
        // Veil and sheen as ONE fill (the sheen blended over the veil at each stop): a card painted its whole area twice every frame.
        // Light mode: one flat colour; the gradient is a shader run over every pixel of every card on screen, on every frame.
        val light = com.bloo.uicommon.PerfOverrides.light
        val veilAndSheen = remember(tint, ultra, light) {
            if (light) androidx.compose.ui.graphics.SolidColor(tint.copy(alpha = com.bloo.uicommon.BlooGlass.CardVeil))
            else if (ultra) GlassSheen else veilWithSheen(tint.copy(alpha = com.bloo.uicommon.BlooGlass.CardVeil))
        }
        Box(Modifier.matchParentSize().background(veilAndSheen))
    } else {
        // 0.30 while lifted, not 0.6: a picked-up pebble has to stay clearly see-through. Fill and sheen as ONE fill, as on the blur path
        // above: this path (Battery Saver, no blur, a lifted pebble) painted the whole card twice every frame.
        val fillAlpha = if (floating) com.bloo.uicommon.BlooGlass.CardFillLifted else com.bloo.uicommon.BlooGlass.CardFillNoBlur
        val fillAndSheen = remember(tint, fillAlpha) { veilWithSheen(tint.copy(alpha = fillAlpha)) }
        Box(Modifier.matchParentSize().background(fillAndSheen, shape))
    }
}

/** The radius every glass surface blurs its backdrop by (Haze 2.0's 20dp default). */

/** The blur radius cards use; see [appHazeEffect]'s `cheap`. */

/** Strong at the top (status-bar legibility), none at the bottom. */
val StandardBlurProgressive
    get() = dev.chrisbanes.haze.HazeProgressive.verticalGradient(
        startIntensity = 1f,
        endIntensity = 0f,
    )

/** Glass edge: shadow plus frosted rim. [shadow] = false for glass inside an elevated card, where a second shadow smudges. */
@Composable
fun Modifier.glassEdge(shape: Shape, shadow: Boolean = true): Modifier =
    (if (shadow) this.glassDropShadow(shape) else this).glassRim(shape)

/** The floating-glass drop shadow at the weight the current theme can carry; every [GlassSurface] goes through here. */
@Composable
private fun Modifier.glassDropShadow(shape: Shape): Modifier =
    if (LocalIsDarkTheme.current) {
        this.dropShadow(shape)
    } else {
        this.dropShadow(shape, color = Color.Black.copy(alpha = com.bloo.uicommon.BlooGlass.Shadow.LightContact.alpha), blurRadius = com.bloo.uicommon.BlooGlass.Shadow.LightContact.blur, offsetY = com.bloo.uicommon.BlooGlass.Shadow.LightContact.dropY)
    }

/** The shared frosted rim in onSurface colour, called by [glassEdge]; separate for rim-only cases. */
@Composable
fun Modifier.glassRim(shape: Shape): Modifier =
    this.frostedRim(shape, MaterialTheme.colorScheme.onSurface)

