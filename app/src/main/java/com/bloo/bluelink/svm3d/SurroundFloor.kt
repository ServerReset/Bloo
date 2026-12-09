package com.bloo.bluelink.svm3d

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Step 5 of [SurroundBuilder]: the floor stitched from all four cameras, with the blind spots filled from around them. */
object SurroundFloor {
    private const val L = SvmCalibration.CAR_LENGTH
    private const val W = SvmCalibration.CAR_WIDTH

    const val GROUND_N = 800
    const val GROUND_EXT = 12.0

    /** The floor from all four cameras, each spot taken from whichever camera sees it best. */
    fun stitchFloor(
        frames: List<Fisheye>,
        crops: List<Crop>,
        seenOut: BooleanArray? = null,
        photoOut: IntArray? = null,
        /** Ground grid size; the app always passes the default. Tests pass a small one. */
        n: Int = GROUND_N,
    ): IntArray {
        val res = 2 * GROUND_EXT / n
        val total = n * n
        val camIdx = frames.indices
        // Colour as the three bytes the source actually has (the FloatArrays held exact 0..255 values):
        // all four cameras' colour is 3 bytes a pixel instead of 12. The weight doubles as the "seen"
        // flag: it is written exactly where a camera saw a pixel and is always > 0 there, so a whole
        // BooleanArray per camera disappears too.
        val col = Array(frames.size) { ByteArray(total * 3) }
        val wt = Array(frames.size) { FloatArray(total) }
        // The four cameras are independent -- each writes only its own colour/weight slice -- so the
        // projection pass, the expensive part of the stitch, runs them on all cores. The exposure
        // solve and the blend stay sequential: they read across cameras.
        java.util.stream.IntStream.range(0, frames.size).parallel().forEach { fi ->
            val fe = frames[fi]; val cam = fe.camera
            val mask = fe.mask
            val mine = crops.filter { it.camera === cam }
            val uv = DoubleArray(2); val pix = DoubleArray(2)
            for (r in 0 until n) for (cc in 0 until n) {
                val gx = -GROUND_EXT + (cc + 0.5) * res; val gy = GROUND_EXT - (r + 0.5) * res
                if (abs(gx) < W / 2 + 0.05 && abs(gy) < L / 2 + 0.05) continue
                val dist = hypot(gx - cam.x, gy - cam.y)
                if (dist > 14) continue
                if (!cam.project(gx, gy, 0.0, uv)) continue
                if (uv[0] <= 0 || uv[0] >= fe.width - 1 || uv[1] <= 0 || uv[1] >= fe.height - 1) continue
                if (!mask[uv[1].toInt() * fe.width + uv[0].toInt()]) continue
                // Seen only if the camera's depth along that ray reaches the floor (nothing in the way).
                val dx = gx - cam.x; val dy = gy - cam.y; val dz = -cam.z
                val dl = sqrt(dx * dx + dy * dy + dz * dz)
                val ux = dx / dl; val uy = dy / dl; val uz = dz / dl
                val az = Math.toDegrees(atan2(ux, uy))
                var bestOff = 1e9; var visible = false; var decided = false
                for (c in mine) {
                    if (!c.view.pixelOf(ux, uy, uz, pix)) continue
                    val off = abs(((az - c.view.centerAzimuthDeg + 540) % 360) - 180)
                    if (off >= bestOff) continue
                    bestOff = off; decided = true
                    val k = pix[0].toInt() * c.n + pix[1].toInt()
                    visible = c.valid[k] && c.t[k] > dl * 0.88
                }
                if (!decided || !visible) continue
                val k = r * n + cc
                val p = fe.sample(uv[0], uv[1])
                val o = col[fi]
                o[3 * k] = ((p shr 16) and 0xFF).toByte()
                o[3 * k + 1] = ((p shr 8) and 0xFF).toByte()
                o[3 * k + 2] = (p and 0xFF).toByte()
                wt[fi][k] = exp(-dist / 1.2).toFloat()
            }
        }
        // Exposure: one gain per camera so overlapping floor matches (log-brightness least squares).
        fun luma(fi: Int, k: Int): Double {
            val c = col[fi]
            return ((c[3 * k].toInt() and 0xFF) + (c[3 * k + 1].toInt() and 0xFF) + (c[3 * k + 2].toInt() and 0xFF)) / 3.0
        }
        val rows = ArrayList<DoubleArray>(); val rhs = ArrayList<Double>()
        for (a in camIdx) for (b in camIdx) if (b > a) {
            var la = 0.0; var lb = 0.0; var cnt = 0
            for (k in 0 until total) if (wt[a][k] > 0f && wt[b][k] > 0f) {
                la += ln(luma(a, k) + 5); lb += ln(luma(b, k) + 5); cnt++
            }
            if (cnt < 200) continue
            val row = DoubleArray(frames.size); row[a] = 1.0; row[b] = -1.0
            rows += row; rhs += (lb - la) / cnt
        }
        rows += DoubleArray(frames.size).also { it[0] = 1.0 }; rhs += 0.0
        val g = leastSquares(rows, rhs.toDoubleArray())
        val gain = DoubleArray(frames.size) { exp(g[it]).coerceIn(0.5, 2.5) }

        val outR = FloatArray(total); val outG = FloatArray(total); val outB = FloatArray(total)
        val have = BooleanArray(total)
        for (k in 0 until total) {
            var s = 0.0; var r = 0.0; var gg = 0.0; var b = 0.0
            for (fi in camIdx) if (wt[fi][k] > 0f) {
                val w = wt[fi][k] * gain[fi]
                val c = col[fi]
                r += (c[3 * k].toInt() and 0xFF) * w
                gg += (c[3 * k + 1].toInt() and 0xFF) * w
                b += (c[3 * k + 2].toInt() and 0xFF) * w
                s += wt[fi][k]
            }
            if (s > 1e-4) { outR[k] = (r / s).toFloat(); outG[k] = (gg / s).toFloat(); outB[k] = (b / s).toFloat(); have[k] = true }
        }
        seenOut?.let { have.copyInto(it) }
        photoOut?.let { o ->
            for (k in 0 until total) if (have[k]) {
                o[k] = (outR[k].toInt().coerceIn(0, 255) shl 16) or (outG[k].toInt().coerceIn(0, 255) shl 8) or outB[k].toInt().coerceIn(0, 255)
            }
        }
        // Blind spots: fill smoothly from around them (push-pull), a little darker.
        val fill = pushPullFill(outR, outG, outB, have, n)
        val alpha = blurMask(have, n, 3)
        val out = IntArray(total)
        // Each pixel reads only shared inputs and writes its own slot.
        parallelRows(n) { r ->
            for (cc in 0 until n) {
                val k = r * n + cc
                val a = alpha[k]
                val gx = -GROUND_EXT + (cc + 0.5) * res; val gy = GROUND_EXT - (r + 0.5) * res
                val fade = edgeFade(hypot(gx, gy))
                fun ch(v: Float, f: Float) = ((v * a + f * 0.82f * (1 - a)) * fade).toInt().coerceIn(0, 255)
                out[k] = (ch(outR[k], fill[0][k]) shl 16) or (ch(outG[k], fill[1][k]) shl 8) or ch(outB[k], fill[2][k])
            }
        }
        return out
    }

    /** The floor runs just past where the backdrop dome meets it (so no dark seam shows), then stops. */
    fun edgeFade(r: Double) = ((Backdrop.FLOOR_REACH + 0.3 - r) / 0.15).coerceIn(0.0, 1.0)

    /** Fills the holes in an image by averaging down a pyramid and back up. */
    private fun pushPullFill(r: FloatArray, g: FloatArray, b: FloatArray, have: BooleanArray, n: Int): Array<FloatArray> {
        if (n <= 1) return arrayOf(r.copyOf(), g.copyOf(), b.copyOf())
        val h = (n + 1) / 2
        val r2 = FloatArray(h * h); val g2 = FloatArray(h * h); val b2 = FloatArray(h * h); val have2 = BooleanArray(h * h)
        // Rows are independent: each writes its own row of the smaller image.
        parallelRows(h) { y -> for (x in 0 until h) {
            var s = 0f; var rr = 0f; var gg = 0f; var bb = 0f
            for (dy in 0..1) for (dx in 0..1) {
                val yy = 2 * y + dy; val xx = 2 * x + dx
                if (yy >= n || xx >= n) continue
                val k = yy * n + xx
                if (have[k]) { s++; rr += r[k]; gg += g[k]; bb += b[k] }
            }
            if (s > 0) { val k = y * h + x; r2[k] = rr / s; g2[k] = gg / s; b2[k] = bb / s; have2[k] = true }
        } }
        val any = have2.any { it }
        val coarse = if (!any) arrayOf(r2, g2, b2) else if (have2.all { it }) arrayOf(r2, g2, b2) else pushPullFill(r2, g2, b2, have2, h)
        val out = arrayOf(r.copyOf(), g.copyOf(), b.copyOf())
        // Rows write only their own row of `out`.
        parallelRows(n) { y -> for (x in 0 until n) {
            val k = y * n + x
            if (have[k]) continue
            // Bilinear from the coarser level, so the fill is smooth rather than blocky.
            val fy = (y - 0.5) / 2.0; val fx = (x - 0.5) / 2.0
            val y0 = fy.toInt().coerceIn(0, h - 1); val x0 = fx.toInt().coerceIn(0, h - 1)
            val y1 = min(h - 1, y0 + 1); val x1 = min(h - 1, x0 + 1)
            val wy = (fy - y0).coerceIn(0.0, 1.0).toFloat(); val wx = (fx - x0).coerceIn(0.0, 1.0).toFloat()
            for (ch in 0..2) {
                val c = coarse[ch]
                val top = c[y0 * h + x0] * (1 - wx) + c[y0 * h + x1] * wx
                val bot = c[y1 * h + x0] * (1 - wx) + c[y1 * h + x1] * wx
                out[ch][k] = top * (1 - wy) + bot * wy
            }
        } }
        return out
    }

    private fun blurMask(m: BooleanArray, n: Int, radius: Int): FloatArray {
        var a = FloatArray(m.size) { if (m[it]) 1f else 0f }
        repeat(2) {
            val t = FloatArray(a.size)
            parallelRows(n) { y -> for (x in 0 until n) {
                var s = 0f; var c = 0
                for (d in -radius..radius) { val xx = x + d; if (xx in 0 until n) { s += a[y * n + xx]; c++ } }
                t[y * n + x] = s / c
            } }
            val u = FloatArray(a.size)
            parallelRows(n) { y -> for (x in 0 until n) {
                var s = 0f; var c = 0
                for (d in -radius..radius) { val yy = y + d; if (yy in 0 until n) { s += t[yy * n + x]; c++ } }
                u[y * n + x] = s / c
            } }
            a = u
        }
        // Keep seen spots fully photo; only soften the edge into the fill.
        for (k in a.indices) if (m[k]) a[k] = max(a[k], 0.6f)
        return a
    }
}
