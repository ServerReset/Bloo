package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Tests for [isPluggedIn] and [isPluggedOrCharging].
 *
 * `isPluggedOrCharging` replaced three inline copies of
 * `ev?.isPluggedIn == true || ev?.batteryCharge == true` in Screens.kt (CoverActionBar,
 * ChargePebble, the charge status row). All three agreed at the time they were unified, so
 * these tests exist to pin the behaviour they agreed ON -- the point of extracting a
 * predicate is worthless if the extraction itself changed one of the answers.
 *
 * The `charging while batteryPlugin says 0` case is the one that matters and the reason the
 * OR is not redundant: it must report true, because "can I stop this charge" has to be
 * answerable in a state cars really do report.
 */
class EvStatusPredicatesTest {

    private fun ev(plugin: Int? = null, charging: Boolean? = null) =
        EvStatus(batteryCharge = charging, batteryPlugin = plugin)

    @Test
    fun `batteryPlugin encodes plugged state, absent means unplugged`() {
        assertFalse(ev(plugin = 0).isPluggedIn, "0 is the API's explicit 'unplugged'")
        assertTrue(ev(plugin = 1).isPluggedIn, "1 = DC fast")
        assertTrue(ev(plugin = 2).isPluggedIn, "2 = portable/AC")
        assertFalse(ev(plugin = null).isPluggedIn, "a missing plug value is treated as unplugged")
    }

    @Test
    fun `plugged or charging is true whenever a charger is connected`() {
        assertTrue(ev(plugin = 1).isPluggedOrCharging)
        assertTrue(ev(plugin = 2).isPluggedOrCharging)
        assertTrue(ev(plugin = 2, charging = false).isPluggedOrCharging,
            "connected but not drawing power is still plugged in")
    }

    @Test
    fun `charging with no plug value reported is still plugged or charging`() {
        // The whole reason the OR exists. Cars report an active charge while batteryPlugin
        // still reads 0 or null -- a plug field that has not caught up, or a session it does
        // not describe. Answering false here would disable the stop-charge control during a
        // charge that is demonstrably happening.
        assertTrue(ev(plugin = 0, charging = true).isPluggedOrCharging)
        assertTrue(ev(plugin = null, charging = true).isPluggedOrCharging)
    }

    @Test
    fun `neither plugged nor charging is false`() {
        assertFalse(ev().isPluggedOrCharging, "nothing reported at all")
        assertFalse(ev(plugin = 0, charging = false).isPluggedOrCharging)
        assertFalse(ev(plugin = 0).isPluggedOrCharging)
    }

    // ---- Charge-limit targets (targetForCurrentPlug / displayChargeLimit) ----

    private fun evWithLimits(plugin: Int?, vararg targets: TargetSOC) = EvStatus(
        batteryPlugin = plugin,
        reservChargeInfos = ReservChargeInfos(targets.toList()),
    )

    @Test
    fun `the current plug's own limit is the target`() {
        val both = listOf(TargetSOC(plugType = 0, targetSOClevel = 80), TargetSOC(plugType = 1, targetSOClevel = 90))
        assertEquals(80, evWithLimits(1, *both.toTypedArray()).targetForCurrentPlug()) // DC fast -> plugType 0
        assertEquals(90, evWithLimits(2, *both.toTypedArray()).targetForCurrentPlug()) // AC -> plugType 1
    }

    @Test
    fun `unplugged or unknown plug has no current target`() {
        val ac = TargetSOC(plugType = 1, targetSOClevel = 90)
        assertNull(evWithLimits(0, ac).targetForCurrentPlug())
        assertNull(evWithLimits(null, ac).targetForCurrentPlug())
        assertNull(evWithLimits(3, ac).targetForCurrentPlug()) // PLUG_TYPE_UNKNOWN
        assertNull(evWithLimits(1, ac).targetForCurrentPlug()) // DC plugged, but no DC entry reported
    }

    @Test
    fun `display limit falls back to AC, which every car has`() {
        val ac = TargetSOC(plugType = 1, targetSOClevel = 90)
        val dc = TargetSOC(plugType = 0, targetSOClevel = 80)
        // Unplugged: still show the AC target the car will use next time.
        assertEquals(90, evWithLimits(0, ac).displayChargeLimit())
        // DC plugged but only AC reported: the AC target, not blank.
        assertEquals(90, evWithLimits(1, ac).displayChargeLimit())
        // Both reported: the connected plug's own target wins.
        assertEquals(80, evWithLimits(1, dc, ac).displayChargeLimit())
        assertEquals(90, evWithLimits(2, dc, ac).displayChargeLimit())
        // Nothing reported at all.
        assertNull(evWithLimits(2).displayChargeLimit())
        assertNull(EvStatus(batteryPlugin = 2).displayChargeLimit())
    }

    @Test
    fun `charge limit lookup finds its entry whatever the list order`() {
        val infos = ReservChargeInfos(
            listOf(TargetSOC(plugType = 1, targetSOClevel = 90), TargetSOC(plugType = 0, targetSOClevel = 80)),
        )
        assertEquals(80, infos.level(0))
        assertEquals(90, infos.level(1))
        assertNull(infos.level(2))
    }

    @Test
    fun `null EvStatus answers false rather than throwing`() {
        // Nullable receiver on purpose: a non-EV car, or an EV whose status has not been
        // fetched yet, has no EvStatus at all. Every call site used to spell this out with
        // its own `?.` plus `== true`, which is exactly the boilerplate that lets one copy
        // drift from the others.
        val none: EvStatus? = null
        assertFalse(none.isPluggedOrCharging)
    }
}
