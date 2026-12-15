package com.bloo.bluelink.ui

import com.bloo.uicommon.BandLuma
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The hero's text colour follows the photo behind it: light photo, dark text; dark photo, light text. The photo itself is never changed. */
class PhotoContrastTest {
    private fun band(mean: Float, spread: Float = 0f) = BandLuma(mean, (mean - spread / 2).coerceAtLeast(0f), (mean + spread / 2).coerceAtMost(1f))

    @Test fun aLightPhotoGetsDarkText() {
        val o = overlayFor(band(0.85f))
        assertTrue(o.darkText)
    }

    @Test fun aDarkPhotoGetsLightText() {
        val o = overlayFor(band(0.03f))
        assertFalse(o.darkText)
    }

    @Test fun aMidGreyPhotoGetsWhicheverTextContrastsMore() {
        // No scrim: the photo is left alone, and the text is the one with the higher contrast against its brightness.
        assertTrue(overlayFor(band(0.20f)).darkText)
        assertFalse(overlayFor(band(0.15f)).darkText)
    }

    @Test fun bandsAreMeasuredWhereTheTextSits() {
        // 10 wide x 10 tall: white top, black bottom.
        val w = 10; val h = 10
        val pixels = IntArray(w * h) { i -> if (i / w < 5) 0xFFFFFFFF.toInt() else 0xFF000000.toInt() }
        val tone = heroToneOf(pixels, w, h)
        assertTrue(assertNotNull(tone.top, "top").darkText, "white at the top wants dark text")
        assertFalse(assertNotNull(tone.bottom, "bottom").darkText, "black at the bottom wants light text")
    }

    @Test fun aMostlyTransparentBandIsNotMeasured() {
        val w = 10; val h = 10
        val pixels = IntArray(w * h) { 0x00FFFFFF }
        val tone = heroToneOf(pixels, w, h)
        assertNull(tone.top)
        assertNull(tone.bottom)
    }
}
