package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * [containsWord] replaced a per-vehicle `Regex("\\b" + Regex.escape(name) + "\\b")` in
 * [resolveCommandTarget], so it must agree with `\b` exactly on the cases that matter.
 */
class ContainsWordTest {
    private fun viaRegex(text: String, word: String): Boolean =
        Regex("\\b" + Regex.escape(word) + "\\b").containsMatchIn(text)

    @Test
    fun matchesWholeWordsOnly() {
        assertTrue(containsWord("lock my car", "my car"))
        assertFalse(containsWord("lock mycargo", "car"))
        assertTrue(containsWord("weekend car", "car"))
    }

    @Test
    fun boundariesArePunctuationAware() {
        assertTrue(containsWord("daisy, come here", "daisy"))
        assertTrue(containsWord("(daisy)", "daisy"))
        assertTrue(containsWord("daisy's car", "daisy"))
    }

    @Test
    fun laterOccurrenceCountsWhenTheFirstIsInsideAWord() {
        assertTrue(containsWord("mydaisy and daisy", "daisy"))
    }

    @Test
    fun emptyWordNeverMatches() {
        assertFalse(containsWord("anything", ""))
    }

    @Test
    fun agreesWithTheRegexItReplaced() {
        val texts = listOf(
            "lock my car", "lock mycargo", "daisy, come here", "(daisy)", "daisy's car",
            "mydaisy and daisy", "IONIQ 5 at home", "ioniq 50", "my ioniq 5",
            "weekend car", "weekendcar", "car wash car",
        )
        val words = listOf("my car", "car", "daisy", "ioniq 5", "weekend car")
        for (t in texts) for (w in words) {
            assertEquals(viaRegex(t, w), containsWord(t, w), "text=\"$t\" word=\"$w\"")
        }
    }
}
