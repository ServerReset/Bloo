package com.bloo.bluelink.svm3d

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.bloo.bluelink.data.SurroundCapture

/** One surround-view set, as the 3D scene reads it: when it was taken, its layout, and its image bytes. */
class SvmShot(val utcTime: String?, val imageSize: List<Int>, private val read: () -> ByteArray) {
    val frameWidth: Int? get() = imageSize.getOrNull(2)
    val frameHeight: Int? get() = imageSize.getOrNull(3)
    val topWidth: Int? get() = imageSize.getOrNull(4)
    val topHeight: Int? get() = imageSize.getOrNull(5)

    fun bytes(): ByteArray = read()

    /** The views, top first: ("Top", bitmap), ("Front", …), ("Rear", …), ("Left", …), ("Right", …). */
    fun views(): List<Pair<String, Bitmap>> {
        val data = bytes()
        val full = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return emptyList()
        val w = frameWidth
        val h = frameHeight
        if (w == null || h == null || w <= 0) return listOf("Photo" to full)
        fun crop(x: Int, width: Int, height: Int): Bitmap? {
            if (x >= full.width) return null
            val cw = minOf(width, full.width - x)
            val ch = minOf(height, full.height)
            return if (cw > 0 && ch > 0) Bitmap.createBitmap(full, x, 0, cw, ch) else null
        }
        val out = mutableListOf<Pair<String, Bitmap>>()
        val tw = topWidth
        val th = topHeight
        if (tw != null && th != null) crop(4 * w, tw, th)?.let { out += "Top" to it }
        listOf("Front", "Rear", "Left", "Right").forEachIndexed { i, name -> crop(i * w, w, h)?.let { out += name to it } }
        return out
    }

    companion object {
        fun of(c: SurroundCapture) = SvmShot(c.utcTime, c.imageSize) { c.jpeg }
    }
}
