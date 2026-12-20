package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * [settingsBackupProblemFrom]: the gate every settings file passes before import or share-sheet
 * handling, whatever way it arrives. Each rejection is a hand-edited or foreign file, so the
 * messages and the order they are checked in are pinned.
 */
class SettingsBackupProblemTest {

    @Test fun unparseableTextIsAnInvalidFile() {
        assertEquals("Invalid settings file", settingsBackupProblemFrom("not json at all"))
        assertEquals("Invalid settings file", settingsBackupProblemFrom("[1,2,3]"))
    }

    @Test fun aForeignFormatIsNotABlooBackup() {
        assertEquals(
            "Not a Bloo settings backup",
            settingsBackupProblemFrom("""{"_format":"something-else","prefs":{}}"""),
        )
        assertEquals("Not a Bloo settings backup", settingsBackupProblemFrom("""{"prefs":{}}"""))
        // A wrongly-typed _format is not the string either (guards, never throwing accessors).
        assertEquals(
            "Not a Bloo settings backup",
            settingsBackupProblemFrom("""{"_format":7,"prefs":{}}"""),
        )
    }

    @Test fun aNewerFormatVersionIsRefusedUntilTheAppUpdates() {
        val future = SyncMerge.BACKUP_VERSION + 1
        assertEquals(
            "This backup was made with a newer version of Bloo. Update the app first.",
            settingsBackupProblemFrom("""{"_format":"bloo-settings","_version":$future,"prefs":{}}"""),
        )
        // The current version, and a missing version (read as 1), both pass this gate.
        assertNull(settingsBackupProblemFrom("""{"_format":"bloo-settings","_version":${SyncMerge.BACKUP_VERSION},"prefs":{}}"""))
        assertNull(settingsBackupProblemFrom("""{"_format":"bloo-settings","prefs":{}}"""))
    }

    @Test fun aBackupWithoutSettingsObjectHasNoData() {
        assertEquals("Settings file has no data", settingsBackupProblemFrom("""{"_format":"bloo-settings"}"""))
        assertEquals(
            "Settings file has no data",
            settingsBackupProblemFrom("""{"_format":"bloo-settings","prefs":[1,2]}"""),
        )
    }

    @Test fun aRealExportPassesTheGate() {
        val exported = SyncMerge.buildExport(
            prefs = mapOf<String, Any>("theme" to "dark", "haptics" to true),
            dirtyKeys = emptySet(),
        )
        assertNull(settingsBackupProblemFrom(exported))
    }
}
