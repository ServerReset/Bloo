package com.bloo.uicommon

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.util.LruCache
import androidx.core.graphics.createBitmap
import kotlin.math.ceil

/**
 * A rounded-rectangle drop shadow drawn from a small pre-blurred tile instead of blurring every frame.
 *
 * Under the car pager's per-frame page scale, Skia re-blurred every card's shadow on every frame of a swipe (on the owner's
 * Pixel 9 the shadows cost about 5 ms a frame there, nothing while scrolling). The tile holds the blurred corners and one
 * pixel of straight edge; the shadow is laid out from it in nine (or, for a short pebble, three) pieces, so a scaled page
 * draws stretched bitmaps, which cost nothing, and the shadow is the same blur as before.
 */
internal object ShadowTiles {
    /** How far the blur reaches past the shape, as a multiple of the blur radius (the mask's sigma is ~0.58 of it; 3 sigma). */
    private const val REACH = 1.8f

    private data class Key(val argb: Int, val blurPx: Int, val radiusPx: Int, val heightPx: Int)

    /** A tile and where its pieces are: [pad] past the shape on each side, and [corner] the size of a corner piece. */
    class Tile(val bitmap: Bitmap, val pad: Int, val corner: Int, val nineSlice: Boolean)

    private val cache = object : LruCache<Key, Tile>(48) {}

    private val draw = Paint(Paint.FILTER_BITMAP_FLAG)

    // Reused by every draw (drawing is on the main thread only), so a shadow allocates nothing per frame.
    private val src = Rect()
    private val dst = RectF()

    /**
     * The tile for a [radius]-cornered shape [height] tall, or null when a plain blurred draw is better (no blur, or a shape too small
     * for the pieces to meet).
     */
    fun tile(argb: Int, blurPx: Float, radius: Float, width: Float, height: Float): Tile? {
        if (blurPx < MotionHalfPixel) return null
        val pad = ceil(blurPx * REACH).toInt() + 1
        val r = ceil(radius).toInt()
        // A corner piece covers the corner's own curve and the blur on both sides of it, so the pixel after it is a plain edge.
        val corner = pad + r + pad
        if (width + 2 * pad < 2 * corner + 1) return null
        // Tall enough for a straight stretch of edge on the sides too: nine pieces, one tile for every height. Otherwise (a pebble
        // that is mostly corner) three pieces across, from a tile as tall as the shadow itself.
        val nine = height + 2 * pad >= 2 * corner + 1
        val h = if (nine) 0 else ceil(height).toInt()
        val key = Key(argb, ceil(blurPx).toInt(), r, h)
        cache.get(key)?.let { return it }
        val tileW = 2 * corner + 1
        val tileH = if (nine) tileW else h + 2 * pad
        val bitmap = createBitmap(tileW, tileH, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = argb
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
        Canvas(bitmap).drawRoundRect(
            pad.toFloat(), pad.toFloat(), (tileW - pad).toFloat(), (tileH - pad).toFloat(), radius, radius, paint,
        )
        return Tile(bitmap, pad, corner, nine).also { cache.put(key, it) }
    }

    /** Draws [tile] as the shadow of the shape at ([left], [top], [right], [bottom]) on [canvas]. */
    fun draw(canvas: android.graphics.Canvas, tile: Tile, left: Float, top: Float, right: Float, bottom: Float) {
        val b = tile.bitmap
        val p = tile.pad.toFloat()
        val c = tile.corner
        val cf = c.toFloat()
        val l = left - p
        val t = top - p
        val r = right + p
        val btm = bottom + p
        fun piece(sl: Int, st: Int, sr: Int, sb: Int, dl: Float, dt: Float, dr: Float, db: Float) {
            if (dr <= dl || db <= dt) return
            src.set(sl, st, sr, sb)
            dst.set(dl, dt, dr, db)
            canvas.drawBitmap(b, src, dst, draw)
        }
        val w = b.width
        val h = b.height
        if (tile.nineSlice) {
            // Corners, edges (the middle pixel row or column stretched) and the solid middle.
            piece(0, 0, c, c, l, t, l + cf, t + cf)
            piece(c, 0, c + 1, c, l + cf, t, r - cf, t + cf)
            piece(w - c, 0, w, c, r - cf, t, r, t + cf)
            piece(0, c, c, c + 1, l, t + cf, l + cf, btm - cf)
            piece(c, c, c + 1, c + 1, l + cf, t + cf, r - cf, btm - cf)
            piece(w - c, c, w, c + 1, r - cf, t + cf, r, btm - cf)
            piece(0, h - c, c, h, l, btm - cf, l + cf, btm)
            piece(c, h - c, c + 1, h, l + cf, btm - cf, r - cf, btm)
            piece(w - c, h - c, w, h, r - cf, btm - cf, r, btm)
        } else {
            // Left end, the middle column stretched, right end, each the shadow's full height.
            piece(0, 0, c, h, l, t, l + cf, btm)
            piece(c, 0, c + 1, h, l + cf, t, r - cf, btm)
            piece(w - c, 0, w, h, r - cf, t, r, btm)
        }
    }
}
