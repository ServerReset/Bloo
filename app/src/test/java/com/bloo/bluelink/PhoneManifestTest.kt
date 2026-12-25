package com.bloo.bluelink

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.bloo.bluelink.autolock.AutoLockBootReceiver
import com.bloo.bluelink.car.BlooCarAppService
import com.bloo.bluelink.tile.LockTileService
import com.bloo.bluelink.widget.BlooStripWidgetReceiver
import com.bloo.bluelink.widget.BlooWidgetReceiver
import com.bloo.bluelink.work.ScheduledCommandBootReceiver
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The app's system entry points - deep links, shares, widgets, the car host, the tile, the boot
 * receivers - are wired in the manifest, where a rename or a dropped filter breaks them silently.
 * Pins the merged manifest through the same intents the system uses to find them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PhoneManifestTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val pm = context.packageManager

    private fun activities(intent: Intent): Set<String> =
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo.name }.toSet()

    private fun receivers(intent: Intent): Set<String> =
        pm.queryBroadcastReceivers(intent.setPackage(context.packageName), 0).map { it.activityInfo.name }.toSet()

    private val main = MainActivity::class.java.name

    @Test
    fun theDeepLinksOpenTheApp() {
        assertTrue(main in activities(Intent(Intent.ACTION_VIEW, Uri.parse("bloo://car/SAMPLEVIN"))), "the bloo scheme")
        assertTrue(main in activities(Intent(Intent.ACTION_VIEW, Uri.parse("bloo://settings"))), "the settings route")
        assertTrue(
            main in activities(Intent(Intent.ACTION_VIEW, Uri.parse("https://lordreset.duckdns.org/bloo/car/SAMPLEVIN"))),
            "the verified https app link",
        )
    }

    @Test
    fun theSharesAndOpenWithReachTheApp() {
        assertTrue(main in activities(Intent(Intent.ACTION_SEND).setType("image/png")), "a picture sets a car photo")
        assertTrue(main in activities(Intent(Intent.ACTION_SEND).setType("application/json")), "a settings file imports")
        assertTrue(main in activities(Intent(Intent.ACTION_SEND).setType("text/plain")), "a shared Bloo link opens")
        assertTrue(
            main in activities(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://x/backup.json"), "application/json")),
            "Open with Bloo",
        )
    }

    @Test
    fun bothWidgetsAreRegistered() {
        val update = receivers(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE))
        assertTrue(BlooWidgetReceiver::class.java.name in update, "the card widget")
        assertTrue(BlooStripWidgetReceiver::class.java.name in update, "the strip widget")
        // The launcher reads the provider info from this meta-data; without it a widget is unpinnable.
        for (klass in listOf(BlooWidgetReceiver::class.java, BlooStripWidgetReceiver::class.java)) {
            val info = pm.getReceiverInfo(ComponentName(context, klass), PackageManager.GET_META_DATA)
            assertTrue(info.metaData?.containsKey(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER) == true, "${klass.simpleName} has no provider info")
        }
    }

    @Test
    fun theCarHostCanBind() {
        val services = pm.queryIntentServices(Intent("androidx.car.app.CarAppService").setPackage(context.packageName), 0)
        assertTrue(
            services.any { it.serviceInfo.name == BlooCarAppService::class.java.name },
            "Android Auto finds the app through this action",
        )
    }

    @Test
    fun theQuickSettingsTileIsBound() {
        val tile = pm.getServiceInfo(ComponentName(context, LockTileService::class.java), 0)
        assertEquals(Manifest.permission.BIND_QUICK_SETTINGS_TILE, tile.permission)
        assertTrue(
            pm.queryIntentServices(Intent("android.service.quicksettings.action.QS_TILE").setPackage(context.packageName), 0)
                .any { it.serviceInfo.name == LockTileService::class.java.name },
        )
    }

    @Test
    fun arcoreStaysDeclaredOptional() {
        // ARCore arrives transitively and its manifest adds the min_apk_version meta-data; Play
        // refuses the bundle when the matching dependency type is not declared, so this line must
        // survive every dependency change - and stay optional, or phones without ARCore lose the app.
        val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
        assertTrue(
            Regex("com\\.google\\.ar\\.core[\\s\\S]{0,160}?required=\"false\"").containsMatchIn(manifest),
            "the ARCore library is declared, optionally",
        )
        // Play validates this meta-data as the dependency type; without it the upload is refused.
        assertTrue(
            Regex("com\\.google\\.ar\\.core[\\s\\S]{0,160}?value=\"optional\"").containsMatchIn(manifest),
            "ARCore is declared optional for Play",
        )
    }

    @Test
    fun theBootReceiversAreRegistered() {
        val boot = receivers(Intent(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(ScheduledCommandBootReceiver::class.java.name in boot, "scheduled commands must survive a reboot")
        assertTrue(AutoLockBootReceiver::class.java.name in boot, "AutoLock must restart after a reboot")
        // And the package-replace path AutoLock listens for as well.
        assertTrue(AutoLockBootReceiver::class.java.name in receivers(Intent(Intent.ACTION_MY_PACKAGE_REPLACED)))
    }

    /** Libraries bring their own start-up providers; one that loads a 34 MB library and a telemetry client must not come back with an upgrade. */
    @Test
    fun noLibraryStartsItsTelemetryWithTheApp() {
        val providers = pm.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS).providers.orEmpty().map { it.name }
        assertTrue(providers.none { "Telemetry" in it || it.startsWith("ai.onnxruntime") }, "start-up providers: $providers")
    }
}
