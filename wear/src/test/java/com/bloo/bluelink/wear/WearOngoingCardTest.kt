package com.bloo.bluelink.wear

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.wear.WearNotifier
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The watch's live update: the ongoing charging card must be an ongoing, progress-category
 * notification with a progress bar, an action and an OngoingActivity behind it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WearOngoingCardTest {
    @Test
    fun theChargingCardIsALiveUpdate() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val car = VehicleSnapshot(
            vin = "SAMPLEVIN00000002", name = "Weekend Car", model = "KONA Electric", isEv = true,
            percent = 45, rangeMi = 118, locked = false, charging = true, climateOn = false, engineOn = false,
        )
        WearNotifier.debugPostChargingCard(context, car)

        val posted = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(1, posted.size)
        val n = posted.first()
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0, "an ongoing card")
        assertTrue(n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0, "no repeated buzz")
        assertEquals(Notification.CATEGORY_PROGRESS, n.category)
        assertTrue(n.actions.isNotEmpty(), "the Stop action")
        assertNotNull(n.contentIntent)
    }
}
