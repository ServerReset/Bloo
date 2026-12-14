package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The pebble sheen from the held angle: where the band sits and how bright it is. */
class GlassSheenTest {
    @Test fun `a level hold puts the band in the middle`() {
        assertEquals(0.5f, sheenCentre(0f, 0f))
    }

    @Test fun `turning right moves the band right, turning up moves it right slower`() {
        assertTrue(sheenCentre(1f, 0f) > 0.5f)
        assertTrue(sheenCentre(0f, 1f) > 0.5f)
        assertTrue(sheenCentre(0f, 1f) < sheenCentre(1f, 0f))
        assertTrue(sheenCentre(-1f, 0f) < 0.5f)
    }

    @Test fun `the band leaves the pebble a little but no further`() {
        assertEquals(1f + BlooGlass.SheenReach, sheenCentre(10f, 10f))
        assertEquals(-BlooGlass.SheenReach, sheenCentre(-10f, -10f))
    }

    @Test fun `strength starts at the resting sheen and saturates with motion`() {
        assertEquals(0.55f, sheenStrength(0f))
        assertEquals(1f, sheenStrength(1f))
    }

    @Test fun `motion outside zero to one is clamped`() {
        assertEquals(0.55f, sheenStrength(-3f))
        assertEquals(1f, sheenStrength(3f))
    }

    @Test fun `the glint is the tilt's magnitude, saturated at the tilt's reach`() {
        assertEquals(0f, glintStrength(0f, 0f))
        assertEquals(0.5f, glintStrength(TiltMax / 2f, 0f), 0.001f) // hypot(TiltMax/2, 0) / TiltMax
        assertEquals(1f, glintStrength(TiltMax, 0f))
        assertEquals(1f, glintStrength(0f, -TiltMax))
    }

    @Test fun `a tilt past the reach stays saturated and uses magnitude, not sign`() {
        assertEquals(1f, glintStrength(3f, 3f))
        assertEquals(glintStrength(0.02f, 0.01f), glintStrength(-0.02f, -0.01f), 0.001f)
    }
}
