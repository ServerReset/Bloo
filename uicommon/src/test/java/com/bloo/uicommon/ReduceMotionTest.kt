package com.bloo.uicommon

import androidx.compose.animation.core.Spring
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** "Reduce motion: springs settle without bouncing": the one switch decides every spring's damping. */
class ReduceMotionTest {
    @After fun restore() { reduceMotionNow = false }

    @Test fun aBouncySpringSettlesWhenReduceMotionIsOn() {
        reduceMotionNow = false
        assertEquals(BounceDamping, calmIfReduced(BounceDamping), 0f)
        reduceMotionNow = true
        assertEquals(Spring.DampingRatioNoBouncy, calmIfReduced(BounceDamping), 0f)
        assertEquals(Spring.DampingRatioNoBouncy, calmIfReduced(WobbleDamping), 0f)
    }

    @Test fun theGlassIsSeeThroughAndTheWarpIsStrong() {
        // A thin veil over the blur, so what is behind the glass shows; the refraction carries the look.
        assert(BlooGlass.Veil <= 0.2f)
        assert(BlooGlass.CardVeil <= 0.2f)
        assert(BlooGlass.Refraction.DisplacementDp >= 30f)
    }
}
