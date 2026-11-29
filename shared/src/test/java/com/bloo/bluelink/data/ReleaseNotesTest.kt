package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReleaseNotesTest {
    @Test
    fun `subjects are grouped by their area, in the order they came`() {
        val notes = """
            - Map: rebuild the engine [screens]
            - AutoLock: one notification per lock
            - Map: remove dead code around the engine
            - Keep the newer car reading
        """.trimIndent()
        assertEquals(
            listOf(
                NoteSection("Map", listOf("Rebuild the engine", "Remove dead code around the engine")),
                NoteSection("AutoLock", listOf("One notification per lock")),
                NoteSection("Other", listOf("Keep the newer car reading")),
            ),
            ReleaseNotes.sections(notes),
        )
    }

    @Test
    fun `the old uninstall note, CI tags, merges and blanks are left out`() {
        val notes = """
            Installer saying "App not installed"? That copy was signed with Bloo's old key, and Android will not install any newer build over it.

            - Merge pull request #12 from someone/wearos: Support Wear OS 5+ devices
            - Play: copy watch testers after the watch commits [eu-live]
            **Full Changelog**: https://example.com
        """.trimIndent()
        val sections = ReleaseNotes.sections(notes)
        val all = sections.flatMap { it.items }
        assertTrue(all.none { "old key" in it || "[" in it || "Merge" in it || "Changelog" in it }, all.toString())
        assertEquals(listOf("Play", "Other"), sections.map { it.title })
        assertTrue("Support Wear OS 5+ devices" in all)
    }

    @Test
    fun `notes with no areas read as one Changes section, and nothing reads as nothing`() {
        assertEquals(listOf(NoteSection("Changes", listOf("Fix the widget", "Faster start"))), ReleaseNotes.sections("- fix the widget\n- Faster start."))
        assertEquals(emptyList(), ReleaseNotes.sections(null))
        assertEquals(emptyList(), ReleaseNotes.sections("  \n "))
    }
}
