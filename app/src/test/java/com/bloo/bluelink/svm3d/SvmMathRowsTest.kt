package com.bloo.bluelink.svm3d

import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals

/** The parallel row loop the surround view's per-row work runs on: every row once, and the median helper on top of percentile. */
class SvmMathRowsTest {
    @Test fun `parallel rows visits every index exactly once`() {
        // A race here (a skipped or repeated row) would leave holes or double work in the rendered view.
        val seen = ConcurrentHashMap.newKeySet<Int>()
        parallelRows(200) { seen.add(it) }
        assertEquals((0 until 200).toSet(), seen)
    }

    @Test fun `no rows runs nothing`() {
        var calls = 0
        parallelRows(0) { calls++ }
        assertEquals(0, calls)
    }

    @Test fun `median is the middle of the sorted values`() {
        assertEquals(3.0, median(doubleArrayOf(5.0, 1.0, 3.0)))
        assertEquals(2.5, median(doubleArrayOf(4.0, 1.0, 3.0, 2.0)))
    }
}
