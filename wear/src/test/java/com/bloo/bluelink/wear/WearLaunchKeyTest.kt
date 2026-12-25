package com.bloo.bluelink.wear

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.wear.protolayout.ActionBuilders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Any app on the watch can start Bloo, so only the launches Bloo prepared itself may bring an action (unlock, climate) with them. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WearLaunchKeyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `a complication's and a tile's action carry the key`() {
        val tap = shadowOf(context.complicationTap(1, "lock")).savedIntent
        assertEquals("lock", tap.getStringExtra(WearMainActivity.EXTRA_ACTION))
        assertTrue(WearLaunchKey.isOn(context, tap))
        val extras = (context.tileLaunch("lock") as ActionBuilders.LaunchAction).androidActivity!!.keyToExtraMapping
        assertEquals(WearLaunchKey.of(context), (extras[WearLaunchKey.EXTRA] as ActionBuilders.AndroidStringExtra).value)
    }

    @Test
    fun `another app's launch does not`() {
        val forged = Intent().putExtra(WearMainActivity.EXTRA_ACTION, "lock")
        assertFalse(WearLaunchKey.isOn(context, forged))
        assertFalse(WearLaunchKey.isOn(context, forged.putExtra(WearLaunchKey.EXTRA, "guess")))
    }
}
