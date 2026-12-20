package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * The typed-preference readers every settings decode goes through ([intOr]/[floatOr]/[flag] with
 * their fallbacks, [toNameMap] as the one view sync and search share) and [notificationSignature],
 * which decides when the notifications flow re-emits: it must move exactly when a key
 * [decodeNotificationPrefs] reads moves, and never otherwise.
 */
class PreferencesReadersTest {

    private val num = stringPreferencesKey("num")
    private val text = stringPreferencesKey("text")

    @Test fun intOrReadsWhatParsesAndDefaultsTheRest() {
        assertEquals(42, mutablePreferencesOf(num to "42").intOr(num, -1))
        assertEquals(-3, mutablePreferencesOf(num to "-3").intOr(num, -1))
        assertEquals(-1, mutablePreferencesOf().intOr(num, -1))
        assertEquals(-1, mutablePreferencesOf(num to "abc").intOr(num, -1))
        assertEquals(-1, mutablePreferencesOf(num to "4.5").intOr(num, -1))
    }

    @Test fun floatOrReadsWhatParsesAndDefaultsTheRest() {
        assertEquals(1.5f, mutablePreferencesOf(text to "1.5").floatOr(text, -1f))
        assertEquals(2f, mutablePreferencesOf(text to "2").floatOr(text, -1f))
        assertEquals(-1f, mutablePreferencesOf().floatOr(text, -1f))
        assertEquals(-1f, mutablePreferencesOf(text to "x").floatOr(text, -1f))
    }

    @Test fun flagIsStrictAndDefaultsWhenAbsentOrUnparsable() {
        assertEquals(true, mutablePreferencesOf(text to "true").flag(text, default = false))
        assertEquals(false, mutablePreferencesOf(text to "false").flag(text, default = true))
        assertEquals(true, mutablePreferencesOf().flag(text, default = true))
        assertEquals(false, mutablePreferencesOf().flag(text, default = false))
        assertEquals(true, mutablePreferencesOf(text to "yes").flag(text, default = true))
        assertEquals(false, mutablePreferencesOf(text to "1").flag(text, default = false))
    }

    @Test fun toNameMapFlattensKeysToTypedValues() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("name") to "Daisy",
            intPreferencesKey("count") to 3,
            booleanPreferencesKey("on") to true,
            floatPreferencesKey("ratio") to 1.5f,
        )
        assertEquals(
            mapOf<String, Any>("name" to "Daisy", "count" to 3, "on" to true, "ratio" to 1.5f),
            prefs.toNameMap(),
        )
        assertEquals(emptyMap(), mutablePreferencesOf().toNameMap())
    }

    @Test fun notificationSignatureMovesOnlyWithTrackedKeys() {
        val empty = mutablePreferencesOf()
        val sig = notificationSignature(empty)
        assertEquals(sig, notificationSignature(mutablePreferencesOf()), "deterministic")

        // A tracked switch written (even to its default's opposite) moves it.
        assertNotEquals(sig, notificationSignature(mutablePreferencesOf(booleanPreferencesKey(AlertKeys.SERVICE) to false)))
        // A tracked threshold string moves it.
        assertNotEquals(
            notificationSignature(mutablePreferencesOf(stringPreferencesKey(AlertKeys.DOOR_MINUTES) to "5")),
            notificationSignature(mutablePreferencesOf(stringPreferencesKey(AlertKeys.DOOR_MINUTES) to "6")),
        )
        // An untracked key, however noisy, does not.
        assertEquals(sig, notificationSignature(mutablePreferencesOf(stringPreferencesKey("unrelated_key") to "x")))
    }
}
