package com.bloo.bluelink.car

import android.os.Looper
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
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
 * FLAG_SECURE (no screenshots) and its template host is unstable, so the actual PaneTemplate
 * is checked here instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GarageCarScreenTest {
    private val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())

    private fun template(screen: GarageCarScreen): PaneTemplate {
        shadowOf(Looper.getMainLooper()).idle()
        return screen.onGetTemplate() as PaneTemplate
    }

    @Test
    fun rendersTheGarageRowsAsACarTemplate() {
        val screen = GarageCarScreen(carContext, flowOf(listOf(CarLine("My Car", "72% · 214 mi · Locked"))))
        val template = template(screen)
        assertEquals("Bloo", template.header?.title?.toString())
        val rows = template.pane.rows
        assertEquals(1, rows.size)
        assertEquals("My Car", rows[0].title.toString())
        assertEquals("72% · 214 mi · Locked", rows[0].texts.joinToString())
    }

    @Test
    fun anEmptyGarageExplainsItself() {
        val rows = template(GarageCarScreen(carContext, flowOf(emptyList()))).pane.rows
        assertEquals("No cars yet", rows[0].title.toString())
        assertEquals("Sign in to Bloo on your phone first.", rows[0].texts.joinToString())
    }

    @Test
    fun theTemplateFollowsTheStoredGarageLive() {
        val lines = MutableStateFlow(listOf(CarLine("My Car", "72%")))
        val screen = GarageCarScreen(carContext, lines)
        assertEquals("My Car", template(screen).pane.rows[0].title.toString())
        // A write from the phone process re-emits the flow: the car display updates itself.
        lines.value = listOf(CarLine("Weekend Car", "45% · Charging"))
        assertEquals("Weekend Car", template(screen).pane.rows[0].title.toString())
    }
}
