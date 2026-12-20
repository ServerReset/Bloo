package com.bloo.bluelink.ui

import com.bloo.bluelink.data.DEFAULT_SECTIONS
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [sectionLabel]: every pebble section id the app knows ([DEFAULT_SECTIONS]) named in both
 * shipped languages, plus the capitalize-first fallback for a section id nobody mapped.
 * Sections are canonical data; the names people see come from here.
 */
class SectionLabelTest {

    @Test fun everyDefaultSectionIsNamedInEnglish() {
        val expected = mapOf(
            "summary" to "Hero card",
            "update" to "Update",
            "controls" to "Controls",
            "charge" to "Charge",
            "climate" to "Climate",
            "ai" to "AI summary",
            "info" to "Car info",
            "location" to "Location",
            "trips" to "Trips",
            "diagnostics" to "Diagnostics",
        )
        assertEquals(DEFAULT_SECTIONS.toSet(), expected.keys, "the maps must cover every default section")
        expected.forEach { (section, label) -> assertEquals(label, sectionLabel(section, StringsEn), section) }
    }

    @Test fun everyDefaultSectionIsNamedInSpanish() {
        val expected = mapOf(
            "summary" to "Tarjeta principal",
            "update" to "Actualizar",
            "controls" to "Controles",
            "charge" to "Carga",
            "climate" to "Climatización",
            "ai" to "Resumen IA",
            "info" to "Info. del vehículo",
            "location" to "Ubicación",
            "trips" to "Viajes",
            "diagnostics" to "Diagnósticos",
        )
        expected.forEach { (section, label) -> assertEquals(label, sectionLabel(section, StringsEs), section) }
    }

    @Test fun theDefaultStringsAreEnglishAndUnknownSectionsCapitalize() {
        assertEquals("Charge", sectionLabel("charge"))
        assertEquals("Weather", sectionLabel("weather", StringsEn))
        assertEquals("Weather", sectionLabel("weather", StringsEs))
        assertEquals("", sectionLabel("", StringsEn))
        assertEquals("90s", sectionLabel("90s", StringsEn))
    }
}
