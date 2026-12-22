package com.bloo.bluelink.car

import android.os.Looper
import androidx.car.app.model.PaneTemplate
import androidx.car.app.testing.TestCarContext
import androidx.test.core.app.ApplicationProvider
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
    @Test
    fun rendersTheGarageRowsAsACarTemplate() {
        val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
        val screen = GarageCarScreen(carContext) {
            listOf(CarLine("My Car", "72% · 214 mi · Locked"))
        }
        // The loader is a coroutine on the car's main looper; run it before reading the template.
        shadowOf(Looper.getMainLooper()).idle()

        val template = screen.onGetTemplate() as PaneTemplate
        assertEquals("Bloo", template.header?.title?.toString())
        val rows = template.pane.rows
        assertEquals(1, rows.size)
        assertEquals("My Car", rows[0].title.toString())
        assertEquals("72% · 214 mi · Locked", rows[0].texts.joinToString())
        // The car host has no live link: the screen offers a refresh of the phone's snapshot.
        assertEquals("Refresh", template.header?.endHeaderActions?.single()?.title?.toString())
    }

    @Test
    fun anEmptyGarageExplainsItself() {
        val carContext = TestCarContext.createCarContext(ApplicationProvider.getApplicationContext())
        val screen = GarageCarScreen(carContext) { emptyList() }
        shadowOf(Looper.getMainLooper()).idle()

        val rows = (screen.onGetTemplate() as PaneTemplate).pane.rows
        assertEquals("No cars yet", rows[0].title.toString())
        assertEquals("Sign in to Bloo on your phone first.", rows[0].texts.joinToString())
    }
}
