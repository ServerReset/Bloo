package com.bloo.bluelink.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The dirty-set bookkeeping sync uploads are driven by: [dirtyKeySet] decoding the stored CSV,
 * and the write-or-remove helpers ([putNonBlank]/[putOrRemove]) every tracked write goes
 * through. A dropped blank or a kept stale value here means a setting silently never uploads.
 */
class SettingsDirtyKeysTest {

    private val dirtyKey = stringPreferencesKey(PrefKeys.SYNC_DIRTY_KEYS)
    private val sample = stringPreferencesKey("sample")

    @Test fun dirtyKeySetDecodesTheCsvDroppingBlanks() {
        assertTrue(mutablePreferencesOf().dirtyKeySet().isEmpty())
        assertTrue(mutablePreferencesOf(dirtyKey to "").dirtyKeySet().isEmpty())
        assertEquals(setOf("a", "b"), mutablePreferencesOf(dirtyKey to "a,b").dirtyKeySet())
        assertEquals(setOf("a", "b"), mutablePreferencesOf(dirtyKey to "a,,b,").dirtyKeySet())
        assertEquals(setOf("a"), mutablePreferencesOf(dirtyKey to "a,a").dirtyKeySet())
        assertEquals(setOf("a"), mutablePreferencesOf(dirtyKey to "a, ,").dirtyKeySet())
    }

    @Test fun putNonBlankStoresTextAndRemovesBlankOrNull() {
        val prefs = mutablePreferencesOf(sample to "old")
        prefs.putNonBlank(sample, "new")
        assertEquals("new", prefs[sample])
        prefs.putNonBlank(sample, null)
        assertEquals(null, prefs[sample])
        prefs.putNonBlank(sample, "back")
        prefs.putNonBlank(sample, "")
        assertEquals(null, prefs[sample])
        prefs.putNonBlank(sample, "back")
        prefs.putNonBlank(sample, "   ")
        assertEquals(null, prefs[sample])
    }

    @Test fun putOrRemoveStoresTextAndRemovesNull() {
        val prefs = mutablePreferencesOf(sample to "old")
        prefs.putOrRemove(sample, 42)
        assertEquals("42", prefs[sample])
        prefs.putOrRemove(sample, true)
        assertEquals("true", prefs[sample])
        prefs.putOrRemove(sample, null)
        assertEquals(null, prefs[sample])
    }
}
