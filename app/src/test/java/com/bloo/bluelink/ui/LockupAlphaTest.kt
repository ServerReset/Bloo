package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LockupAlphaTest {
    private val inset = 100f
    private val size = 200f

    @Test
    fun nothingIsDrawnWhileTheBandIsUnderTheStatusBar() {
        assertEquals(0f, lockupAlpha(bandTopPx = -50f, topInsetPx = inset, bandSizePx = size, pullFraction = 1f))
        assertEquals(0f, lockupAlpha(bandTopPx = inset, topInsetPx = inset, bandSizePx = size, pullFraction = 1f))
    }

    @Test
    fun fullyClearBandFollowsThePull() {
        val clear = inset + size
        assertEquals(0f, lockupAlpha(clear, inset, size, 0f))
        assertEquals(0.8f, lockupAlpha(clear, inset, size, 0.5f), 0.001f)
        assertEquals(1f, lockupAlpha(clear, inset, size, 1f))
    }

    @Test
    fun clearanceRampsMonotonically() {
        val a = lockupAlpha(inset + size / 4f, inset, size, 1f)
        val b = lockupAlpha(inset + size / 2f, inset, size, 1f)
        assertTrue(a in 0f..1f && b > a && b < 1f, "quarter=$a half=$b")
    }
}
