package com.bloo.bluelink.widget

import androidx.core.graphics.scale
import android.content.Context
import android.graphics.Bitmap
import coil.imageLoader
import android.graphics.BitmapFactory
import androidx.core.graphics.drawable.toBitmap
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.imageUrl
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bloo.bluelink.suspendRunCatching

/**
 * The car's own photo, softened into a backdrop for the widget. A widget cannot run a live blur, so the
 * photo is shrunk to a few dozen pixels and box-blurred once; the launcher's scaling then stretches that tiny
 * image smoothly across the widget, which reads as a deep, cheap blur. Tiny on purpose: a widget's images
 * travel to the launcher process with every update.
 */
internal object WidgetPhoto {
    /** Blur strengths offered in the settings: light, medium, strong. */
    const val BLUR_LIGHT = 0
    const val BLUR_MEDIUM = 1
    const val BLUR_STRONG = 2

    /** Whether the phone is in its dark theme: the widget's veil, and so the band baked into the photo, follow it. */
    fun isNight(context: Context): Boolean =
        (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    /** The blurred photo for [vin], or null when the car has no photo (or it cannot be read). */
    suspend fun load(context: Context, vin: String, blur: Int, night: Boolean): Bitmap? = withContext(Dispatchers.IO) {
        suspendRunCatching {
            val url = SettingsStore(context).imageUrl(vin)?.takeIf { it.isNotBlank() } ?: return@suspendRunCatching null
            // The same photo, blur and theme as the last update: reused, not decoded and blurred again. Every press on the widget
            // redraws it two or three times (sending, done), and the photo itself almost never changes.
            val stamp = if (url.startsWith("/")) File(url).lastModified() else 0L
            val key = "$url|$blur|$night|$stamp"
            softened.get(key)?.let { return@suspendRunCatching it }
            val source = if (url.startsWith("/")) decodeSmall(File(url)) else fetch(context, url)
            source?.let { soften(it, blur, night) }?.also { softened.put(key, it) }
        }.getOrNull()
    }

    /** The last few softened photos (a widget per car, day and night), by photo, blur, theme and file time. Each is a small bitmap. */
    private val softened = android.util.LruCache<String, Bitmap>(6)

    private fun decodeSmall(file: File): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 256) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private suspend fun fetch(context: Context, url: String): Bitmap? {
        val request = coil.request.ImageRequest.Builder(context).data(url).size(256).allowHardware(false).build()
        // The app's own shared loader (BlooApplication): a fresh one per redraw built a whole new HTTP client and
        // cache every time the widget updated, and shared none of the photo cache the app has already filled.
        val result = context.applicationContext.imageLoader.execute(request)
        return (result as? coil.request.SuccessResult)?.drawable?.toBitmap()
    }

    private fun soften(src: Bitmap, blur: Int, night: Boolean): Bitmap {
        // Larger than before: at a few dozen pixels the launcher's stretch read as mush, and the photo was unrecognisable.
        val w = when (blur) {
            BLUR_LIGHT -> 240
            BLUR_STRONG -> 96
            else -> 160
        }
        val h = (src.height * w / src.width.coerceAtLeast(1)).coerceAtLeast(1)
        val small = src.scale(w, h).copy(Bitmap.Config.ARGB_8888, true)
        val blurred = when (blur) {
            BLUR_LIGHT -> small
            BLUR_STRONG -> boxBlur(small, radius = 2, passes = 2)
            else -> boxBlur(small, radius = 1, passes = 1)
        }
        return withTextScrim(blurred, night)
    }

    /**
     * A soft band over the lower part of the photo, baked in once: the widget's words sit there, and this keeps them
     * readable without blurring the photo under them. The band is the colour of the widget's veil (white by day, black
     * by night), so it deepens the veil under the text instead of fighting it. A widget cannot re-blur live behind
     * text, so the band is static.
     */
    private fun withTextScrim(bmp: Bitmap, night: Boolean): Bitmap {
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(
                0f, bmp.height * com.bloo.bluelink.data.BlooColors.widgetBandStart, 0f, bmp.height.toFloat(),
                run {
                    val a = (com.bloo.bluelink.data.BlooColors.widgetBandAlpha * 255f + 0.5f).toInt() shl 24
                    if (night) intArrayOf(0x00000000, a) else intArrayOf(0x00FFFFFF, a or 0xFFFFFF)
                },
                null, android.graphics.Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat(), paint)
        return bmp
    }

    /** A separable box blur on a small bitmap, in place. */
    private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        boxBlurPixels(px, w, h, radius, passes)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    /**
     * Box-blurs [px] in place, [passes] times each way. Pure and internal so it can be tested on
     * a plain JVM (see WidgetPhotoBlurTest).
     */
    internal fun boxBlurPixels(px: IntArray, w: Int, h: Int, radius: Int, passes: Int) {
        val tmp = IntArray(px.size)
        repeat(passes) {
            blurLine(px, tmp, w, h, radius, horizontal = true)
            blurLine(tmp, px, w, h, radius, horizontal = false)
        }
    }

    /**
     * One separable pass with a sliding window: the old code re-read all 2r+1 neighbours for every
     * pixel, this adds one and removes one. The integer sums are identical (integer addition is
     * exact), so the output is bit-for-bit the same.
     */
    private fun blurLine(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val outer = if (horizontal) h else w
        val inner = if (horizontal) w else h
        val span = 2 * r + 1
        fun at(o: Int, i: Int): Int {
            val j = i.coerceIn(0, inner - 1)
            return if (horizontal) src[o * w + j] else src[j * w + o]
        }
        for (o in 0 until outer) {
            var a = 0; var red = 0; var g = 0; var b = 0
            for (k in -r..r) {
                val c = at(o, k)
                a += c ushr 24; red += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF
            }
            for (i in 0 until inner) {
                val idx = if (horizontal) o * w + i else i * w + o
                dst[idx] = ((a / span) shl 24) or ((red / span) shl 16) or ((g / span) shl 8) or (b / span)
                val add = at(o, i + 1 + r)
                val rem = at(o, i - r)
                a += (add ushr 24) - (rem ushr 24)
                red += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
                g += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
                b += (add and 0xFF) - (rem and 0xFF)
            }
        }
    }
}
