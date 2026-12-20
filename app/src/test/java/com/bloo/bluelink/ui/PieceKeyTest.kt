package com.bloo.bluelink.ui

import com.bloo.uicommon.AppIcons
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [pieceKey] / [CarFact.usageKey]: the key a lifted piece is recorded under when picked and
 * looked up again when ranking. They must agree exactly — a pebble is its own piece per
 * section, every other topic is one piece per car with a blank label.
 */
class PieceKeyTest {

    private fun fact(topic: FactTopic, label: String, keywords: String = "battery") = CarFact(
        vin = "V1", topic = topic, car = "Daisy", label = label,
        value = "80%", detail = null, icon = AppIcons.Bolt, keywords = keywords,
    )

    @Test fun pieceKeyFormatIsExact() {
        assertEquals("piece:V1:CHARGE:", pieceKey("V1", FactTopic.CHARGE, ""))
        assertEquals("piece:V1:PEBBLE:Trips", pieceKey("V1", FactTopic.PEBBLE, "Trips"))
    }

    @Test fun usageKeyCarriesTheLabelOnlyForPebbles() {
        assertEquals("piece:V1:PEBBLE:Trips", fact(FactTopic.PEBBLE, "Trips").usageKey())
        assertEquals("piece:V1:CHARGE:", fact(FactTopic.CHARGE, "Battery").usageKey())
        assertEquals("piece:V1:CLIMATE:", fact(FactTopic.CLIMATE, "Climate").usageKey())
    }

    @Test fun theRecordedPillKeyIsTheRankingKey() {
        val facts = listOf(
            fact(FactTopic.CHARGE, "Battery"),
            fact(FactTopic.PEBBLE, "Trips"),
            fact(FactTopic.PEBBLE, "Climate"),
        )
        val pieces = rankPieces(listOf("battery"), facts)
        val byLabel = facts.associateBy { it.usageKey() }
        pieces.forEach { piece ->
            assertEquals(
                pieceKey(piece.vin, piece.topic, piece.label),
                byLabel[pieceKey(piece.vin, piece.topic, piece.label)]?.usageKey(),
                "piece ${piece.topic}/${piece.label} must record under its fact's usage key",
            )
        }
        assertEquals(3, pieces.size)
    }
}
