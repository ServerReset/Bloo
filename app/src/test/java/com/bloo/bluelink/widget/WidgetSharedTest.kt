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
}
