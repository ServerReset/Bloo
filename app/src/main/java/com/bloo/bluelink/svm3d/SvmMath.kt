package com.bloo.bluelink.svm3d

import kotlin.math.abs

/* The small statistics the surround builder and floor share. */

internal fun percentile(v: DoubleArray, p: Double): Double {
    if (v.isEmpty()) return 0.0
    val s = v.copyOf()
    val pos = (p / 100.0) * (s.size - 1)
    val i = pos.toInt(); val f = pos - i
    // Quickselect, not a full sort: only the two neighbouring order statistics are needed, and
    // this runs inside per-bin / per-fit loops over thousands of samples.
    select(s, i)
    if (i + 1 < s.size) {
        // Everything from i on is >= s[i] now, so the neighbour statistic lives in s[i + 1..] alone:
        // selecting it there skips repartitioning the settled prefix.
        select(s, i + 1, i + 1)
        return s[i] * (1 - f) + s[i + 1] * f
    }
    return s[i]
}

/** Puts the [k]-th smallest value at [a][k] (all in [lo0]..k <= it, all after >= it). */
private fun select(a: DoubleArray, k: Int, lo0: Int = 0, hi0: Int = a.size - 1) {
    var lo = lo0
    var hi = hi0
    while (lo < hi) {
        val pivot = a[(lo + hi) ushr 1]
        var i = lo
        var j = hi
        while (i <= j) {
            while (a[i] < pivot) i++
            while (a[j] > pivot) j--
            if (i <= j) {
                val t = a[i]; a[i] = a[j]; a[j] = t
                i++; j--
            }
        }
        if (k <= j) hi = j else if (k >= i) lo = i else return
    }
}

internal fun median(v: DoubleArray) = percentile(v, 50.0)

/** The shortest signed turn from [b] to [a] in degrees, in [-180, 180). */
internal fun shortestTurn(a: Double, b: Double): Double = ((a - b + 540) % 360) - 180

/**
 * Runs [block] for every row in [rows] on the common pool. The block must touch only its own row
 * (or write disjoint indices), so the result is the sequential one.
 */
internal fun parallelRows(rows: Int, block: (Int) -> Unit) {
    if (rows <= 0) return
    if (rows == 1) { block(0); return }
    java.util.stream.IntStream.range(0, rows).parallel().forEach { block(it) }
}

/** Least squares by normal equations (small problems only). */
internal fun leastSquares(rows: List<DoubleArray>, rhs: DoubleArray): DoubleArray {
    val m = rows[0].size
    val a = Array(m) { DoubleArray(m) }; val b = DoubleArray(m)
    for ((r, row) in rows.withIndex()) {
        for (i in 0 until m) {
            b[i] += row[i] * rhs[r]
            for (j in 0 until m) a[i][j] += row[i] * row[j]
        }
    }
    return solveNormal(a, b)
}

/**
 * Solves `A x = b` for a small symmetric positive semi-definite [a] (normal equations), with a
 * whisper of ridge and partial pivoting. Lets a caller accumulate A^T A and A^T b itself instead
 * of materialising one row array per sample.
 */
internal fun solveNormal(a: Array<DoubleArray>, b: DoubleArray): DoubleArray {
    val m = b.size
    for (i in 0 until m) a[i][i] += 1e-9
    // Gaussian elimination with partial pivoting.
    for (col in 0 until m) {
        var piv = col
        for (r in col + 1 until m) if (abs(a[r][col]) > abs(a[piv][col])) piv = r
        val tmp = a[col]; a[col] = a[piv]; a[piv] = tmp
        val tb = b[col]; b[col] = b[piv]; b[piv] = tb
        if (abs(a[col][col]) < 1e-12) continue
        for (r in col + 1 until m) {
            val f = a[r][col] / a[col][col]
            for (c in col until m) a[r][c] -= f * a[col][c]
            b[r] -= f * b[col]
        }
    }
    val x = DoubleArray(m)
    for (i in m - 1 downTo 0) {
        var s = b[i]
        for (j in i + 1 until m) s -= a[i][j] * x[j]
        x[i] = if (abs(a[i][i]) < 1e-12) 0.0 else s / a[i][i]
    }
    return x
}
