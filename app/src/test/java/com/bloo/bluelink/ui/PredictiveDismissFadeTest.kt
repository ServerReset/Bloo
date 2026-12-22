package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals

/** Predictive back on the expanded map: the gesture progress is the blur fade, clamped to the same 0..1 the bar drag produces. */
class PredictiveDismissFadeTest {
    @Test fun noGestureNoFade() {
        assertEquals(0f, predictiveDismissFade(0f))
    }

    @Test fun halfwayFadesHalfway() {
        assertEquals(0.5f, predictiveDismissFade(0.5f))
    }

    @Test fun committedGestureFullyFades() {
        assertEquals(1f, predictiveDismissFade(1f))
    }

    @Test fun overshootClamps() {
        assertEquals(1f, predictiveDismissFade(1.4f))
        assertEquals(0f, predictiveDismissFade(-0.2f))
    }
}
