package com.bloo.bluelink.ui

import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a released card does: lands only when it finished, has somewhere to land, and went far enough or fast enough that way. */
class PinDropTest {
    private val card = Rect(left = 500f, top = 100f, right = 900f, bottom = 300f)
    private val slot = Rect(left = 20f, top = 500f, right = 380f, bottom = 501f)

    private fun drop(
        finished: Boolean = true,
        dragX: Float = -200f,
        sign: Float = -1f,
        flick: Float = 0f,
        target: Rect? = slot,
    ) = decidePinDrop(finished, dragX, sign, flick, target, card)

    @Test fun aReleaseWithNowhereToLandReturnsTheCard() {
        // The slot is not laid out yet: the card goes back, it does not vanish or stick.
        assertEquals(PinDrop.Return, drop(target = null))
    }

    @Test fun anUnfinishedDragReturnsTheCard() = assertEquals(PinDrop.Return, drop(finished = false))

    @Test fun aLongEnoughDragLands() {
        // Pinning drags toward the car's column (sign -1). The slot is 480 px away: 30% of that is 144 px.
        assertEquals(PinDrop.Land(slot), drop(dragX = -200f))
    }

    @Test fun aShortSlowDragReturns() = assertEquals(PinDrop.Return, drop(dragX = -40f))

    @Test fun aFlickLandsFromLessDistance() = assertEquals(PinDrop.Land(slot), drop(dragX = -40f, flick = -1200f))

    @Test fun theWrongDirectionNeverLands() {
        assertEquals(PinDrop.Return, drop(dragX = 300f))
        assertEquals(PinDrop.Return, drop(dragX = 40f, flick = 1200f))
    }

    @Test fun unpinningUsesTheSameRule() {
        // Pinned, the card goes back the other way (toward the stack, away from the car's column).
        val back = Rect(left = 500f, top = 100f, right = 900f, bottom = 300f)
        val result = decidePinDrop(finished = true, dragX = 250f, sign = 1f, flickPxPerSec = 0f, target = back, bounds = Rect(20f, 500f, 380f, 700f))
        assertTrue(result is PinDrop.Land)
    }
}
