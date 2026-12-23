package com.bloo.bluelink.car

import androidx.car.app.model.Action
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.SeatHeaterVentState
import com.bloo.bluelink.data.TempValue
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.VehicleStatus
import com.bloo.bluelink.ui.strings.StringsEn
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CarDetailScreenTest {
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())

    @Test
    fun showsTheCarsFactsBehindABackAction() {
        val line = CarLine(
            VehicleSnapshot(vin = "V1", name = "My Car", model = "x", isEv = true, percent = 72, locked = true),
            "72% · Locked",
        )
        val template = CarDetailScreen(carContext, line).onGetTemplate() as PaneTemplate
        assertEquals("My Car", template.header?.title?.toString())
        assertEquals(Action.TYPE_BACK, template.header?.startHeaderAction?.type)
        assertEquals(listOf("Battery", "Locked"), template.pane.rows.map { it.title.toString() })
        assertEquals("72%", template.pane.rows.first().texts.joinToString())
    }

    @Test
    fun showsTheCachedClimateReadOnly() {
        val climate = carClimate(
            VehicleStatus(
                airCtrlOn = true,
                airTemp = TempValue(value = "72", unit = 1),
                defrost = true,
                steerWheelHeat = 2,
                seatHeaterVentState = SeatHeaterVentState(flSeatHeatState = 3, frSeatHeatState = 0),
            ),
            StringsEn,
        )
        val line = CarLine(VehicleSnapshot(vin = "V1", name = "My Car", model = "x", isEv = true), "-", climate = climate)
        val rows = (CarDetailScreen(carContext, line).onGetTemplate() as PaneTemplate).pane.rows
        assertEquals(
            listOf("Climate on", "Defrost", "Steering wheel heat", "Driver seat heat"),
            rows.map { it.title.toString() },
        )
        assertEquals("72°F", rows[0].texts.joinToString())
        assertEquals("On", rows[1].texts.joinToString())
        assertEquals("2", rows[2].texts.joinToString())
        assertEquals("3", rows[3].texts.joinToString(), "level 0 seats are not listed")
    }

    @Test
    fun aStatusWithNothingToSayIsNoClimate() {
        assertEquals(null, carClimate(VehicleStatus(seatHeaterVentState = SeatHeaterVentState(flSeatHeatState = 0)), StringsEn))
        assertEquals(null, carClimate(null, StringsEn))
    }

    @Test
    fun theTempKeepsTheUnitsTheCarReported() {
        assertEquals("21°C", carClimate(VehicleStatus(airTemp = TempValue(value = "21", unit = 0)), StringsEn)?.setpoint)
    }
}
