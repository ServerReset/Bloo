package com.bloo.bluelink.svm3d

import kotlin.math.abs
import kotlin.math.max

/** One fisheye frame, as 0xRRGGBB pixels. */
class Fisheye(val camera: SvmCamera, val width: Int, val height: Int, val rgb: IntArray) {
    /**
     * The lens's usable area: everything but the flat border around the picture (found by flooding
     * in from the edges over pixels of the border's colour, so dark things inside the picture stay
     * usable), shrunk past the coloured fringe at the lens's edge. The border is black at night but
     * mid-grey by day, so its colour is read from the frame's outer edge.
     */
    val mask: BooleanArray by lazy {
        val edge = ArrayList<Int>()
        for (x in 0 until width) { edge += rgb[x]; edge += rgb[(height - 1) * width + x] }
        for (y in 0 until height) { edge += rgb[y * width]; edge += rgb[y * width + width - 1] }
        // Primitive IntArray + sort, not map{}.sorted(): the old form boxed every edge pixel for each channel.
        fun med(s: Int): Int {
            val values = IntArray(edge.size) { (edge[it] shr s) and 0xFF }
            values.sort()
            return values[values.size / 2]
        }
        val br = med(16); val bg = med(8); val bb = med(0)
        fun like(p: Int, tol: Int) = abs(((p shr 16) and 0xFF) - br) <= tol && abs(((p shr 8) and 0xFF) - bg) <= tol && abs((p and 0xFF) - bb) <= tol
        // Only if most of the edge really is a flat border (the picture itself touches the edge in places).
        val flat = edge.count { like(it, 8) } > edge.size * 0.55
        val dark = BooleanArray(width * height) { i ->
            val p = rgb[i]
            maxChannel(p) <= 14 || (flat && like(p, 10))
        }
        val border = BooleanArray(width * height)
        val queue = IntArray(width * height); var head = 0; var tail = 0
        fun push(i: Int) { if (dark[i] && !border[i]) { border[i] = true; queue[tail++] = i } }
        for (x in 0 until width) { push(x); push((height - 1) * width + x) }
        for (y in 0 until height) { push(y * width); push(y * width + width - 1) }
        while (head < tail) {
            val i = queue[head++]; val x = i % width; val y = i / width
            if (x > 0) push(i - 1); if (x < width - 1) push(i + 1)
            if (y > 0) push(i - width); if (y < height - 1) push(i + width)
        }
        erode(BooleanArray(width * height) { !border[it] }, width, height, 8)
    }

    fun sample(u: Double, v: Double): Int {
        val x0 = u.toInt().coerceIn(0, width - 2); val y0 = v.toInt().coerceIn(0, height - 2)
        val fx = (u - x0).coerceIn(0.0, 1.0); val fy = (v - y0).coerceIn(0.0, 1.0)
        val a = rgb[y0 * width + x0]; val b = rgb[y0 * width + x0 + 1]
        val c = rgb[(y0 + 1) * width + x0]; val d = rgb[(y0 + 1) * width + x0 + 1]
        fun ch(p: Int, s: Int) = (p shr s) and 0xFF
        fun mix(s: Int): Int {
            val top = ch(a, s) * (1 - fx) + ch(b, s) * fx
            val bot = ch(c, s) * (1 - fx) + ch(d, s) * fx
            return (top * (1 - fy) + bot * fy + 0.5).toInt().coerceIn(0, 255)
        }
        return (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    companion object {
        fun maxChannel(p: Int) = max(max((p shr 16) and 0xFF, (p shr 8) and 0xFF), p and 0xFF)

        /**
         * Shrinks the true area of a mask by [r] pixels (square neighbourhood).
         *
         * Separable and O(w*h): each pass slides a count of true pixels over the window instead of
         * re-reading all 2r+1 neighbours per pixel. At the 960x720 camera size with r=8 that is
         * ~1.4M operations instead of ~23M -- and this runs on every frame set, for the mask
         * alone, before the floor and backdrop erodes.
         */
        fun erode(m: BooleanArray, w: Int, h: Int, r: Int): BooleanArray {
            if (r <= 0) return m.copyOf()
            val span = 2 * r + 1
            // Horizontal: a pixel survives when its whole window is in bounds and true.
            val tmp = BooleanArray(m.size)
            for (y in 0 until h) {
                val row = y * w
                var count = 0
                for (k in -r..r) if (k in 0 until w && m[row + k]) count++
                for (x in 0 until w) {
                    tmp[row + x] = count == span
                    val add = x + r + 1
                    if (add < w && m[row + add]) count++
                    val rem = x - r
                    if (rem >= 0 && m[row + rem]) count--
                }
            }
            // Vertical, over the horizontal result.
            val out = BooleanArray(m.size)
            for (x in 0 until w) {
                var count = 0
                for (k in -r..r) if (k in 0 until h && tmp[k * w + x]) count++
                for (y in 0 until h) {
                    out[y * w + x] = count == span
                    val add = y + r + 1
                    if (add < h && tmp[add * w + x]) count++
                    val rem = y - r
                    if (rem >= 0 && tmp[rem * w + x]) count--
                }
            }
            return out
        }
    }
}

/** A pinhole view cut from one camera, with its picture and, once known, metric depth. */
class Crop(val view: CropView, val siblingAzimuths: List<Double>) {
    val camera get() = view.camera
    val n get() = view.n
    /** RGB bytes, row by row: what the depth model and the detector look at. */
    val rgb = ByteArray(view.n * view.n * 3)
    val valid = BooleanArray(view.n * view.n)
    /** Distance along each ray to the floor (infinity for rays that don't go down). */
    val floorT = FloatArray(view.n * view.n)
    /** Distance along each ray to whatever it hits, metres (from the depth model). */
    val t = FloatArray(view.n * view.n) { 1000f }
    var depthOk = false

    fun ray(i: Int, j: Int, out: DoubleArray) = view.ray(i, j, out)
}

data class Detection(val x0: Float, val y0: Float, val x1: Float, val y1: Float, val confidence: Float, val kind: String)

/** A neighbouring vehicle: where it is (car frame), which way it points (0 = our forward, + to the right). */
data class Vehicle(val x: Double, val y: Double, val heading: Double, val length: Double, val height: Double, val kind: String)

/** A wall run: points along the ground (car frame) and the wall's height at each. */
class Wall(val xs: DoubleArray, val ys: DoubleArray, val heights: DoubleArray, val color: Int)

/** Everything the 3D view draws apart from our own car. */
class SurroundScene(
    /** Square floor picture, [groundSize] pixels across [groundExtent]*2 metres, north = forward. */
    val groundSize: Int,
    val groundExtent: Double,
    val ground: IntArray,
    val walls: List<Wall>,
    val vehicles: List<Vehicle>,
    /** Which floor pixels a camera actually saw (the rest of [ground] is filled in). */
    val groundSeen: BooleanArray = BooleanArray(0),
    /** The floor as seen, before any filling or fading (only meaningful where [groundSeen]). */
    val groundPhoto: IntArray = IntArray(0),
    /** Everything that stands up, painted from the photos (null if there was nothing usable). */
    val painted: PaintedMesh? = null,
    /** Per backdrop pixel, which cameras see something nearby there (see [Backdrop.occlusion]). */
    val backdropBlocked: ByteArray? = null,
)
