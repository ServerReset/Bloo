package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WearStringsTest {
    @Test
    fun spanishTagsGetSpanishRestGetEnglish() {
        assertEquals(WearStringsEs, wearStringsFor("es"))
        assertEquals(WearStringsEs, wearStringsFor("es-US"))
        assertEquals(WearStringsEn, wearStringsFor("en"))
        assertEquals(WearStringsEn, wearStringsFor(null))
        assertEquals(WearStringsEn, wearStringsFor(""))
        assertEquals(WearStringsFr, wearStringsFor("fr"))
        assertEquals(WearStringsFr, wearStringsFor("fr-CA"))
        assertEquals(WearStringsPt, wearStringsFor("pt"))
        assertEquals(WearStringsPt, wearStringsFor("pt-BR"))
        assertEquals(WearStringsHi, wearStringsFor("hi"))
        assertEquals(WearStringsHi, wearStringsFor("hi-IN"))
        assertEquals(WearStringsAr, wearStringsFor("ar"))
        assertEquals(WearStringsAr, wearStringsFor("ar-EG"))
        assertEquals(WearStringsZh, wearStringsFor("zh"))
        assertEquals(WearStringsZh, wearStringsFor("zh-CN"))
    }

    @Test
    fun everyShippedTagHasItsOwnRecord() {
        // wearStringsFor falls back to English for an unregistered tag, so a forgotten
        // registry entry shows up here as a duplicated record. Keep this list in sync
        // with wearLanguageRecords when a language is added.
        val records = listOf("en", "es", "fr", "pt", "hi", "ar", "zh").map { wearStringsFor(it) }
        assertEquals(records.size, records.distinct().size, "each tag must register its own record")
        assertTrue(WearStringsEn in records)
    }

    @Test
    fun everyFieldShipsNonBlankInBothLanguages() {
        // Every data-class component is a String field: a missing translation must fail here, not on the wrist.
        fun fields(s: WearStrings): List<String> =
            WearStrings::class.java.declaredMethods
                .filter { it.name.startsWith("component") }
                .map { it.invoke(s) as String }
        assertTrue(fields(WearStringsEn).all { it.isNotBlank() })
        assertTrue(fields(WearStringsEs).all { it.isNotBlank() })
        assertTrue(fields(WearStringsFr).all { it.isNotBlank() })
        assertTrue(fields(WearStringsPt).all { it.isNotBlank() })
        assertTrue(fields(WearStringsHi).all { it.isNotBlank() })
        assertTrue(fields(WearStringsAr).all { it.isNotBlank() })
        assertTrue(fields(WearStringsZh).all { it.isNotBlank() })
        assertEquals(fields(WearStringsEn).size, fields(WearStringsEs).size)
    }
}
