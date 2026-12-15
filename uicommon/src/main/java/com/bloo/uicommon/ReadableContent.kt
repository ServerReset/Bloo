package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.pow

/*
 * Text that is never unreadable, as one hierarchy. Every layer that text can sit on describes what is behind it as a [BandLuma]
 * (its brightness range, not just an average):
 *
 *   page surface  ->  glass card / photo band (its own tint or scrim laid over the layer below)  ->  chip or status line
 *
 * A container publishes its band through [LocalBackdropBand] (a child that tints further publishes the blended band), and any text
 * colour drawn inside it asks [legible] -- or [readableOn] with an explicit band -- to be nudged, keeping its hue, until it clears
 * WCAG AA against the WORST part of that band. So a green "Charging" on a pale photo goes deep green, a white title on a washed
 * out sky goes dark, and a colour crossing from the plain card to the photo mid-morph never lands on an unreadable grey.
 */

/** The brightness range behind the content being drawn; null where nothing describes it (text then keeps its own colour). */
val LocalBackdropBand = compositionLocalOf<BandLuma?> { null }

/** How bright a horizontal band of a backdrop is: its mean and its 10th and 90th percentile luminance (0..1). */
@Immutable
data class BandLuma(val mean: Float, val low: Float, val high: Float)

/** Relative luminance (WCAG) of one sRGB colour, 0 (black) to 1 (white). */
fun relativeLuminance(r: Int, g: Int, b: Int): Float {
    fun lin(c: Int): Float {
        val s = c / 255f
        return if (s <= 0.03928f) s / 12.92f else ((s + 0.055f) / 1.055f).pow(2.4f)
    }
    return 0.2126f * lin(r) + 0.7152f * lin(g) + 0.0722f * lin(b)
}

/** WCAG contrast ratio between two relative luminances, in either order. */
fun contrastRatio(a: Float, b: Float): Float {
    val hi = maxOf(a, b)
    val lo = minOf(a, b)
    return (hi + 0.05f) / (lo + 0.05f)
}

/** A flat colour as a band of zero spread. */
fun surfaceBand(color: Color): BandLuma = color.luminance().let { BandLuma(it, it, it) }

/** The band part-way from [a] to [b], for a backdrop that morphs from one layer to another. */
fun lerpBand(a: BandLuma, b: BandLuma, t: Float): BandLuma = BandLuma(
    mean = a.mean + (b.mean - a.mean) * t,
    low = a.low + (b.low - a.low) * t,
    high = a.high + (b.high - a.high) * t,
)

/** The worst WCAG contrast a text of luminance [textLuma] reaches anywhere in [bg]; 1 when the text's own brightness lies inside the band. */
fun worstContrast(textLuma: Float, bg: BandLuma): Float {
    if (textLuma in bg.low..bg.high) return 1f
    return minOf(contrastRatio(textLuma, bg.low), contrastRatio(textLuma, bg.high))
}

/**
 * This colour, kept as close to itself as it can be while reaching [target] contrast against the worst part of [bg]: unchanged if it
 * already does, otherwise blended toward white or black (whichever the band allows more contrast with) just far enough, or all the
 * way if that is the best there is. Hue is kept; only lightness moves.
 */
fun Color.readableOn(bg: BandLuma, target: Float = 4.5f): Color {
    if (worstContrast(luminance(), bg) >= target) return this
    val towardWhite = contrastRatio(1f, bg.high) >= contrastRatio(0f, bg.low)
    val end = if (towardWhite) Color.White else Color.Black
    if (worstContrast(end.luminance(), bg) < target) return end
    var lo = 0f
    var hi = 1f
    repeat(10) {
        val mid = (lo + hi) / 2f
        if (worstContrast(lerp(this, end, mid).luminance(), bg) >= target) hi = mid else lo = mid
    }
    return lerp(this, end, hi)
}

/** This colour, made readable on whatever [LocalBackdropBand] says is behind it; unchanged where nothing says. */
@Composable
fun Color.legible(): Color = LocalBackdropBand.current?.let { readableOn(it) } ?: this
