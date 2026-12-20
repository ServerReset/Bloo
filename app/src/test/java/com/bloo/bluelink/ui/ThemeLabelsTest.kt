package com.bloo.bluelink.ui

import com.bloo.bluelink.data.FontChoice
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The exhaustive label mappings in Theme.kt: every [FontChoice] and every built-in
 * [ColorPalette] named in both shipped languages. The font names are proper nouns and stay
 * literal; everything else comes from the active strings, field for field.
 */
class ThemeLabelsTest {

    @Test fun fontChoiceLabelsInBothLanguages() {
        assertEquals("System default", fontChoiceLabel(FontChoice.SYSTEM, StringsEn))
        assertEquals("Atkinson Hyperlegible", fontChoiceLabel(FontChoice.ATKINSON, StringsEn))
        assertEquals("Google Sans", fontChoiceLabel(FontChoice.GOOGLE_SANS, StringsEn))

        assertEquals("Predeterminado del sistema", fontChoiceLabel(FontChoice.SYSTEM, StringsEs))
        assertEquals("Atkinson Hyperlegible", fontChoiceLabel(FontChoice.ATKINSON, StringsEs))
        assertEquals("Google Sans", fontChoiceLabel(FontChoice.GOOGLE_SANS, StringsEs))
    }

    @Test fun paletteLabelsInBothLanguages() {
        val en = mapOf(
            ColorPalette.BLUE to "Bloo",
            ColorPalette.VIOLET to "Violet",
            ColorPalette.TEAL to "Teal",
            ColorPalette.GREEN to "Forest",
            ColorPalette.AMBER to "Amber",
            ColorPalette.ROSE to "Rose",
        )
        val es = mapOf(
            ColorPalette.BLUE to "Bloo",
            ColorPalette.VIOLET to "Violeta",
            ColorPalette.TEAL to "Verde azulado",
            ColorPalette.GREEN to "Bosque",
            ColorPalette.AMBER to "Ámbar",
            ColorPalette.ROSE to "Rosa",
        )
        // Exhaustive over the enum: a new palette without a label here (and in paletteLabel) fails.
        assertEquals(ColorPalette.entries.toSet(), en.keys)
        en.forEach { (palette, label) -> assertEquals(label, paletteLabel(palette, StringsEn)) }
        es.forEach { (palette, label) -> assertEquals(label, paletteLabel(palette, StringsEs)) }
    }
}
