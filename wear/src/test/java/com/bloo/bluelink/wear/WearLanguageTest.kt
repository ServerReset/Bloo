package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WearLanguageTest {
    @Test fun pickerOptionsCoverEveryShippedLanguage() {
        assertEquals(setOf("en", "es", "fr", "pt", "hi", "ar", "zh"), wearLanguageOptions.map { it.first }.toSet())
        for ((tag, _) in wearLanguageOptions) {
            if (tag != "en") assertTrue(wearStringsFor(tag) != WearStringsEn, tag)
        }
    }

    @Test fun unknownLanguagesFallBackToEnglish() {
        assertEquals(WearStringsEn, wearStringsFor("en"))
        assertEquals(WearStringsEn, wearStringsFor("xx"))
        assertEquals(WearStringsEn, wearStringsFor(null))
    }
}
