package com.bloo.bluelink.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Golden-image check for the offline widget renders: every surface the harnesses draw is compared
 * with a committed reference, so a layout, palette or text change that nobody meant fails a test
 * instead of only changing a PNG in /tmp that nobody looks at.
 *
 * References live in app/src/test/resources/widget-golden (Gradle runs unit tests from the module
 * directory). Regenerate them deliberately with UPDATE_GOLDENS=1 and review the changed PNGs.
 */
object WidgetGolden {
    private val dir = File("src/test/resources/widget-golden")

    /** A pixel whose channels all differ by no more than this is antialiasing jitter, not a change. */
    private const val CHANNEL_TOLERANCE = 12

    /** At most this share of the pixels may differ, for the same reason. */
    private const val MAX_DIFFERENT_FRACTION = 0.002

    fun check(name: String, bitmap: Bitmap) {
        val file = File(dir, "$name.png")
        if (System.getenv("UPDATE_GOLDENS") == "1") {
            dir.mkdirs()
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        val expected = assertNotNull(
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null,
            "No golden for $name - run the tests with UPDATE_GOLDENS=1 and review the PNGs",
        )
        assertEquals(expected.width, bitmap.width, "the width of $name changed")
        assertEquals(expected.height, bitmap.height, "the height of $name changed")

        var different = 0
        val expectedRow = IntArray(bitmap.width)
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            expected.getPixels(expectedRow, 0, bitmap.width, 0, y, bitmap.width, 1)
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in 0 until bitmap.width) {
                if (channelDiff(expectedRow[x], row[x]) > CHANNEL_TOLERANCE) different++
            }
        }
        val allowed = (bitmap.width * bitmap.height * MAX_DIFFERENT_FRACTION).toInt()
        if (different > allowed) {
            val actual = File("/tmp/widget_golden_actual_$name.png")
            actual.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            assertTrue(
                false,
                "$name changed: $different pixels differ (up to $allowed allowed). " +
                    "Actual: ${actual.absolutePath}, golden: ${file.absolutePath}",
            )
        }
    }

    private fun channelDiff(a: Int, b: Int): Int {
        var d = abs((a ushr 24 and 0xFF) - (b ushr 24 and 0xFF))
        d = maxOf(d, abs((a ushr 16 and 0xFF) - (b ushr 16 and 0xFF)))
        d = maxOf(d, abs((a ushr 8 and 0xFF) - (b ushr 8 and 0xFF)))
        return maxOf(d, abs((a and 0xFF) - (b and 0xFF)))
    }
}
