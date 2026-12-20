package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotificationChannelsTest {
    @Test fun sameLabel_keepsChannel() {
        assertFalse(channelLabelsDiffer("Car alerts", "desc", "Car alerts", "desc"))
    }

    @Test fun renamedChannel_isRefreshed() {
        // The language-change case: the channel was created in English, the app now speaks Spanish.
        assertTrue(channelLabelsDiffer("Car alerts", "desc", "Alertas del vehículo", "desc"))
    }

    @Test fun redescribedChannel_isRefreshed() {
        assertTrue(channelLabelsDiffer("Car alerts", "old", "Car alerts", "new"))
    }

    @Test fun missingLabel_isRefreshed() {
        assertTrue(channelLabelsDiffer(null, null, "Car alerts", "desc"))
    }
}
