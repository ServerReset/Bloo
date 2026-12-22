package com.bloo.bluelink.car

import androidx.car.app.model.Action
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.VehicleSnapshot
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
}
