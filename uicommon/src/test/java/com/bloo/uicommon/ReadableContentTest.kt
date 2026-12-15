package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The readable-content protocol: WCAG math, band blending, and colours nudged just far enough to read. */
class ReadableContentTest {
    private fun contrastOn(c: Color, bg: BandLuma) = worstContrast(relativeLuminanceOf(c), bg)
    private fun relativeLuminanceOf(c: Color) =
        relativeLuminance((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())

    @Test fun luminanceMatchesTheKnownEndpoints() {
        assertEquals(0f, relativeLuminance(0, 0, 0), 0.0001f)
        assertEquals(1f, relativeLuminance(255, 255, 255), 0.0001f)
        assertEquals(21f, contrastRatio(1f, 0f), 0.001f)
    }

    @Test fun aColourThatAlreadyClearsItsBackdropIsLeftAlone() {
        val dark = Color(0xFF1A1B20)
        assertEquals(dark, dark.readableOn(BandLuma(0.9f, 0.85f, 0.95f)))
    }

    @Test fun aColourThatFailsIsNudgedUntilItClearsAA() {
        // Mid green on a pale band: unreadable as is, readable after.
        val green = Color(0xFF4CAF50)
        val bg = BandLuma(0.8f, 0.75f, 0.85f)
        assertTrue(contrastOn(green, bg) < 4.5f)
        val fixed = green.readableOn(bg)
        assertTrue(contrastOn(fixed, bg) >= 4.4f, "contrast ${contrastOn(fixed, bg)}")
        // Still green-ish: the green channel stays the strongest.
        assertTrue(fixed.green >= fixed.red && fixed.green >= fixed.blue, "kept its hue: $fixed")
    }

    @Test fun lightTextOnAPalePhotoGoesDark_andDarkTextOnADarkPhotoGoesLight() {
        val white = Color.White
        assertTrue(contrastOn(white.readableOn(BandLuma(0.85f, 0.8f, 0.9f)), BandLuma(0.85f, 0.8f, 0.9f)) >= 4.5f)
        val black = Color.Black
        assertTrue(contrastOn(black.readableOn(BandLuma(0.02f, 0.0f, 0.04f)), BandLuma(0.02f, 0.0f, 0.04f)) >= 4.5f)
    }

    @Test fun aBackdropThatSpansDarkAndLightTakesTheBestAvailableExtreme() {
        // Nothing reaches AA across 0.02..0.95; the answer is an extreme, never a grey in the middle.
        val bg = BandLuma(0.4f, 0.02f, 0.95f)
        val out = Color(0xFF808080).readableOn(bg)
        assertTrue(out == Color.White || out == Color.Black, "got $out")
    }

    @Test fun aTextColourInsideTheBandIsTreatedAsUnreadable() {
        assertEquals(1f, worstContrast(0.5f, BandLuma(0.5f, 0.3f, 0.7f)))
    }

    @Test fun aMorphBlendsBetweenTwoBackdrops() {
        val mid = lerpBand(BandLuma(1f, 1f, 1f), BandLuma(0f, 0f, 0f), 0.25f)
        assertEquals(0.75f, mid.mean, 0.0001f)
    }
}
