package com.bloo.bluelink.widget

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The strip fits every size it can be resized to: the smallest keeps a control, the widest keeps four, a tall one adds lines. */
class StripPlanTest {
    @Test fun theSmallestStripKeepsARoundControl() {
        val plan = planStrip(widthDp = 200f, heightDp = 56f, fontScale = 1f)
        assertTrue(plan.controlCount >= 1)
        assertTrue(plan.buttonDp >= 32f)
        assertFalse(plan.tall, "56dp is the one-row strip")
        assertFalse(plan.showState)
        assertEquals(22f, plan.valueSp)
    }

    @Test fun aNormalStripKeepsItsProportions() {
        val plan = planStrip(widthDp = 330f, heightDp = 72f, fontScale = 1f)
        assertEquals(4, plan.controlCount)
        assertEquals(38.24f, plan.buttonDp, 0.01f)
    }

    @Test fun aWiderStripNeverLosesControls() {
        val widths = listOf(200f, 250f, 330f, 410f, 600f)
        val counts = widths.map { planStrip(it, 72f, 1f).controlCount }
        assertEquals(counts.sorted(), counts, "controls grow with width: $counts")
        assertEquals(4, counts.last(), "the widest keeps all four")
    }

    @Test fun aTallerStripGainsTheStateLineAndTheBar() {
        val short = planStrip(330f, 72f, 1f)
        val tall = planStrip(330f, 140f, 1f)
        assertFalse(short.tall)
        assertTrue(tall.tall)
        assertTrue(tall.showState)
        assertTrue(tall.showBar)
        assertTrue(tall.buttonDp > short.buttonDp, "the control grows with the row")
        assertTrue(tall.valueSp > short.valueSp, "the value grows with the row")
    }

    @Test fun aCarWithoutABatteryGetsNoBar() {
        assertFalse(planStrip(330f, 140f, 1f, hasBattery = false).showBar)
    }

    @Test fun aLargeFontScaleNeedsMoreHeightForTheExtraLines() {
        assertFalse(planStrip(330f, 96f, 2f).tall, "the same height holds fewer lines at 2x")
        assertTrue(planStrip(330f, 96f, 1f).tall)
    }

    @Test fun everySizeStaysInsideItsBounds() {
        for (w in listOf(110f, 200f, 330f, 480f, 800f)) {
            for (h in listOf(40f, 56f, 72f, 96f, 140f)) {
                val plan = planStrip(w, h, 1f)
                assertTrue(plan.buttonDp in 32f..54f, "button ${plan.buttonDp} at ${w}x$h")
                assertTrue(plan.controlCount in 1..4, "controls ${plan.controlCount} at ${w}x$h")
                assertTrue(plan.valueSp in 22f..30f, "value ${plan.valueSp} at ${w}x$h")
            }
        }
    }

    @Test fun theBoundsHoldAtTheAccessibilityScale() {
        for (w in listOf(110f, 200f, 330f, 480f, 800f)) {
            for (h in listOf(40f, 56f, 72f, 96f, 140f)) {
                for (fs in listOf(1.3f, 2f)) {
                    val plan = planStrip(w, h, fs)
                    assertTrue(plan.buttonDp in 32f..54f, "button ${plan.buttonDp} at ${w}x$h fs=$fs")
                    assertTrue(plan.controlCount in 1..4, "controls ${plan.controlCount} at ${w}x$h fs=$fs")
                    assertTrue(plan.valueSp in 22f..30f, "value ${plan.valueSp} at ${w}x$h fs=$fs")
                }
            }
        }
    }

    @Test fun theSmallestStripStaysOneLineAtTheAccessibilityScale() {
        val plan = planStrip(250f, 56f, 1.3f)
        assertFalse(plan.tall, "one row at 1.3x: no state line or bar to clip")
        assertFalse(plan.showState)
    }
}
