package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CompactTextTest {
    @Test fun ordinaryPhonesAndTabletsKeepTheirWords() {
        assertFalse(compactText(411f, 891f, 1f, 1f))
        assertFalse(compactText(360f, 640f, 1f, 1f))
        assertFalse(compactText(344f, 740f, 1.15f, 1f))
        assertFalse(compactText(411f, 891f, 1.5f, 1f), "large text on a full-width phone still has room for words")
        assertFalse(compactText(1280f, 800f, 1.5f, 1.3f))
    }

    @Test fun veryLargeTextOrDisplaySizeGoesToSymbols() {
        assertTrue(compactText(274f, 594f, 1.5f, 1f))
        assertTrue(compactText(411f, 891f, 2f, 1f))
        assertTrue(compactText(320f, 700f, 1f, 1.3f), "display size turned well up")
    }

    @Test fun aCoverScreenGoesToSymbols() = assertTrue(compactText(360f, 374f, 1f, 1f))
}
