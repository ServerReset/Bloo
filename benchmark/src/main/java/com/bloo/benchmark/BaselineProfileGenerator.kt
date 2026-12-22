package com.bloo.benchmark

import android.content.ComponentName
import android.content.Intent
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The journeys the baseline profile is measured from: cold start, the garage with the sample
 * fixtures, and swiping between cars (preloaded neighbours and their pebble fills).
 *
 * Launches go through `am start -W` rather than startActivityAndWait: the macrobenchmark frame
 * check cannot confirm this app's launch completion (lastFrameNs=null), while -W waits for the
 * activity to be drawn and returns. The profile variant installs under its own application id
 * (com.bloo.bluelink.profile) so it can sit beside an already-installed Bloo.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val pkg = "com.bloo.bluelink.profile"
    private val launch = "am start -W -n $pkg/com.bloo.bluelink.MainActivity"

    @Test
    fun generate() {
        // includeInStartupProfile: the startup profile is what cold launch reads before the first
        // frame; without it the measured profile was ~16k hot rules and only a handful of startup ones.
        rule.collect(packageName = pkg, includeInStartupProfile = true) {
            pressHome()
            device.executeShellCommand(launch)
            device.wait(Until.hasObject(By.pkg(pkg)), 15_000)
            device.waitForIdle()

            // The sample garage, so the journeys cover real pebbles rather than the login screen.
            InstrumentationRegistry.getInstrumentation().context.sendBroadcast(
                Intent()
                    .setComponent(ComponentName(pkg, "com.bloo.bluelink.DebugFixturesReceiver"))
                    .putExtra("cmd", "full"),
            )
            device.waitForIdle()
            device.executeShellCommand("am force-stop $pkg")
            device.executeShellCommand(launch)
            device.wait(Until.hasObject(By.text("My Car")), 20_000)
            device.waitForIdle()

            // Car-to-car swipes: the pager, the preloaded neighbour pages and their pebble fills.
            repeat(3) {
                device.swipe(900, 1200, 200, 1200, 10)
                device.waitForIdle()
            }
            repeat(3) {
                device.swipe(200, 1200, 900, 1200, 10)
                device.waitForIdle()
            }
        }
    }
}
