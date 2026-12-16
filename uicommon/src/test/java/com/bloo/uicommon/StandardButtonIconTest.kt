package com.bloo.uicommon

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The standard glyph for a button label: one place each choice lives, so a renamed label must not silently lose its glyph. */
class StandardButtonIconTest {
    @Test fun `a dismissive label gets the close`() {
        assertEquals(AppIcons.Close, standardButtonIcon("Cancel"))
        assertEquals(AppIcons.Close, standardButtonIcon("Not now"))
    }

    @Test fun `a destructive label gets the bin, never the close`() {
        // Removing something must never look like cancelling it.
        for (label in listOf("Clear", "Remove", "Delete", "Remove PIN")) {
            assertEquals(Icons.Filled.Delete, standardButtonIcon(label), label)
        }
    }

    @Test fun `an unknown or empty label has no glyph`() {
        assertNull(standardButtonIcon("Something new"))
        assertNull(standardButtonIcon(""))
    }
}
