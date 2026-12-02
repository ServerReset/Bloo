package com.bloo.bluelink.svm3d

import kotlin.math.abs

/* The small statistics the surround builder and floor share. */

internal fun percentile(v: DoubleArray, p: Double): Double {
    if (v.isEmpty()) return 0.0
    val s = v.copyOf(); s.sort()
    val pos = (p / 100.0) * (s.size - 1)
    val i = pos.toInt(); val f = pos - i
    return if (i + 1 < s.size) s[i] * (1 - f) + s[i + 1] * f else s[i]
}

internal fun median(v: DoubleArray) = percentile(v, 50.0)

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
