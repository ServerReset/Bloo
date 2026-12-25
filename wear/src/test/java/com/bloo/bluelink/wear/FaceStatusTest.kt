package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.WatchCommandResult
import com.bloo.bluelink.wear.WearStringsEn
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The hub's moment line on the watch: sending, the result, or an old reading's warning. */
class FaceStatusTest {
    private fun car(fetchedAt: Long = System.currentTimeMillis()) =
        VehicleSnapshot(vin = "V", name = "Car", model = "M", isEv = true, fetchedAt = fetchedAt)

    private fun result(ok: Boolean, vin: String = "V") = WatchCommandResult(requestId = "r", vin = vin, action = "lock", ok = ok)

    @Test fun `sending is only this car's pending command`() {
        assertEquals(FaceStatus("Sending…"), faceStatusOf(setOf("V:lock"), null, car(), false, WearStringsEn))
        assertNull(faceStatusOf(setOf("OTHER:lock"), null, car(), false, WearStringsEn), "another car's command is not ours to show")
    }

    @Test fun `a result shows briefly, a failure as an error`() {
        assertEquals(FaceStatus("Done"), faceStatusOf(emptySet(), result(ok = true), car(), false, WearStringsEn))
        assertEquals(FaceStatus("Didn't go through", error = true), faceStatusOf(emptySet(), result(ok = false), car(), false, WearStringsEn))
    }

    @Test fun `an old reading warns, and a result wins over it`() {
        val old = car(fetchedAt = System.currentTimeMillis() - 2 * 3_600_000L)
        assertEquals(FaceStatus("Updated 2 hr ago", error = true), faceStatusOf(emptySet(), null, old, true, WearStringsEn))
        assertEquals(FaceStatus("Done"), faceStatusOf(emptySet(), result(ok = true), old, true, WearStringsEn))
    }

    @Test fun `a fresh car with nothing to say is quiet`() {
        assertNull(faceStatusOf(emptySet(), null, car(), false, WearStringsEn))
    }
}
