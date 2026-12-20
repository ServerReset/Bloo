package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CarCommandIds
import com.bloo.bluelink.ui.strings.StringsEn
import com.bloo.bluelink.ui.strings.StringsEs
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [aiCommandLabel]: the sentence fragment the AI confirm card speaks ("Lock Daisy", "Start
 * charging Daisy"), in the active language's words.
 */
class AiCommandLabelTest {

    @Test fun everyNamedCommandReadsAsAFragment() {
        assertEquals("Lock", aiCommandLabel(CarCommandIds.LOCK, StringsEn))
        assertEquals("Unlock", aiCommandLabel(CarCommandIds.UNLOCK, StringsEn))
        assertEquals("Start charging", aiCommandLabel(CarCommandIds.CHARGE_ON, StringsEn))
        assertEquals("Stop charging", aiCommandLabel(CarCommandIds.CHARGE_OFF, StringsEn))
        assertEquals("Flash the headlights", aiCommandLabel(CarCommandIds.LIGHTS, StringsEn))
        assertEquals("Sound horn", aiCommandLabel(CarCommandIds.HORN, StringsEn))
        assertEquals("Start climate", aiCommandLabel(CarCommandIds.CLIMATE_ON, StringsEn))
        assertEquals("Stop climate", aiCommandLabel(CarCommandIds.CLIMATE_OFF, StringsEn))
    }

    @Test fun fragmentsFollowTheActiveLanguage() {
        assertEquals("Bloquear", aiCommandLabel(CarCommandIds.LOCK, StringsEs))
        assertEquals("Destellar los faros", aiCommandLabel(CarCommandIds.LIGHTS, StringsEs))
        assertEquals("Iniciar climatización", aiCommandLabel(CarCommandIds.CLIMATE_ON, StringsEs))
    }

    @Test fun anythingElseRuns() {
        assertEquals("Run", aiCommandLabel(CarCommandIds.DEFROST, StringsEn))
        assertEquals("Run", aiCommandLabel(CarCommandIds.LOCATE, StringsEn))
        assertEquals("Run", aiCommandLabel("charge_limit", StringsEn))
        assertEquals("Run", aiCommandLabel("", StringsEn))
    }
}
