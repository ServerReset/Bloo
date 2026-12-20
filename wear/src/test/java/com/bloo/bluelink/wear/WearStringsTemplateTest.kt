package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The wear twin of the phone template guard: every wear template is substituted with literal
 * `replace` calls, so a `%%` renders as two percent signs and a placeholder missing in Spanish
 * renders as `%1$s` forever. Both records are walked field by field.
 */
class WearStringsTemplateTest {

    private fun placeholders(s: String): List<String> =
        Regex("%\\d+\\\$s").findAll(s).map { it.value }.toList()

    private fun allStrings(record: WearStrings): Map<String, String> =
        record.javaClass.declaredFields.mapNotNull { f ->
            f.isAccessible = true
            (f.get(record) as? String)?.let { f.name to it }
        }.toMap()

    @Test fun noTemplateCarriesADoubledPercent() {
        val offenders = (allStrings(WearStringsEn) + allStrings(WearStringsEs) + allStrings(WearStringsFr) + allStrings(WearStringsPt) + allStrings(WearStringsHi) + allStrings(WearStringsAr) + allStrings(WearStringsZh))
            .filterValues { it.contains("%%") }
        assertTrue(offenders.isEmpty(), "templates render via replace, so %% would show literally: $offenders")
    }

    @Test fun spanishPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val es = allStrings(WearStringsEs)
        assertEquals(en.keys, es.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(es.getValue(field)), field)
        }
    }

    @Test fun frenchPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val fr = allStrings(WearStringsFr)
        assertEquals(en.keys, fr.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(fr.getValue(field)), field)
        }
    }

    @Test fun portuguesePlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val pt = allStrings(WearStringsPt)
        assertEquals(en.keys, pt.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(pt.getValue(field)), field)
        }
    }

    @Test fun hindiPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val hi = allStrings(WearStringsHi)
        assertEquals(en.keys, hi.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(hi.getValue(field)), field)
        }
    }

    @Test fun arabicPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val ar = allStrings(WearStringsAr)
        assertEquals(en.keys, ar.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(ar.getValue(field)), field)
        }
    }

    @Test fun chinesePlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(WearStringsEn)
        val zh = allStrings(WearStringsZh)
        assertEquals(en.keys, zh.keys)
        en.forEach { (field, enValue) ->
            assertEquals(placeholders(enValue), placeholders(zh.getValue(field)), field)
        }
    }

    @Test fun thePercentTemplatesRenderSinglePercents() {
        assertEquals("Battery at 80%", WearStringsEn.batteryAtTpl.replace("%1\$s", "80"))
        assertEquals("80% left", WearStringsEn.percentLeftTpl.replace("%1\$s", "80"))
        assertEquals("Batería al 80%", WearStringsEs.batteryAtTpl.replace("%1\$s", "80"))
        assertEquals("Queda 80%", WearStringsEs.percentLeftTpl.replace("%1\$s", "80"))
    }
}
