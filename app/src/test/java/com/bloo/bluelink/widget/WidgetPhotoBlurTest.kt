package com.bloo.bluelink.widget

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals

class WidgetPhotoBlurTest {
    /** The previous implementation, kept as the oracle: re-read all 2r+1 neighbours per pixel. */
    private fun reference(px: IntArray, w: Int, h: Int, r: Int, passes: Int): IntArray {
        val out = px.copyOf()
        val tmp = IntArray(px.size)
        repeat(passes) {
            blurLine(out, tmp, w, h, r, horizontal = true)
            blurLine(tmp, out, w, h, r, horizontal = false)
        }
        return out
    }

    private fun blurLine(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val outer = if (horizontal) h else w
        val inner = if (horizontal) w else h
        for (o in 0 until outer) {
            for (i in 0 until inner) {
                var a = 0; var red = 0; var g = 0; var b = 0; var n = 0
                for (k in -r..r) {
                    val j = (i + k).coerceIn(0, inner - 1)
                    val c = if (horizontal) src[o * w + j] else src[j * w + o]
                    a += c ushr 24; red += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                }
                val idx = if (horizontal) o * w + i else i * w + o
                dst[idx] = ((a / n) shl 24) or ((red / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
    }

    @Test
    fun runningSumEqualsThePerPixelWindow() {
        val rnd = Random(5)
        for ((w, h) in listOf(1 to 1, 3 to 2, 17 to 9, 40 to 31)) for (r in 0..4) for (passes in 1..3) {
            val px = IntArray(w * h) { rnd.nextInt() }
            val expected = reference(px, w, h, r, passes)
            val actual = px.copyOf()
            WidgetPhoto.boxBlurPixels(actual, w, h, r, passes)
            assertContentEquals(expected, actual, "w=$w h=$h r=$r passes=$passes")
        }
    }

    @Test
    fun transparentPixelsStayTransparent() {
        val px = IntArray(64 * 8)
        WidgetPhoto.boxBlurPixels(px, 64, 8, 3, 2)
        kotlin.test.assertTrue(px.all { it == 0 })
    }
}
