package com.bloo.bluelink.data

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan

/**
 * The Web Mercator tile projection -- the "slippy map" scheme -- and the OpenStreetMap request
 * details, in one place.
 */
object MapTiles {
    /** Edge of one OSM tile in pixels. */
    const val TILE_PX = 256

    /** A User-Agent that satisfies OSM's usage policy, for [platform] (e.g. "Android"). */
    fun userAgent(platform: String): String = "Bloo-$platform/1.0 (https://claude.ai/code)"

    /** The OSM tile URL for z/x/y; dark mode is a client-side filter over these (CarMap's `darkMapColorFilter`). */
    fun tileUrl(zoom: Int, x: Int, y: Int): String =
        "https://tile.openstreetmap.org/$zoom/$x/$y.png"

    /** Number of tiles per axis at [zoom], i.e. 2^zoom. */
    fun span(zoom: Int): Int = 1 shl zoom

    /** The latitude where the Web Mercator square ends: atan(sinh(π)) in degrees. */
    const val MAX_LATITUDE = 85.05112878

    /** How far east [toLon] is from [fromLon] in tiles, the short way round (across the 180° line too). */
    fun tileDx(fromLon: Double, toLon: Double, zoom: Int): Double {
        val span = span(zoom).toDouble()
        val d = tileX(toLon, zoom) - tileX(fromLon, zoom)
        return when {
            d > span / 2 -> d - span
            d < -span / 2 -> d + span
            else -> d
        }
    }

    /** Fractional tile X for a longitude: -180 maps to 0, +180 to [span]. */
    fun tileX(lon: Double, zoom: Int): Double = (lon + 180.0) / 360.0 * span(zoom)

    /** Fractional tile Y for a latitude (Mercator); north is smaller y, the equator at half [span]. */
    fun tileY(lat: Double, zoom: Int): Double {
        // Clamped to Mercator's edge: at the pole the formula is infinite, and a NaN pan blanks the map.
        val latRad = lat.coerceIn(-MAX_LATITUDE, MAX_LATITUDE) / 180.0 * PI
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * span(zoom)
    }

    /** Wrap a tile X into `0 until span`, so windows across the antimeridian request real tiles. */
    fun wrapX(x: Int, zoom: Int): Int {
        val n = span(zoom)
        return ((x % n) + n) % n
    }
}
