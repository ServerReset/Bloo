package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * [notificationPrefsFrom]: the defaults are the safety net every alert decision reads first
 * (all alerts on, door 5 min, running/unlocked 10 min), and stored text that does not parse
 * falls back to them rather than breaking the decode.
 */
class NotificationPrefsDecodeTest {

    @Test fun emptyPrefsDecodeToTheDefaults() {
        val prefs = notificationPrefsFrom(mutablePreferencesOf())
        assertEquals(SettingsStore.NotificationPrefs(), prefs)
        assertEquals(5, prefs.doorOpenMinutes)
        assertEquals(10, prefs.runningMinutes)
        assertEquals(10, prefs.unlockedMinutes)
    }

    @Test fun storedSwitchesAndMinutesWin() {
        val prefs = notificationPrefsFrom(
            mutablePreferencesOf(
                booleanPreferencesKey(AlertKeys.SERVICE) to false,
                booleanPreferencesKey(AlertKeys.TIRE_PRESSURE) to false,
                stringPreferencesKey(AlertKeys.DOOR_MINUTES) to "7",
                stringPreferencesKey(AlertKeys.RUNNING_MINUTES) to "3",
            ),
        )
        assertFalse(prefs.service)
        assertFalse(prefs.tirePressure)
        assertEquals(7, prefs.doorOpenMinutes)
        assertEquals(3, prefs.runningMinutes)
        // Untouched fields keep their defaults.
        assertEquals(true, prefs.unlocked)
        assertEquals(10, prefs.unlockedMinutes)
    }

    @Test fun unparsableMinutesFallBackToTheDefaults() {
        val prefs = notificationPrefsFrom(
            mutablePreferencesOf(
                stringPreferencesKey(AlertKeys.DOOR_MINUTES) to "abc",
                stringPreferencesKey(AlertKeys.RUNNING_MINUTES) to "3.5",
                stringPreferencesKey(AlertKeys.UNLOCKED_MINUTES) to "",
            ),
        )
        assertEquals(5, prefs.doorOpenMinutes)
        assertEquals(10, prefs.runningMinutes)
        assertEquals(10, prefs.unlockedMinutes)
    }
}
