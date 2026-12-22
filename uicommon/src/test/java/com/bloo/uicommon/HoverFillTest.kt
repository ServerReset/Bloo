package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Desktop pointer hover on standard buttons: the fill lightens a token step toward white. */
class HoverFillTest {
    @Test fun opaqueFillLightensTowardWhite() {
        val hovered = hoverFill(Color.Black)
        assertEquals(1f, hovered.alpha)
        assertTrue(hovered.red > 0f && hovered.red < 0.25f, "red=${hovered.red}")
        assertEquals(hovered.red, hovered.green)
        assertEquals(hovered.red, hovered.blue)
    }

    @Test fun translucentFillStaysTranslucent() {
        val hovered = hoverFill(Color(1f, 0f, 0f, 0.5f))
        assertTrue(hovered.alpha > 0.5f && hovered.alpha < 1f, "alpha=${hovered.alpha}")
        assertEquals(1f, hovered.red)
    }

    @Test fun tintTokenIsASmallLift() {
        assertTrue(BlooAlpha.HoverTint > 0f && BlooAlpha.HoverTint < 0.3f)
    }
}
