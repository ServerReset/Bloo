package com.bloo.bluelink.data

import com.bloo.bluelink.rethrowIfCancellation
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** "When was this": the relative time label and the cancellation rethrow rule. */
class RelativeLabelTest {
    private val now = System.currentTimeMillis()

    @Test fun `an unknown or nonsensical timestamp is blank`() {
        assertEquals("", relativeLabel(null))
        assertEquals("", relativeLabel(0L))
        assertEquals("", relativeLabel(-5L))
    }

    @Test fun `the buckets read just now, minutes, hours, days`() {
        assertEquals("just now", relativeLabel(now - 30_000))
        assertEquals("5 min ago", relativeLabel(now - 5 * 60_000))
        assertEquals("2 hr ago", relativeLabel(now - 2 * 3_600_000))
        assertEquals("1 day ago", relativeLabel(now - 26 * 3_600_000))
        assertEquals("3 days ago", relativeLabel(now - 3 * 86_400_000 - 3_600_000))
    }

    @Test fun `cancellation is rethrown and other failures are not`() {
        assertFailsWith<CancellationException> { rethrowIfCancellation(CancellationException("stopped")) }
        rethrowIfCancellation(IllegalStateException("ordinary failure"))
    }
}
