package com.bloo.bluelink.wear

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The watch's two private label mappings, widened to internal so they can be pinned:
 * [quarterLabel] names a face quarter in the active language (anything past the third slot
 * reads as bottom-right), and [factLabel] words a canonical fact key, passing unknown keys
 * through unchanged.
 */
class WearLabelMappingsTest {

    @Test fun quarterLabelsInBothLanguages() {
        assertEquals("Top left", quarterLabel(0, WearStringsEn))
        assertEquals("Top right", quarterLabel(1, WearStringsEn))
        assertEquals("Bottom left", quarterLabel(2, WearStringsEn))
        assertEquals("Bottom right", quarterLabel(3, WearStringsEn))
        assertEquals("Bottom right", quarterLabel(4, WearStringsEn))
        assertEquals("Bottom right", quarterLabel(-1, WearStringsEn))

        assertEquals("Arriba a la izquierda", quarterLabel(0, WearStringsEs))
        assertEquals("Arriba a la derecha", quarterLabel(1, WearStringsEs))
        assertEquals("Abajo a la izquierda", quarterLabel(2, WearStringsEs))
        assertEquals("Abajo a la derecha", quarterLabel(3, WearStringsEs))
    }

    @Test fun factLabelsInBothLanguages() {
        val en = mapOf(
            "Battery" to "Battery",
            "Range" to "Range",
            "Doors" to "Doors",
            "Climate" to "Climate",
            "Charging" to "Charging",
            "Charge limit" to "Charge limit",
            "Engine" to "Engine",
            "Moving" to "Moving",
            "Odometer" to "Odometer",
            "Plate" to "Plate",
            "Service" to "Service",
        )
        val es = mapOf(
            "Battery" to "Batería",
            "Range" to "Autonomía",
            "Doors" to "Puertas",
            "Climate" to "Clima",
            "Charging" to "Cargando",
            "Charge limit" to "Límite de carga",
            "Engine" to "Motor",
            "Moving" to "Movimiento",
            "Odometer" to "Odómetro",
            "Plate" to "Placa",
            "Service" to "Servicio",
        )
        en.forEach { (key, label) -> assertEquals(label, factLabel(key, WearStringsEn), key) }
        es.forEach { (key, label) -> assertEquals(label, factLabel(key, WearStringsEs), key) }
    }

    @Test fun unknownFactKeysPassThroughUnchanged() {
        assertEquals("Sunroof", factLabel("Sunroof", WearStringsEs))
        assertEquals("", factLabel("", WearStringsEn))
        assertEquals("battery", factLabel("battery", WearStringsEs)) // keys are case-sensitive data
    }
}
