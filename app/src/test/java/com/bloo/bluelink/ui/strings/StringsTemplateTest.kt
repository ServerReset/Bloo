package com.bloo.bluelink.ui.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every template in the phone string records is substituted with literal `replace` calls, so a
 * `%%` in a value renders as two percent signs in the UI (five English templates shipped that
 * way) and a placeholder present in English but missing in Spanish renders as `%1$s` forever.
 * These guards walk every string field of both records and pin both properties.
 */
class StringsTemplateTest {

    private fun placeholders(s: String): List<String> =
        Regex("%\\d+\\\$s").findAll(s).map { it.value }.toList()

    private fun allStrings(record: Any): Map<String, String> {
        val out = mutableMapOf<String, String>()
        fun walk(prefix: String, obj: Any) {
            var cls: Class<*>? = obj.javaClass
            while (cls != null) {
                for (f in cls.declaredFields) {
                    if (java.lang.reflect.Modifier.isStatic(f.modifiers) || f.isSynthetic) continue
                    runCatching { f.isAccessible = true }
                    val v = runCatching { f.get(obj) }.getOrNull() ?: continue
                    when {
                        v is String -> out[prefix + f.name] = v
                        v.javaClass.name.startsWith("com.bloo.bluelink") -> walk("$prefix${f.name}.", v)
                    }
                }
                cls = cls.superclass
            }
        }
        walk("", record)
        return out
    }

    @Test fun noTemplateCarriesADoubledPercent() {
        val offenders = (allStrings(StringsEn) + allStrings(StringsEs) + allStrings(StringsFr) + allStrings(StringsPt) + allStrings(StringsHi) + allStrings(StringsAr) + allStrings(StringsZh))
            .filterValues { it.contains("%%") }
        assertTrue(offenders.isEmpty(), "templates render via replace, so %% would show literally: $offenders")
    }

    @Test fun spanishPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val es = allStrings(StringsEs)
        assertEquals(en.keys, es.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(es.getValue(path)), path)
        }
    }

    @Test fun frenchPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val fr = allStrings(StringsFr)
        assertEquals(en.keys, fr.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(fr.getValue(path)), path)
        }
    }

    @Test fun portuguesePlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val pt = allStrings(StringsPt)
        assertEquals(en.keys, pt.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(pt.getValue(path)), path)
        }
    }

    @Test fun hindiPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val hi = allStrings(StringsHi)
        assertEquals(en.keys, hi.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(hi.getValue(path)), path)
        }
    }

    @Test fun arabicPlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val ar = allStrings(StringsAr)
        assertEquals(en.keys, ar.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(ar.getValue(path)), path)
        }
    }

    @Test fun chinesePlaceholdersMatchEnglishEverywhere() {
        val en = allStrings(StringsEn)
        val zh = allStrings(StringsZh)
        assertEquals(en.keys, zh.keys)
        en.forEach { (path, enValue) ->
            assertEquals(placeholders(enValue), placeholders(zh.getValue(path)), path)
        }
    }

    @Test fun thePercentTemplatesRenderSinglePercents() {
        val en = StringsEn
        assertEquals(
            "Charge limits set (AC 80% / DC 90%)",
            en.chargeLimitsSetTpl.replace("%1\$s", "80").replace("%2\$s", "90"),
        )
        assertEquals(
            "Charging stopped at 80%, short of its 90% limit.",
            en.chargeStoppedShortTpl.replace("%1\$s", "80").replace("%2\$s", "90"),
        )
        assertEquals(
            "The car's 12V battery is at 40%. Start the car or charge it before it goes flat.",
            en.low12vTextTpl.replace("%1\$s", "40"),
        )
        val es = StringsEs
        assertEquals(
            "Límites de carga fijados (CA 80% / CC 90%)",
            es.chargeLimitsSetTpl.replace("%1\$s", "80").replace("%2\$s", "90"),
        )
    }
}
