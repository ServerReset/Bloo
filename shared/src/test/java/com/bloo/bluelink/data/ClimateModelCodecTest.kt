package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The climate model travels as a string between the phone and the watch (and through storage), so
 * the encode/decode pair must round-trip and must never let a bad value break the plan.
 */
class ClimateModelCodecTest {
    @Test fun `a model at hundredths round-trips exactly`() {
        val m = ClimateModel(heat = 0.5, cool = -0.25, hold = 1.0, seen = 3)
        assertEquals(m, decodeClimateModel(encodeClimateModel(m)))
    }

    @Test fun `a fresh model round-trips`() {
        assertEquals(ClimateModel(), decodeClimateModel(encodeClimateModel(ClimateModel())))
    }

    @Test fun `values are quantized to hundredths`() {
        val decoded = decodeClimateModel(encodeClimateModel(ClimateModel(heat = 0.1234, cool = -0.5678)))
        assertEquals(0.12, decoded.heat, 1e-9)
        assertEquals(-0.57, decoded.cool, 1e-9)
    }

    @Test fun `spaces around the numbers are tolerated`() {
        val m = decodeClimateModel(" 1 , 2 , 3 , 4 ")
        assertEquals(ClimateModel(0.01, 0.02, 0.03, 4), m)
    }

    @Test fun `anything unreadable is a fresh model`() {
        assertEquals(ClimateModel(), decodeClimateModel(""))
        assertEquals(ClimateModel(), decodeClimateModel("1,2,3"))
        assertEquals(ClimateModel(), decodeClimateModel("1,2,3,4,5"))
        assertEquals(ClimateModel(), decodeClimateModel("1,x,3,4"))
        assertEquals(ClimateModel(), decodeClimateModel("a,b,c,d"))
    }
}
