package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The legibility math behind text over photos and glass ([relativeLuminance], [contrastRatio],
 * [worstContrast], [lerpBand], [Color.readableOn]): the rules that keep a label readable against
 * the worst part of whatever band is behind it, by moving only its lightness.
 */
class ReadableContentTest {

    @Test fun relativeLuminanceHitsTheAnchors() {
        assertEquals(0f, relativeLuminance(0, 0, 0), 1e-6f)
        assertEquals(1f, relativeLuminance(255, 255, 255), 1e-6f)
        assertEquals(0.2126f, relativeLuminance(255, 0, 0), 1e-6f) // pure red carries only its coefficient
        assertEquals(0.7152f, relativeLuminance(0, 255, 0), 1e-6f)
        assertEquals(0.0722f, relativeLuminance(0, 0, 255), 1e-6f)
        // Mid gray #808080 through the sRGB linearization.
        assertEquals(0.2158f, relativeLuminance(128, 128, 128), 0.001f)
    }

    @Test fun contrastRatioIsSymmetricAndPeaksAt21() {
        assertEquals(21f, contrastRatio(0f, 1f), 1e-4f)
        assertEquals(21f, contrastRatio(1f, 0f), 1e-4f)
        assertEquals(1f, contrastRatio(0.3f, 0.3f), 1e-6f)
        assertEquals(5f, contrastRatio(0f, 0.2f), 1e-4f) // (0.2 + 0.05) / 0.05
    }

    @Test fun worstContrastIsOneInsideTheBandAndTheNearEdgeOutside() {
        val band = BandLuma(mean = 0.3f, low = 0.2f, high = 0.4f)
        assertEquals(1f, worstContrast(0.3f, band)) // inside: somewhere in the band it vanishes
        assertEquals(1f, worstContrast(0.2f, band)) // at the edges it is still inside
        assertEquals(1f, worstContrast(0.4f, band))
        assertEquals(5f, worstContrast(0f, band), 1e-4f) // below: judged against the low edge
        assertEquals(1.05f / 0.45f, worstContrast(1f, band), 1e-4f) // above: against the high edge
    }

    @Test fun surfaceBandIsFlatAndLerpBandInterpolatesEachField() {
        val gray = Color(0xFF808080)
        val flat = surfaceBand(gray)
        assertEquals(gray.luminance(), flat.mean, 1e-6f)
        assertEquals(flat.mean, flat.low)
        assertEquals(flat.mean, flat.high)

        val a = BandLuma(mean = 0f, low = 0f, high = 0f)
        val b = BandLuma(mean = 1f, low = 0.5f, high = 0.2f)
        assertEquals(a, lerpBand(a, b, 0f))
        assertEquals(b, lerpBand(a, b, 1f))
        assertEquals(BandLuma(mean = 0.5f, low = 0.25f, high = 0.1f), lerpBand(a, b, 0.5f))
    }

    @Test fun readableOnLeavesAReadableColourUntouched() {
        val ink = Color(0xFF10202A)
        assertEquals(ink, ink.readableOn(surfaceBand(Color.White)))
    }

    @Test fun readableOnDarkensTextOnALightBandUntilItClears() {
        val fixed = Color.White.readableOn(surfaceBand(Color(0xFFE8E8E8)))
        val bgLuma = Color(0xFFE8E8E8).luminance()
        assertTrue(
            worstContrast(fixed.luminance(), surfaceBand(Color(0xFFE8E8E8))) >= 4.5f,
            "white on near-white must be darkened to WCAG AA, was ${fixed.luminance()}",
        )
        assertTrue(fixed.luminance() < bgLuma, "and it must move away from the band, toward black")
        // Hue kept: a gray stays gray.
        assertEquals(fixed.red, fixed.green, 1e-6f)
        assertEquals(fixed.green, fixed.blue, 1e-6f)
    }

    @Test fun readableOnLightensTextOnADarkBandUntilItClears() {
        val band = BandLuma(mean = 0.02f, low = 0.01f, high = 0.03f)
        val fixed = Color.Black.readableOn(band)
        assertTrue(worstContrast(fixed.luminance(), band) >= 4.5f)
        assertTrue(fixed.luminance() > 0.03f, "black on near-black must be lightened")
    }

    @Test fun readableOnAWideMidBandReturnsTheBestEndThereIs() {
        // No colour reaches 4.5 against the whole 0.1..0.25 band (black manages 3.0 at its low
        // edge, white 3.5 at its high edge), so the result is the better end: white.
        val band = BandLuma(mean = 0.18f, low = 0.1f, high = 0.25f)
        assertEquals(Color.White, Color(0xFF808080).readableOn(band))
    }
}
