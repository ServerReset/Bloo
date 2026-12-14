package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import com.bloo.bluelink.data.MapTiles

/** Zoom bounds for [CarMap]: 3 is "half the continent", 19 is past what OSM serves tiles for. */
internal const val CarMapMinZoom = 3

internal const val CarMapMaxZoom = 19

/** Where every [CarMapState] starts: street level, car dead-centre. */
internal const val CarMapDefaultZoom = 15

/** Null (the default) when no host has set one up. See [CentralMap]'s own doc. */
internal val LocalCentralMap = staticCompositionLocalOf<CentralMap?> { null }

/**
 * Where a map point sits on screen from the map's centre, from its tile-pixel place relative to the car, the pan (at
 * [panWeight]) and the pinch [scale]. Every marker on the map is placed by this one rule.
 */
internal fun mapScreenOffset(placeX: Float, placeY: Float, panX: Float, panY: Float, panWeight: Float, scale: Float): Offset =
    Offset((placeX + panX * panWeight) * scale, (placeY + panY * panWeight) * scale)

/** A point's place in tile pixels from the car at [xTileF]/[yTileF], at [zoom]. */
internal fun tilePlace(lat: Double, lon: Double, zoom: Int, xTileF: Double, yTileF: Double, tilePx: Float): Offset {
    // The short way round the 180° line (see MapTiles.tileDx), from the car's own tile column.
    val span = MapTiles.span(zoom).toDouble()
    var dx = MapTiles.tileX(lon, zoom) - xTileF
    if (dx > span / 2) dx -= span else if (dx < -span / 2) dx += span
    return Offset((dx * tilePx).toFloat(), ((MapTiles.tileY(lat, zoom) - yTileF) * tilePx).toFloat())
}


/**
 * The map's chrome in window coordinates, measured by the layer, so markers' edge window follows the real top bar and
 * bottom buttons on any screen. Closed, the insets are zero.
 */
