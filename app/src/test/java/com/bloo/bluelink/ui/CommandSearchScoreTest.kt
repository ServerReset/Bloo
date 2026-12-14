package com.bloo.bluelink.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** How a command palette query ranks one command: the ladder from an exact title down to the fuzzy fallback. */
class CommandSearchScoreTest {
    private fun cmd(title: String, keywords: String = "", aliases: List<String> = emptyList()) = CommandMetadata(
        id = title,
        title = title,
        description = "",
        category = CommandCategory.LOCK,
        icon = Icons.Filled.Lock,
        keywords = keywords,
        aliases = aliases,
    )

    private val lock = cmd("Lock car", keywords = "secure close doors", aliases = listOf("lock", "lockup"))

    @Test fun `an exact title outranks a prefix`() {
        assertEquals(1000, commandSearchScore("lock car", lock))
        assertEquals(800, commandSearchScore("lock", lock))
    }

    @Test fun `matching is case-insensitive`() {
        assertEquals(1000, commandSearchScore("LOCK CAR", lock))
        assertEquals(800, commandSearchScore("LoCk", lock))
    }

    @Test fun `keywords rank below the title but above a partial title`() {
        // Any keyword hit is 600: the prefix rung (500) is shadowed, since a prefix is also "in".
        assertEquals(600, commandSearchScore("doors", lock))
        assertEquals(600, commandSearchScore("secure", lock))
    }

    @Test fun `aliases have their own rungs`() {
        // The title is checked first, so a query the title also matches never reaches the alias rungs.
        val noKeywords = cmd("Lock car", aliases = listOf("unlock", "lockup"))
        assertEquals(750, commandSearchScore("unlock", noKeywords)) // exact alias
        assertEquals(700, commandSearchScore("locku", noKeywords)) // alias prefix
        assertEquals(550, commandSearchScore("ckup", noKeywords)) // inside an alias
    }

    @Test fun `a partial title match still scores`() {
        assertEquals(400, commandSearchScore("ar", lock) ?: 0) // inside "lock car"
    }

    @Test fun `nothing matching is null`() {
        assertNull(commandSearchScore("zzz", lock))
    }

    @Test fun `fuzzy matching is a fallback only when asked for, one token at a time`() {
        // One typo away from a title word.
        assertNull(commandSearchScore("lok", lock))
        assertEquals(150, commandSearchScore("lok", lock, fuzzy = true))
        // Multi-word queries never fuzzy-match: the token is compared whole against single words.
        assertNull(commandSearchScore("lock cxr", lock, fuzzy = true))
    }
}
