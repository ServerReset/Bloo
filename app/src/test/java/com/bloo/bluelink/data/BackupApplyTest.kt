package com.bloo.bluelink.data

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The backup-apply helpers: [putTyped] never writes a value under a key holding the other type
 * (a wrong-typed value would crash-loop every read), [removeNamed] drops a setting under both
 * its string and boolean keys, and [readableBackupFrom] is the sync-side gate on top of the
 * shared format checks.
 */
class BackupApplyTest {

    @Test fun putTypedWritesIntoAbsentAndSameTypedKeysOnly() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("theme") to "dark",
            booleanPreferencesKey("haptics") to true,
        )
        prefs.putTyped(
            strings = mapOf("theme" to "light", "haptics" to "not-a-bool", "fresh" to "new"),
            bools = mapOf("haptics" to false, "theme" to true, "vibrancy" to true),
        )
        assertEquals("light", prefs[stringPreferencesKey("theme")], "string over string overwrites")
        assertEquals("new", prefs[stringPreferencesKey("fresh")], "string into an absent key lands")
        assertEquals(false, prefs[booleanPreferencesKey("haptics")], "bool over bool overwrites")
        assertEquals(true, prefs[booleanPreferencesKey("vibrancy")], "bool into an absent key lands")
        // The cross-typed writes were refused: the typed state on disk is exactly the four
        // same-typed writes (DataStore keys match by name, so read the typed map, not by key).
        assertEquals(
            mapOf<String, Any>("theme" to "light", "fresh" to "new", "haptics" to false, "vibrancy" to true),
            prefs.toNameMap(),
        )
    }

    @Test fun removeNamedDropsBothTypedKeysAndKeepsOthers() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("gone") to "x",
            booleanPreferencesKey("gone") to true,
            stringPreferencesKey("kept") to "y",
        )
        prefs.removeNamed(listOf("gone"))
        assertEquals(null, prefs[stringPreferencesKey("gone")])
        assertEquals(null, prefs[booleanPreferencesKey("gone")])
        assertEquals("y", prefs[stringPreferencesKey("kept")])
        // Removing an absent name is a no-op, not an error.
        prefs.removeNamed(listOf("never-there"))
        assertEquals("y", prefs[stringPreferencesKey("kept")])
    }

    @Test fun readableBackupGateRejectsUnreadableFiles() {
        assertNull(readableBackupFrom("not json", "import"))
        assertNull(readableBackupFrom("""{"_format":"other","prefs":{}}""", "import"))
        val future = SyncMerge.BACKUP_VERSION + 1
        assertNull(readableBackupFrom("""{"_format":"bloo-settings","_version":$future,"prefs":{}}""", "adopt"))
        assertNull(readableBackupFrom("""{"_format":"bloo-settings"}""", "import"))
        assertNull(readableBackupFrom("""{"_format":"bloo-settings","prefs":[1]}""", "import"))
    }

    @Test fun readableBackupGateAcceptsARealExportAndItsPrefs() {
        val exported = SyncMerge.buildExport(
            prefs = mapOf<String, Any>("theme" to "dark"),
            dirtyKeys = emptySet(),
        )
        val root = readableBackupFrom(exported, "import")
        assertEquals("bloo-settings", (root?.get("_format") as? kotlinx.serialization.json.JsonPrimitive)?.content)
        assertEquals(true, root?.get("prefs") is kotlinx.serialization.json.JsonObject)
        assertEquals("dark", root?.get("prefs")?.jsonObject?.get("theme")?.let { (it as kotlinx.serialization.json.JsonPrimitive).content })
    }
}
