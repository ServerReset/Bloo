package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The snapshot's driving flag, the out-of-process twin of the app's isDriving. */
class SnapshotFlagsTest {
    private val snapshot = VehicleSnapshot(vin = "V1", name = "Car", model = "m", isEv = true)

    @Test fun `driving means a positive speed, and an unknown speed is not driving`() {
        assertTrue(snapshot.copy(speedMph = 35.0).isDriving)
        assertFalse(snapshot.copy(speedMph = 0.0).isDriving)
        assertFalse(snapshot.copy(speedMph = null).isDriving)
    }
}
