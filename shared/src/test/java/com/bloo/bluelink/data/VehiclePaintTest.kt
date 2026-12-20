package com.bloo.bluelink.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reading a car's paint colour and trim off whatever an account lists, under whatever the brand calls them. */
class VehiclePaintTest {
    private fun paint(json: String) = paintOf(Json.parseToJsonElement(json).jsonObject)

    @Test fun readsAFlatColourAndTrim() {
        val p = paint("""{"modelName":"IONIQ 5","exteriorColor":"Atlas White","trim":"Preferred"}""")
        assertEquals("Atlas White", p.colour)
        assertEquals("Preferred", p.trim)
    }

    @Test fun readsOneLevelDownAsEuropeNestsIt() {
        val p = paint("""{"vehicleName":"EV6","detailInfo":{"outColor":"Runway Red","inColor":"Black"}}""")
        assertEquals("Runway Red", p.colour)
    }

    @Test fun aReadableNameBeatsACode() {
        val p = paint("""{"colorCode":"SWP","colorName":"Snow White Pearl"}""")
        assertEquals("Snow White Pearl", p.colour)
    }

    @Test fun aCodeIsKeptWhenThereIsNoName() {
        assertEquals("SWP", paint("""{"colorCode":"SWP"}""").colour)
    }

    @Test fun anInteriorColourIsNotThePaint() {
        assertNull(paint("""{"interiorColor":"Black","inColor":"Grey"}""").colour)
    }

    @Test fun hyundaiUsListsAGenericColourAndNoModelNameOnlyHints() {
        val p = paint("""{"nickName":"Daisy","color":"BLUE","interiorColor":"BLACK","sapColorCode":"U4G","hmaModel":"IONIQ 5","series":"SEL","modelCode":"NE","trim":"SEL","modelYear":"2023"}""")
        assertEquals("BLUE", p.colour)
        assertEquals("SEL", p.trim)
        assertEquals("IONIQ 5", p.model)
    }

    @Test fun aModelNameBeatsTheOtherHints() {
        assertEquals("IONIQ 6", paint("""{"modelName":"IONIQ 6","hmaModel":"X","series":"Y"}""").model)
    }

    @Test fun aBareYearGetsTheHintAsItsModelAndAFullNameIsLeftAlone() {
        assertEquals("2023 IONIQ 5", modelWithName("2023", "IONIQ 5"))
        assertEquals("2023 IONIQ 5", modelWithName("2023 IONIQ 5", "SEL"))
        assertEquals("2023", modelWithName("2023", null))
    }

    @Test fun aPlatformCodeBecomesTheModelsName() {
        assertEquals("2025 IONIQ 5", modelWithName("2025", "NE1"))
        assertEquals("2024 IONIQ 6", modelWithName("2024", "CE1"))
        assertEquals("2025 EV9", modelWithName("2025", "MV"))
        assertEquals("2025 KONA", modelWithName("2025", "KONA"))
    }

    @Test fun theSpecificPaintCodeIsKeptBesideTheGenericColour() {
        val p = paint("""{"color":"BLUE","sapColorCode":"U4G"}""")
        assertEquals("BLUE", p.colour)
        assertEquals("U4G", p.colourCode)
    }

    @Test fun blankOrNonTextFieldsAreIgnored() {
        val p = paint("""{"exteriorColor":"  ","color":12,"trim":null}""")
        assertNull(p.colour)
        assertNull(p.trim)
    }

    // ---- accountCar: is this account-list entry a car, and which one? ----

    @Test fun aCarEntryYieldsItsObjectAndVehicleId() {
        val entry = Json.parseToJsonElement("""{"vehicleId":"abc123","nickName":"Daisy"}""")
        val (car, id) = accountCar(entry)!!
        assertEquals("abc123", id)
        assertEquals("Daisy", car["nickName"]?.jsonPrimitive?.content)
    }

    @Test fun anythingWithoutAVehicleIdIsNotACar() {
        assertNull(accountCar(Json.parseToJsonElement("[1,2]")))
        assertNull(accountCar(Json.parseToJsonElement("\"a string\"")))
        assertNull(accountCar(Json.parseToJsonElement("{}")))
        assertNull(accountCar(Json.parseToJsonElement("""{"vehicleName":"EV6"}""")))
        // The literal "null" string some services send reads as absent (see JsonReaders.str).
        assertNull(accountCar(Json.parseToJsonElement("""{"vehicleId":"null"}""")))
    }

    @Test fun aNumericVehicleIdReadsAsItsText() {
        val (_, id) = accountCar(Json.parseToJsonElement("""{"vehicleId":12345}"""))!!
        assertEquals("12345", id)
    }
}
