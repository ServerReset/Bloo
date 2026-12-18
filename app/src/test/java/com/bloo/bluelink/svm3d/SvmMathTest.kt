package com.bloo.bluelink.svm3d

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class SvmMathTest {
    /** The previous implementation, kept as the oracle: copy, full sort, interpolate. */
    private fun sortedPercentile(v: DoubleArray, p: Double): Double {
        if (v.isEmpty()) return 0.0
        val s = v.copyOf(); s.sort()
        val pos = (p / 100.0) * (s.size - 1)
        val i = pos.toInt(); val f = pos - i
        return if (i + 1 < s.size) s[i] * (1 - f) + s[i + 1] * f else s[i]
    }

    @Test
    fun percentileMatchesAFullSort() {
        val rnd = Random(7)
        repeat(60) { n ->
            val v = DoubleArray(n) { rnd.nextDouble() * 200.0 - 100.0 }
            for (p in listOf(0.0, 5.0, 8.0, 25.0, 50.0, 92.0, 97.0, 99.5, 100.0)) {
                assertEquals(sortedPercentile(v, p), percentile(v, p), 1e-9, "n=$n p=$p")
            }
        }
    }

    @Test
    fun percentileHandlesDuplicatesAndTinyArrays() {
        assertEquals(0.0, percentile(DoubleArray(0), 50.0))
        assertEquals(3.0, percentile(doubleArrayOf(3.0), 50.0))
        val v = doubleArrayOf(5.0, 1.0, 5.0, 5.0, 1.0)
        for (p in listOf(0.0, 10.0, 50.0, 90.0, 100.0)) {
            assertEquals(sortedPercentile(v, p), percentile(v, p), 1e-9, "p=$p")
        }
    }

    @Test
    fun solveNormalMatchesLeastSquaresFromRows() {
        val rnd = Random(3)
        repeat(20) {
            val m = 5
            val rows = List(40) { DoubleArray(m) { rnd.nextDouble() * 2 - 1 } }
            val rhs = DoubleArray(40) { rnd.nextDouble() }

            val ata = Array(m) { DoubleArray(m) }
            val atb = DoubleArray(m)
            for ((r, row) in rows.withIndex()) {
                for (i in 0 until m) {
                    atb[i] += row[i] * rhs[r]
                    for (j in 0 until m) ata[i][j] += row[i] * row[j]
                }
            }

            val expected = leastSquares(rows, rhs)
            val actual = solveNormal(ata, atb)
            for (i in 0 until m) assertEquals(expected[i], actual[i], 1e-9, "coefficient $i")
        }
    }

    @Test
    fun shortestTurnTakesTheShortWayAcrossNorth() {
        assertEquals(15.0, shortestTurn(5.0, 350.0), 1e-9)
        assertEquals(-15.0, shortestTurn(350.0, 5.0), 1e-9)
        assertEquals(0.0, shortestTurn(42.0, 42.0), 1e-9)
        assertEquals(-180.0, shortestTurn(0.0, 180.0), 1e-9)
        // The inlined formula the four call sites used, as the oracle, over a full circle.
        var a = -720.0
        while (a < 720.0) {
            val b = a * 0.37 + 91.0
            assertEquals(((a - b + 540.0) % 360.0) - 180.0, shortestTurn(a, b), 1e-9)
            a += 7.5
        }
    }
}
