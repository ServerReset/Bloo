package com.bloo.bluelink.svm3d

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

class FisheyeErodeTest {
    /** The previous implementation, kept as the oracle: re-read all 2r+1 neighbours per pixel. */
    private fun reference(m: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
        val tmp = BooleanArray(m.size)
        for (y in 0 until h) for (x in 0 until w) {
            var ok = true
            for (k in -r..r) { val xx = x + k; if (xx < 0 || xx >= w || !m[y * w + xx]) { ok = false; break } }
            tmp[y * w + x] = ok
        }
        val out = BooleanArray(m.size)
        for (y in 0 until h) for (x in 0 until w) {
            var ok = true
            for (k in -r..r) { val yy = y + k; if (yy < 0 || yy >= h || !tmp[yy * w + x]) { ok = false; break } }
            out[y * w + x] = ok
        }
        return out
    }

    @Test
    fun matchesTheSquareNeighbourhoodDefinition() {
        val rnd = Random(11)
        for (w in intArrayOf(1, 2, 3, 7, 16, 31)) for (h in intArrayOf(1, 3, 8, 17)) for (r in 0..4) {
            repeat(5) {
                val m = BooleanArray(w * h) { rnd.nextBoolean() }
                assertContentEquals(reference(m, w, h, r), Fisheye.erode(m, w, h, r), "w=$w h=$h r=$r")
            }
        }
    }

    @Test
    fun aSolidMaskSurvivesOnlyAwayFromTheBorder() {
        val w = 12; val h = 9; val r = 2
        val out = Fisheye.erode(BooleanArray(w * h) { true }, w, h, r)
        for (y in 0 until h) for (x in 0 until w) {
            val expected = x in r until w - r && y in r until h - r
            kotlin.test.assertEquals(expected, out[y * w + x], "x=$x y=$y")
        }
    }

    @Test
    fun radiusZeroIsACopy() {
        val m = booleanArrayOf(true, false, true, true)
        val out = Fisheye.erode(m, 2, 2, 0)
        assertContentEquals(m, out)
        kotlin.test.assertTrue(m !== out)
    }
}
