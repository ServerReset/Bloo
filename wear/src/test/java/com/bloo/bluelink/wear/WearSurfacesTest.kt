package com.bloo.bluelink.wear

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

/** Counts the update requests the tiles and complications get. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WearSurfacesTest {
    @Test
    fun requestsOnlyWhenWhatIsShownChanges() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val requests = AtomicInteger()
        WearSurfaces.request = { requests.incrementAndGet() }
        val store = SnapshotStore(context)
        val now = System.currentTimeMillis()
        val car = VehicleSnapshot(vin = "V1", name = "Car", model = "M", isEv = true, percent = 50, locked = true, fetchedAt = now - 60_000L)
        suspend fun save(next: VehicleSnapshot) {
            store.saveVehiclesNewerStatusWins(listOf(next))
            WearSurfaces.flush(context)
        }

        save(car)
        assertEquals(1, requests.get())
        // A newer reading that shows the same thing asks for nothing.
        save(car.copy(fetchedAt = now))
        assertEquals(1, requests.get())
        save(car.copy(locked = false, fetchedAt = now + 1))
        assertEquals(2, requests.get())

        // Many asks at once are one request.
        store.saveVehiclesNewerStatusWins(listOf(car.copy(percent = 51, fetchedAt = now + 2)))
        repeat(5) { WearSurfaces.refresh(context) }
        Thread.sleep(WearSurfaces.COALESCE_MS * 4)
        assertEquals(3, requests.get())

        // The surfaces marked an old reading stale by themselves: a fresh one with the same figures still redraws.
        context.getSharedPreferences("bloo_watch_surfaces", Context.MODE_PRIVATE).edit()
            .putLong("readAt0", now - 3_600_000L).commit()
        WearSurfaces.flush(context)
        assertEquals(4, requests.get())
    }
}
