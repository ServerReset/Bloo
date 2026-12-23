package com.bloo.bluelink.data

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The restart gate: after a reboot the vault stays sealed until the user opens the boot again.
 * It is a security property (sign-in-after-restart), so every branch is pinned here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BootGateTest {
    private lateinit var context: Context

    private fun boot(n: Int) =
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, n)

    private fun gatePrefs() = context.getSharedPreferences("bloo_boot_gate", Context.MODE_PRIVATE)

    @Before
    fun reset() {
        context = ApplicationProvider.getApplicationContext()
        gatePrefs().edit().clear().commit()
        boot(10)
    }

    @After
    fun restore() {
        gatePrefs().edit().clear().commit()
    }

    @Test
    fun `the first run has nothing to protect and marks this boot open`() {
        assertFalse(BootGate.isLocked(context))
        assertFalse(BootGate.isLocked(context), "still open in the same boot")
    }

    @Test
    fun `a new boot is locked until it is opened`() {
        BootGate.isLocked(context) // the first run marks this boot open
        boot(11)
        assertTrue(BootGate.isLocked(context), "the reboot sealed the vault")
        BootGate.markOpen(context)
        assertFalse(BootGate.isLocked(context))
        boot(12)
        assertTrue(BootGate.isLocked(context), "and the next reboot seals it again")
    }

    @Test
    fun `turning the gate off never locks`() {
        BootGate.isLocked(context)
        boot(11)
        BootGate.setEnabled(context, false)
        assertFalse(BootGate.isLocked(context))
        assertFalse(BootGate.enabled(context))
    }

    @Test
    fun `turning the gate back on opens the current boot`() {
        BootGate.isLocked(context)
        boot(11)
        BootGate.setEnabled(context, true)
        assertFalse(BootGate.isLocked(context), "enabling mid-session must not lock the running app")
        boot(12)
        assertTrue(BootGate.isLocked(context))
    }

    @Test
    fun `a device that does not report a boot count is never locked`() {
        BootGate.isLocked(context)
        boot(-1)
        assertFalse(BootGate.isLocked(context))
    }
}
