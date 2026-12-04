package com.bloo.bluelink.svm3d

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** The surround scene's walls, swept from the depth-estimated crops (see [SurroundBuilder.assemble]). */
internal object SurroundWalls {
    private const val L = SvmCalibration.CAR_LENGTH
    private const val W = SvmCalibration.CAR_WIDTH

    /** Walls: for each direction from each camera, the nearest thing that stands up, and the next one behind it. */
    fun sweep(crops: List<Crop>, carPixels: Map<Crop, BooleanArray>, vehicles: List<Vehicle>): List<Wall> {
        val walls = ArrayList<Wall>()
        val ray = DoubleArray(3)
        for (camName in SvmCalibration.SECTOR.keys) {
            val mine = crops.filter { it.camera.name == camName }
            if (mine.isEmpty()) continue
            val cam = mine[0].camera
            val azs = ArrayList<Double>(); val rs = ArrayList<Double>(); val zs = ArrayList<Double>(); val cols = ArrayList<Int>()
            for (c in mine) {
                val n = c.n
                val skip = carPixels[c]
                for (k in 0 until n * n step 2) {
                    if (skip != null && skip[k]) continue
                    if (!SurroundBuilder.standing(c, k, ray, 0.12, 10.0, 2.3)) continue
                    val t = c.t[k]
                    val px = cam.x + ray[0] * t; val py = cam.y + ray[1] * t; val pz = cam.z + ray[2] * t
                    if (!SurroundBuilder.inSector(camName, px, py, 12.0)) continue
                    if (abs(px) < W / 2 + 0.45 && abs(py) < L / 2 + 0.35) continue
                    if (SurroundBuilder.inAnyVehicle(vehicles, px, py)) continue
                    val dx = px - cam.x; val dy = py - cam.y
                    azs += Math.toDegrees(atan2(dx, dy)); rs += hypot(dx, dy); zs += pz
                    val o = 3 * k
                    cols += ((c.rgb[o].toInt() and 0xFF) shl 16) or ((c.rgb[o + 1].toInt() and 0xFF) shl 8) or (c.rgb[o + 2].toInt() and 0xFF)
                }
            }
            val nb = 240
            val byBin = Array(nb) { ArrayList<Int>() }
            for (i in azs.indices) byBin[((azs[i] + 180) / 1.5).toInt().coerceIn(0, nb - 1)] += i
            class Item(val x: Double, val y: Double, val h: Double, val near: Double, val color: Int, val a: Double)
            val layers = Array(2) { arrayOfNulls<Item>(nb) }
            for (b in 0 until nb) {
                var beyond = 0.0
                for (layer in 0..1) {
                    val m = byBin[b].filter { rs[it] > beyond }
                    if (m.size < 25 / 2) break
                    val near = percentile(DoubleArray(m.size) { rs[m[it]] }, 8.0)
                    val close = m.filter { rs[it] < near + 0.35 }
                    if (close.size < 15 / 2) break
                    val h = percentile(DoubleArray(close.size) { zs[close[it]] }, 92.0).coerceIn(0.15, 2.2)
                    val a = Math.toRadians(-180 + (b + 0.5) * 1.5)
                    var rr = 0L; var gg = 0L; var bb = 0L
                    for (i in close) { rr += (cols[i] shr 16) and 0xFF; gg += (cols[i] shr 8) and 0xFF; bb += cols[i] and 0xFF }
                    val color = ((rr / close.size).toInt() shl 16) or ((gg / close.size).toInt() shl 8) or (bb / close.size).toInt()
                    layers[layer][b] = Item(cam.x + near * kotlin.math.sin(a), cam.y + near * kotlin.math.cos(a), h, near, color, a)
                    beyond = near + 0.9
                }
            }
            for (layer in layers) {
                val run = ArrayList<Item>()
                fun flush() {
                    if (run.size < 3) { run.clear(); return }
                    val r0 = DoubleArray(run.size) { run[it].near }
                    val k = min(7, run.size / 2 * 2 + 1)
                    val med = DoubleArray(run.size) { i -> median(r0.copyOfRange(max(0, i - k / 2), min(run.size, i + k / 2 + 1))) }
                    val sm = DoubleArray(run.size) { i ->
                        var s = 0.0
                        for (o in -2..2) s += med[(i + o).coerceIn(0, run.size - 1)]
                        s / 5
                    }
                    val h0 = DoubleArray(run.size) { run[it].h }
                    val hs = DoubleArray(run.size) { i ->
                        val v = median(h0.copyOfRange(max(0, i - 4), min(run.size, i + 5)))
                        if (v < 0.5) 0.22 else v
                    }
                    val xs = DoubleArray(run.size) { cam.x + sm[it] * kotlin.math.sin(run[it].a) }
                    val ys = DoubleArray(run.size) { cam.y + sm[it] * kotlin.math.cos(run[it].a) }
                    var rr = 0L; var gg = 0L; var bb = 0L
                    for (it in run) { rr += (it.color shr 16) and 0xFF; gg += (it.color shr 8) and 0xFF; bb += it.color and 0xFF }
                    val color = ((rr / run.size).toInt() shl 16) or ((gg / run.size).toInt() shl 8) or (bb / run.size).toInt()
                    walls += Wall(xs, ys, hs, color)
                    run.clear()
                }
                for (item in layer) {
                    if (item == null) { flush(); continue }
                    if (run.isNotEmpty() && abs(item.near - run.last().near) > 0.3 + 0.1 * item.near) flush()
                    run += item
                }
                flush()
            }
        }
        return walls
    }
}
