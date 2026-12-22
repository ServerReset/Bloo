package com.bloo.bluelink.data

import androidx.core.app.NotificationCompat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The notification rules the system (and earbuds/Wear) reads: category per channel, tap target per alert. */
class NotificationsCategoryTest {
    @Test
    fun carAlertsStayReminders() {
        assertEquals(NotificationCompat.CATEGORY_REMINDER, channelCategory(Notifications.CHANNEL_ALERTS))
    }

    @Test
    fun eventsAreStatus() {
        assertEquals(NotificationCompat.CATEGORY_STATUS, channelCategory(Notifications.CHANNEL_EVENTS))
    }

    @Test
    fun updatesAreRecommendations() {
        assertEquals(NotificationCompat.CATEGORY_RECOMMENDATION, channelCategory(Notifications.CHANNEL_UPDATES))
    }

    @Test
    fun autolockProblemsAreErrors() {
        assertEquals(NotificationCompat.CATEGORY_ERROR, channelCategory(Notifications.CHANNEL_AUTOLOCK_PROBLEMS))
    }

    @Test
    fun anAlertOpensTheCarItIsAbout() {
        assertEquals("VIN1", alertTargetVin(listOf(Notifications.Action("Lock", "VIN1", "doors"))))
        assertNull(alertTargetVin(emptyList()), "no action: the garage")
    }
}
