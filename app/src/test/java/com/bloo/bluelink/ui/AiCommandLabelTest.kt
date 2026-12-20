package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CarCommandIds
import com.bloo.bluelink.data.CarLabels
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * [aiCommandLabel]: the sentence fragment the AI confirm card speaks ("Lock Daisy", "Start
 * charging Daisy"). Canonical English ids in, canonical English fragments out, with the neutral
 * "Run on" for any command the card does not name specifically.
 */
class AiCommandLabelTest {

    @Test fun everyNamedCommandReadsAsAFragment() {
        assertEquals("Lock", aiCommandLabel(CarCommandIds.LOCK))
        assertEquals("Unlock", aiCommandLabel(CarCommandIds.UNLOCK))
        assertEquals(CarLabels.START_CHARGING, aiCommandLabel(CarCommandIds.CHARGE_ON))
        assertEquals(CarLabels.STOP_CHARGING, aiCommandLabel(CarCommandIds.CHARGE_OFF))
        assertEquals("Flash the lights on", aiCommandLabel(CarCommandIds.LIGHTS))
        assertEquals("Sound the horn on", aiCommandLabel(CarCommandIds.HORN))
        assertEquals("Start climate on", aiCommandLabel(CarCommandIds.CLIMATE_ON))
        assertEquals("Stop climate on", aiCommandLabel(CarCommandIds.CLIMATE_OFF))
    }

    @Test fun anythingElseRunsOn() {
        assertEquals("Run on", aiCommandLabel(CarCommandIds.DEFROST))
        assertEquals("Run on", aiCommandLabel(CarCommandIds.LOCATE))
        assertEquals("Run on", aiCommandLabel("charge_limit"))
        assertEquals("Run on", aiCommandLabel(""))
    }
}
