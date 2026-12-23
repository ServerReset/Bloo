package com.bloo.bluelink.widget

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.MainActivity
import com.bloo.bluelink.Shortcuts
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The widget's one tap: the app on that car's card, and the garage when the widget has no car.
 * Verified live on the launcher too - the delivered START was MainActivity with `bloo://garage`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetTapTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `a car's widget opens that car`() {
        val intent = openCarIntent(context, "VIN123")
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(Shortcuts.ACTION, intent.action)
        assertEquals("bloo://car/VIN123", intent.dataString)
        assertEquals("VIN123", intent.getStringExtra(Shortcuts.EXTRA_VIN))
        assertEquals("open", intent.getStringExtra(Shortcuts.EXTRA_CMD))
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0, "a tap from the widget has no task of its own")
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0, "a tap never stacks a second copy of the app")
    }

    @Test
    fun `a widget with no car opens the garage`() {
        val intent = openCarIntent(context, null)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals("bloo://garage", intent.dataString)
        assertNull(intent.action, "no car, so no car command")
        assertNull(intent.getStringExtra(Shortcuts.EXTRA_VIN))
    }
}
