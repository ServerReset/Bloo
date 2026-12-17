package com.bloo.bluelink.ui

import androidx.compose.ui.graphics.Color
import com.bloo.uicommon.BandLuma
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The hero's text over a photo: which tone it takes, and how much scrim it needs to stay readable. */
class HeroToneTest {
    @Test fun `a bright band takes dark text, a dark one light text`() {
        assertTrue(overlayFor(BandLuma(1f, 1f, 1f)).darkText)
        assertFalse(overlayFor(BandLuma(0f, 0f, 0f)).darkText)
    }

    @Test fun `a page picks the text that reads on it`() {
        assertTrue(pageTone(Color.White).top!!.darkText)
        assertFalse(pageTone(Color.Black).top!!.darkText)
    }

    @Test fun `no scrim while the worst part of the band still has AA contrast`() {
        // Uniform white: dark text has ~17:1 everywhere.
        assertEquals(0f, overlayFor(BandLuma(1f, 1f, 1f)).scrimStrength())
    }

    @Test fun `the scrim rises as the contrast drops, and stops at half`() {
        // Uniform mid grey: dark text wins, at ~4.1:1 -- just short of AA.
        val dim = overlayFor(BandLuma(0.2f, 0.2f, 0.2f))
        assertTrue(dim.scrimStrength() > 0f && dim.scrimStrength() < 0.5f, "scrim ${dim.scrimStrength()}")
        // A band with the text's own brightness in it is the worst case: half strength, the cap.
        assertEquals(0.5f, overlayFor(BandLuma(0.5f, 0f, 1f)).scrimStrength())
    }
}
