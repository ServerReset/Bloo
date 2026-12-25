package com.bloo.bluelink

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.Vehicle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Any app can start Bloo's activity and a VIN is no secret, so only shortcuts Bloo made itself may command a car. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ShortcutKeyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val car = Vehicle(
        vin = "KM8KRDAF5PU123456", regId = "r", name = "Car", model = "IONIQ 5", generation = "3", brandIndicator = "H", isEv = true, odometer = "1",
    )

    @Test
    fun `the app's own shortcuts keep their commands`() {
        Shortcuts.refresh(context, listOf(car))
        val commands = ShortcutManagerCompat.getDynamicShortcuts(context).map { Shortcuts.commandIn(context, it.intent) }
        assertTrue(commands.containsAll(listOf("doors", "climate", "open")), "$commands")
    }

    @Test
    fun `another app's intent can only show the car`() {
        for (cmd in listOf("unlock", "doors", "climate", "lock", "locate", "bluelink")) {
            val forged = Intent(Shortcuts.ACTION).putExtra(Shortcuts.EXTRA_VIN, car.vin).putExtra(Shortcuts.EXTRA_CMD, cmd)
            assertEquals("open", Shortcuts.commandIn(context, forged), cmd)
            assertEquals("open", Shortcuts.commandIn(context, forged.putExtra("key", "guess")), cmd)
        }
        assertNull(Shortcuts.commandIn(context, Intent(Shortcuts.ACTION)))
    }
}
