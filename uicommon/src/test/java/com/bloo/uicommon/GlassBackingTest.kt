package com.bloo.uicommon

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which cards blur: only with a backdrop, no lift and a source. */
class GlassBackingTest {
    @Test
    fun aBackdropMeansBlur() {
        assertTrue(glassUsesBlur(hazePresent = true, floating = false, noBackdrop = false))
    }

    @Test
    fun aLiftedPebbleOrNoBackdropUsesTheSolidFill() {
        assertFalse(glassUsesBlur(hazePresent = true, floating = true, noBackdrop = false))
        assertFalse(glassUsesBlur(hazePresent = true, floating = false, noBackdrop = true))
        assertFalse(glassUsesBlur(hazePresent = false, floating = false, noBackdrop = false))
    }
}
