package com.bloo.bluelink

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.ui.DebugSampleGarage
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.setImageUrl
import androidx.core.graphics.createBitmap

/**
 * DEBUG-ONLY switch for the sample garage (lives in the debug source set, so it is absent from a
 * release APK). See [DebugSampleGarage] for why the state has to be fabricated rather than signed
 * into.
 *
 * Target the component explicitly (`-n`) - a bare `-a` broadcast is implicit and does NOT reach a
 * manifest receiver in a backgrounded app on modern Android:
 *
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd garage
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd full
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd lock
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd off
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd light
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd dark
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd showmap   (scroll to the Location card, now)
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd openmap   (the running app, now)
 *   adb shell am broadcast -n com.bloo.bluelink/.DebugFixturesReceiver --es cmd fullscreen   (the running app, now)
 *
 * The flags are persisted, so the effect lands on the next cold start rather than needing the app
 * to already be running.
 */
class DebugFixturesReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val cmd = intent.getStringExtra("cmd") ?: "garage"
        when (cmd) {
            // Seed (or clear) a real generated hero photo on both sample cars, for photo-vs-gradient fill A/Bs.
            "herophoto", "herophotooff" -> {
                val appCtx = context.applicationContext
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    runCatching {
                        val store = com.bloo.bluelink.data.SettingsStore(appCtx)
                        val vins = listOf(DebugSampleGarage.SAMPLE_VIN, "SAMPLEVIN00000002")
                        if (cmd == "herophoto") {
                            val f = java.io.File(appCtx.cacheDir, "bench-hero.jpg")
                            if (!f.exists()) {
                                val bmp = androidx.core.graphics.createBitmap(1920, 1080)
                                val canvas = android.graphics.Canvas(bmp)
                                val grad = android.graphics.LinearGradient(0f, 0f, 1920f, 1080f, android.graphics.Color.rgb(30, 80, 200), android.graphics.Color.rgb(200, 90, 40), android.graphics.Shader.TileMode.CLAMP)
                                canvas.drawRect(0f, 0f, 1920f, 1080f, android.graphics.Paint().apply { shader = grad })
                                val rnd = kotlin.random.Random(42)
                                val p2 = android.graphics.Paint().apply { alpha = 120 }
                                repeat(400) {
                                    p2.color = android.graphics.Color.rgb(rnd.nextInt(256), rnd.nextInt(256), rnd.nextInt(256))
                                    canvas.drawCircle(rnd.nextFloat() * 1920, rnd.nextFloat() * 1080, 4f + rnd.nextFloat() * 40, p2)
                                }
                                f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
                                bmp.recycle()
                            }
                            vins.forEach { store.setImageUrl(it, f.absolutePath) }
                        } else {
                            vins.forEach { store.setImageUrl(it, "") }
                        }
                        AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                    }
                }
                return
            }
            "garage" -> DebugSampleGarage.set(context, garage = true, lock = false, full = false)
            // Two cars on the map, for checking the app's own look and motion (never a store capture: it has locations).
            "full" -> DebugSampleGarage.set(context, garage = true, lock = false, full = true)
            "lock" -> DebugSampleGarage.set(context, garage = true, lock = true)
            "unlock" -> DebugSampleGarage.set(context, garage = true, lock = false)
            "off" -> DebugSampleGarage.set(context, garage = false, lock = false)
            // Display mode for the captures. The system night mode does not move this app, so the
            // theme has to be written through its own store.
            "light" -> DebugSampleGarage.setTheme(context, "light")
            "dark" -> DebugSampleGarage.setTheme(context, "dark")
            // The real-account test (.github/realtest.sh): the details come in as extras, from CI secrets, and are never logged.
            "testlogin", "testreauth" -> {
                // Base64, so a password's quotes, spaces or dollar signs survive the shell that adb runs the broadcast through.
                fun extra(name: String) = intent.getStringExtra(name)?.let {
                    String(android.util.Base64.decode(it, android.util.Base64.DEFAULT), Charsets.UTF_8).trim()
                }.orEmpty()
                val user = extra("user64")
                val password = extra("password64")
                val pin = extra("pin64")
                val brand = runCatching { com.bloo.bluelink.data.Brand.valueOf(intent.getStringExtra("brand") ?: "HYUNDAI") }
                    .getOrDefault(com.bloo.bluelink.data.Brand.HYUNDAI)
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(
                    if (cmd == "testlogin") com.bloo.bluelink.ui.DebugAccountCommand.Login(user, password, pin, brand)
                    else com.bloo.bluelink.ui.DebugAccountCommand.Reauth(user, password, pin, brand),
                )
                return
            }
            "testapplock" -> {
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(com.bloo.bluelink.ui.DebugAccountCommand.AppLockOn)
                return
            }
            "testonboarded" -> {
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(com.bloo.bluelink.ui.DebugAccountCommand.FinishOnboarding)
                return
            }
            "testautolockon", "testautolockoff" -> {
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(com.bloo.bluelink.ui.DebugAccountCommand.AutoLock(cmd == "testautolockon"))
                return
            }
            // The seat sliders in every state on one screen, before cooling is added and after (DebugSeatPreview).
            "seats", "seatscool", "noseats" -> {
                com.bloo.bluelink.ui.DebugSeatPreviewState.cooling = cmd == "seatscool"
                com.bloo.bluelink.ui.DebugSeatPreviewState.shown = cmd != "noseats"
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            "offerupdate" -> {
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(com.bloo.bluelink.ui.DebugAccountCommand.OfferUpdate)
                return
            }
            "testlockcar" -> {
                com.bloo.bluelink.ui.DebugAccountTest.commands.tryEmit(com.bloo.bluelink.ui.DebugAccountCommand.LockCar)
                return
            }
            "fullscreen" -> {
                DebugSampleGarage.fullScreenRequests.tryEmit(Unit)
                AppLog.log("DebugFixturesReceiver: cmd=fullscreen")
                return
            }
            "noshadow", "allon" -> {
                com.bloo.uicommon.PerfOverrides.noShadows = cmd == "noshadow"
                com.bloo.uicommon.PerfOverrides.noBlur = false
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            // The per-item reveal cascade, on or off, for A/B captures.
            "nocascade", "cascade" -> {
                com.bloo.uicommon.PerfOverrides.noCascade = cmd == "nocascade"
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            // Pebbles composed the moment a car page arrives (the rest fill in after), for A/B captures.
            "eager0", "eager1", "eager3", "eagerall" -> {
                com.bloo.uicommon.PerfOverrides.eagerPebbles = when (cmd) { "eagerall" -> 99; "eager0" -> 0; "eager1" -> 1; else -> 3 }
                AppLog.log("DebugFixturesReceiver: cmd=")
                return
            }
            // Neighbour pages kept composed beside the current one (0 = composed on arrival), for A/B captures.
            "beyond0", "beyond1" -> {
                com.bloo.uicommon.PerfOverrides.pagerBeyond = if (cmd == "beyond1") 1 else 0
                AppLog.log("DebugFixturesReceiver: cmd=")
                return
            }
            // The garage page-turn pull-back, on or off, for A/B captures.
            "noturnfx", "turnfx" -> {
                com.bloo.uicommon.PerfOverrides.pageTurnFx = cmd == "turnfx"
                AppLog.log("DebugFixturesReceiver: cmd=")
                return
            }
            // One extra full-screen blur pass, on or off: measures what a single backdrop blur costs per frame.
            "extrablur", "noextrablur" -> {
                com.bloo.uicommon.PerfOverrides.extraFullBlur = cmd == "extrablur"
                AppLog.log("DebugFixturesReceiver: cmd=")
                return
            }
            // The per-card offscreen layer, on or off, for A/B captures.
            "nolayers", "layers" -> {
                com.bloo.uicommon.PerfOverrides.noCardLayers = cmd == "nolayers"
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            // The frame governor's verdict, forced: what a phone that cannot keep 60 Hz shows (see AdaptiveFrameRate).
            "struggle", "nostruggle" -> {
                com.bloo.bluelink.data.DeviceStatus.setStruggling(cmd == "struggle")
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            // Every costly kind of drawing off at once: the floor the others are measured against.
            "nofx" -> {
                com.bloo.uicommon.PerfOverrides.noShadows = true
                com.bloo.uicommon.PerfOverrides.noBlur = true
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            "noblur", "blur" -> {
                com.bloo.uicommon.PerfOverrides.noBlur = cmd == "noblur"
                AppLog.log("DebugFixturesReceiver: cmd=$cmd")
                return
            }
            "perfon" -> {
                // The frame monitor's window reports (PerfMonitor), for the perf job: advanced logging, on until the app is reinstalled.
                com.bloo.bluelink.data.DiagSettings.setLevel(context, com.bloo.bluelink.data.LogLevel.ADVANCED)
                com.bloo.bluelink.perf.PerfMonitor.setAdvanced(true)
                AppLog.log("DebugFixturesReceiver: cmd=perfon")
                return
            }
            "showmap" -> {
                com.bloo.bluelink.ui.DebugSampleGarage.showMapRequests.tryEmit(Unit)
                AppLog.log("DebugFixturesReceiver: cmd=showmap")
                return
            }
            "openmap" -> {
                DebugSampleGarage.openMapRequests.tryEmit(Unit)
                AppLog.log("DebugFixturesReceiver: cmd=openmap")
                return
            }
            else -> {
                AppLog.log("DebugFixturesReceiver: unknown cmd '$cmd'")
                return
            }
        }
        AppLog.log("DebugFixturesReceiver: cmd=$cmd -> sample garage=${DebugSampleGarage.enabled(context)} lock=${DebugSampleGarage.locked(context)}")
    }
}
