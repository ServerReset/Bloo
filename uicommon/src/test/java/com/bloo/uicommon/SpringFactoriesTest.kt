package com.bloo.uicommon

import androidx.compose.animation.core.Spring
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The non-composable spring factories ([bounceSpring], [calmSpring], [softSpring],
 * [floatingSpring]) and the charge easing: the motion feel of the whole app hangs off these
 * wirings, so a damping ratio swapped by accident should fail here, not in a user's eye.
 */
class SpringFactoriesTest {

    @Test fun bounceSpringUsesTheAppBounceAtTheGivenStiffness() {
        val byDefault = bounceSpring<Float>()
        assertEquals(0.6f, byDefault.dampingRatio)
        assertEquals(Spring.StiffnessLow, byDefault.stiffness)
        val custom = bounceSpring<Float>(Spring.StiffnessMedium)
        assertEquals(0.6f, custom.dampingRatio)
        assertEquals(Spring.StiffnessMedium, custom.stiffness)
    }

    @Test fun calmSpringNeverBounces() {
        val calm = calmSpring<Float>(Spring.StiffnessMediumLow)
        assertEquals(Spring.DampingRatioNoBouncy, calm.dampingRatio)
        assertEquals(Spring.StiffnessMediumLow, calm.stiffness)
    }

    @Test fun softSpringSitsBetweenBounceAndCalm() {
        val soft = softSpring<Float>(Spring.StiffnessLow)
        assertEquals(0.82f, soft.dampingRatio)
        // Between the app bounce (0.6) and critical damping (1.0): a settling with at most a
        // whisper of overshoot, well short of the bounce spring's swing.
        assertTrue(soft.dampingRatio > BounceDamping)
        assertTrue(soft.dampingRatio < Spring.DampingRatioNoBouncy)
        assertEquals(Spring.StiffnessLow, soft.stiffness)
    }

    @Test fun floatingSpringCarriesItsOwnStiffness() {
        val floating = floatingSpring<Float>()
        assertEquals(0.6f, floating.dampingRatio)
        assertEquals(200f, floating.stiffness)
    }

    @Test fun chargeRampEasingStartsSlowEndsSlowAndPassesTheMiddle() {
        assertEquals(0f, ChargeRampEasing.transform(0f), 1e-6f)
        assertEquals(1f, ChargeRampEasing.transform(1f), 1e-6f)
        // The (0.42, 0) -> (0.58, 1) curve is symmetric, so its midpoint is exact.
        assertEquals(0.5f, ChargeRampEasing.transform(0.5f), 1e-4f)
        // Slow start: a quarter of the way in time is well under a quarter of the distance.
        assertTrue(ChargeRampEasing.transform(0.25f) < 0.25f)
        assertTrue(ChargeRampEasing.transform(0.75f) > 0.75f)
    }
}
