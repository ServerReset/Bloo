package com.bloo.bluelink.widget

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.bloo.bluelink.data.CarAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The widget's shared rules: its two short-lived marks expire, and its control list is one ordering. */
class WidgetSharedTest {
    private val now = 1_000_000L

    @Test fun `an unlock prompt is armed only for its car, and only while fresh`() {
        val fresh = mutablePreferencesOf(WidgetKeys.ARMED to "V|${now - 1_000}")
        assertTrue(fresh.unlockArmedFor("V", now))
        assertFalse(fresh.unlockArmedFor("OTHER", now), "another car's arm must not unlock this one")
        assertFalse(
            mutablePreferencesOf(WidgetKeys.ARMED to "V|${now - UNLOCK_CONFIRM_MS - 1}").unlockArmedFor("V", now),
            "an expired prompt is not an arm",
        )
        assertFalse(mutablePreferencesOf().unlockArmedFor("V", now), "never armed")
    }

    @Test fun `a failure note shows only while fresh`() {
        assertEquals("Could not reach the car", mutablePreferencesOf(WidgetKeys.NOTE to "Could not reach the car|${now - 1_000}").freshNote(now))
        assertNull(mutablePreferencesOf(WidgetKeys.NOTE to "Could not reach the car|${now - NOTE_MS - 1}").freshNote(now))
        assertNull(mutablePreferencesOf().freshNote(now))
    }

    @Test fun `the controls are lock first, then the chosen ones in order`() {
        assertEquals(
            listOf(CarAction.TOGGLE_LOCK, CarAction.TOGGLE_CLIMATE, CarAction.TOGGLE_CHARGE, CarAction.FLASH_LIGHTS),
            widgetActionKeys(climate = true, charge = true, flash = true, hasBattery = true),
        )
        // A car without a battery is never offered charge, even when the option is on.
        assertEquals(
            listOf(CarAction.TOGGLE_LOCK, CarAction.TOGGLE_CLIMATE, CarAction.FLASH_LIGHTS),
            widgetActionKeys(climate = true, charge = true, flash = true, hasBattery = false),
        )
        // Lock is always there.
        assertEquals(listOf(CarAction.TOGGLE_LOCK), widgetActionKeys(climate = false, charge = false, flash = false, hasBattery = true))
    }

    @Test fun `widget options default to the useful thing`() {
        // A widget placed without configuring still does the useful thing.
        val o = WidgetOptions.of(mutablePreferencesOf())
        assertTrue(o.climate && o.charge && o.flash && WidgetModule.REFRESH in o.modules && o.photo && o.extras)
        assertFalse(o.compact)
        assertFalse(o.levelTint)
        assertEquals(WidgetCorner.MEDIUM, o.corner)
        assertEquals(WidgetTextSize.NORMAL, o.textSize)
        assertEquals(WidgetPhoto.BLUR_MEDIUM, o.blur)
    }

    @Test fun `widget options keep what was chosen, and survive a bad index`() {
        val o = WidgetOptions.of(
            mutablePreferencesOf(
                WidgetKeys.SHOW_CLIMATE to false,
                WidgetKeys.COMPACT to true,
                WidgetKeys.CORNER to WidgetCorner.LARGE.ordinal,
                WidgetKeys.TEXT_SIZE to 99,
            ),
        )
        assertFalse(o.climate)
        assertTrue(o.compact)
        assertEquals(WidgetCorner.LARGE, o.corner)
        // A stored index from a future version is not a crash and not a wrong size: it is the default.
        assertEquals(WidgetTextSize.NORMAL, o.textSize)
    }

    @Test fun `the strip's saved controls are parsed, deduplicated, and only real ones`() {
        assertNull(StripControl.parse(null), "nothing saved")
        assertNull(StripControl.parse(""), "an empty list is not a choice")
        assertNull(StripControl.parse("bogus"), "no known control")
        assertEquals(listOf(StripControl.LOCK, StripControl.CLIMATE), StripControl.parse("lock,lock,climate"), "order kept, repeats once")
        assertEquals(listOf(StripControl.CLIMATE, StripControl.LOCK), StripControl.parse("climate,lock"))
    }

    @Test fun `a strip with no saved controls follows the old switches`() {
        val opts = WidgetOptions.of(mutablePreferencesOf(WidgetKeys.SHOW_CHARGE to false))
        assertEquals(listOf(StripControl.LOCK, StripControl.CLIMATE, StripControl.FLASH), opts.stripControls)
        // A saved list wins over the switches.
        assertEquals(listOf(StripControl.FLASH), WidgetOptions.of(mutablePreferencesOf(WidgetKeys.STRIP_CONTROLS to "flash")).stripControls)
    }

    @Test fun `every strip control wears its own icon`() {
        // A copy-paste mistake here shows the wrong glyph on a button, which nothing else would catch.
        val icons = StripControl.entries.map { previewGlyph(it.action) }
        assertEquals(StripControl.entries.size, icons.toSet().size, "distinct icons: $icons")
    }
}
