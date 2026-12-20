package com.bloo.bluelink.ui.strings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LanguagePickerOptionsTest {
    @Test
    fun optionsCoverEveryLanguageInEnumOrder() {
        val options = languageOptions(StringsEn)
        assertEquals(Language.entries.map { it.prefValue }, options.map { it.key })
        assertEquals("System", options.first().label)
        assertEquals(
            listOf("English", "Español", "Français", "Português", "हिन्दी", "العربية", "中文"),
            options.drop(1).map { it.label },
        )
    }

    @Test
    fun onlyTheSystemLabelFollowsTheActiveStrings() {
        val es = languageOptions(StringsEs)
        assertEquals(StringsEs.languageSystem, es.first().label)
        assertEquals(languageOptions(StringsEn).drop(1).map { it.label }, es.drop(1).map { it.label })
        assertTrue(es.map { it.label }.distinct().size == es.size)
    }
}
