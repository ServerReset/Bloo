package com.bloo.bluelink.wear

import com.bloo.bluelink.data.CommandFailure
import com.bloo.bluelink.data.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The wear display mappings in WearStrings.kt: the face's big value, its state line, the
 * command-failure sentences by kind, and the chooser group headings — each in both languages,
 * since a watch follows its system locale with no in-app setting to rescue a wrong word.
 */
class WearStringsDisplayTest {

    private fun snap(
        percent: Int? = null,
        locked: Boolean? = null,
        charging: Boolean? = null,
        engineOn: Boolean? = null,
        climateOn: Boolean? = null,
    ) = VehicleSnapshot(
        vin = "V1", name = "Car", model = "IONIQ 5", isEv = true,
        percent = percent, locked = locked, charging = charging,
        engineOn = engineOn, climateOn = climateOn,
    )

    @Test fun bigValuePrefersPercentThenLockThenDash() {
        assertEquals("80%", snap(percent = 80, locked = false).localizedBigValue(WearStringsEn))
        assertEquals("Locked", snap(locked = true).localizedBigValue(WearStringsEn))
        assertEquals("Unlocked", snap(locked = false).localizedBigValue(WearStringsEn))
        assertEquals("-", snap().localizedBigValue(WearStringsEn))
        assertEquals("Bloqueado", snap(locked = true).localizedBigValue(WearStringsEs))
        assertEquals("Desbloqueado", snap(locked = false).localizedBigValue(WearStringsEs))
        assertEquals("-", snap().localizedBigValue(WearStringsEs))
    }

    @Test fun stateLineJoinsChargingOrEngineLockAndClimate() {
        // Charging is the news: it takes the first slot even over a running engine.
        assertEquals(
            "Charging · Locked · Climate on",
            snap(charging = true, engineOn = true, locked = true, climateOn = true).localizedCarStateLine(WearStringsEn),
        )
        assertEquals(
            "Running · Unlocked",
            snap(charging = false, engineOn = true, locked = false).localizedCarStateLine(WearStringsEn),
        )
        assertEquals(
            "Parked",
            snap(engineOn = false).localizedCarStateLine(WearStringsEn),
        )
        assertEquals("", snap().localizedCarStateLine(WearStringsEn))
        assertEquals(
            "Cargando · Bloqueado · Activar clima",
            snap(charging = true, locked = true, climateOn = true).localizedCarStateLine(WearStringsEs),
        )
        assertEquals(
            "Estacionado · Desbloqueado",
            snap(engineOn = false, locked = false).localizedCarStateLine(WearStringsEs),
        )
    }

    @Test fun commandFailuresMapByKindInBothLanguages() {
        CommandFailure.entries.forEach { kind ->
            assertEquals(kind.sentence, wearCommandFailureText(kind.sentence, WearStringsEn), kind.name)
        }
        assertEquals("Ya se está enviando eso", wearCommandFailureText(CommandFailure.ALREADY_SENDING.sentence, WearStringsEs))
        assertEquals(
            "Sin respuesta del vehículo. Puede que lo haya hecho; actualiza para comprobarlo.",
            wearCommandFailureText(CommandFailure.NO_ANSWER.sentence, WearStringsEs),
        )
        assertEquals("Vehículo no encontrado", wearCommandFailureText(CommandFailure.CAR_NOT_FOUND.sentence, WearStringsEs))
        assertEquals("Acción desconocida", wearCommandFailureText(CommandFailure.UNKNOWN_ACTION.sentence, WearStringsEs))
        assertEquals("No se pudo actualizar", wearCommandFailureText(CommandFailure.COULDNT_REFRESH.sentence, WearStringsEs))
        // Unknown messages pass through unchanged, null stays null.
        assertEquals("some other error", wearCommandFailureText("some other error", WearStringsEs))
        assertNull(wearCommandFailureText(null, WearStringsEs))
    }

    @Test fun faceGroupTitlesInBothLanguages() {
        val en = mapOf(
            FaceGroup.Doors to "Doors",
            FaceGroup.Climate to "Climate",
            FaceGroup.Charging to "Charging",
            FaceGroup.LightsAndHorn to "Lights and horn",
            FaceGroup.Car to "Car",
        )
        val es = mapOf(
            FaceGroup.Doors to "Puertas",
            FaceGroup.Climate to "Clima",
            FaceGroup.Charging to "Carga",
            FaceGroup.LightsAndHorn to "Luces y bocina",
            FaceGroup.Car to "Vehículo",
        )
        assertEquals(FaceGroup.entries.toSet(), en.keys)
        en.forEach { (group, label) -> assertEquals(label, faceGroupTitle(group, WearStringsEn), group.name) }
        es.forEach { (group, label) -> assertEquals(label, faceGroupTitle(group, WearStringsEs), group.name) }
    }
}
