package com.bloo.bluelink.wear

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.wear.WearBootReceiver
import com.bloo.bluelink.wear.BlooChargeComplicationService
import com.bloo.bluelink.wear.BlooClimateComplicationService
import com.bloo.bluelink.wear.BlooClimateTileService
import com.bloo.bluelink.wear.BlooComplicationService
import com.bloo.bluelink.wear.BlooLockComplicationService
import com.bloo.bluelink.wear.BlooRangeComplicationService
import com.bloo.bluelink.wear.BlooTileService
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The watch's system entry points are wired in the manifest: a rename or a dropped filter silently
 * unregisters a tile or a complication, and nothing in the code would notice. Pins the merged
 * manifest through the same intents the wear system uses to find them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WearManifestTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val pm = context.packageManager

    private val tilePermission = "com.google.android.wearable.permission.BIND_TILE_PROVIDER"
    private val complicationPermission = "com.google.android.wearable.permission.BIND_COMPLICATION_PROVIDER"

    @Test
    fun bothTilesAreBound() {
        val tiles = pm.queryIntentServices(
            Intent("androidx.wear.tiles.action.BIND_TILE_PROVIDER").setPackage(context.packageName),
            PackageManager.GET_META_DATA,
        )
        assertEquals(
            setOf(BlooTileService::class.java.name, BlooClimateTileService::class.java.name),
            tiles.map { it.serviceInfo.name }.toSet(),
        )
        tiles.forEach { assertEquals(tilePermission, it.serviceInfo.permission, "${it.serviceInfo.name} must be system-bound") }
    }

    @Test
    fun everyComplicationIsBound() {
        val services = pm.queryIntentServices(
            Intent("android.support.wearable.complications.ACTION_COMPLICATION_UPDATE_REQUEST").setPackage(context.packageName),
            PackageManager.GET_META_DATA,
        )
        assertEquals(
            setOf(
                BlooComplicationService::class.java.name,
                BlooLockComplicationService::class.java.name,
                BlooChargeComplicationService::class.java.name,
                BlooRangeComplicationService::class.java.name,
                BlooClimateComplicationService::class.java.name,
            ),
            services.map { it.serviceInfo.name }.toSet(),
        )
        services.forEach {
            assertEquals(complicationPermission, it.serviceInfo.permission, "${it.serviceInfo.name} must be system-bound")
        }
    }

    @Test
    fun theBootReceiverIsRegistered() {
        val receivers = pm.queryBroadcastReceivers(Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.packageName), 0)
        assertTrue(
            receivers.any { it.activityInfo.name == WearBootReceiver::class.java.name },
            "the watch must hear about a reboot",
        )
    }
}
