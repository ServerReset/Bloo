package com.bloo.bluelink.car

import android.os.Looper
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.VehicleSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/**
 * Renders the car surface's template on the JVM: the automotive emulator's display is
 * FLAG_SECURE (no screenshots) and its template host is unstable, so the actual template is
 * checked here instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GarageCarScreenTest {
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())

    private fun line(name: String, detail: String) =
        CarLine(VehicleSnapshot(vin = "VIN-$name", name = name, model = "x", isEv = true), detail)

    private fun template(screen: GarageCarScreen): ListTemplate {
        shadowOf(Looper.getMainLooper()).idle()
        return screen.onGetTemplate() as ListTemplate
    }

    private fun rows(template: ListTemplate): List<Row> = template.singleList?.items.orEmpty().map { it as Row }

    @Test
    fun rendersTheGarageRowsAsACarTemplate() {
        val row = rows(template(GarageCarScreen(carContext, flowOf(listOf(line("My Car", "72% · 214 mi · Locked")))))).single()
        assertEquals("My Car", row.title.toString())
        assertEquals("72% · 214 mi · Locked", row.texts.joinToString())
    }

    @Test
    fun anEmptyGarageExplainsItself() {
        val row = rows(template(GarageCarScreen(carContext, flowOf(emptyList())))).single()
        assertEquals("No cars yet", row.title.toString())
    }

    @Test
    fun theTemplateFollowsTheStoredGarageLive() {
        val lines = MutableStateFlow(listOf(line("My Car", "72%")))
        val screen = GarageCarScreen(carContext, lines)
        assertEquals("My Car", rows(template(screen)).single().title.toString())
        // A write from the phone process re-emits the flow: the car display updates itself.
        lines.value = listOf(line("Weekend Car", "45% · Charging"))
        assertEquals("Weekend Car", rows(template(screen)).single().title.toString())
    }
}
