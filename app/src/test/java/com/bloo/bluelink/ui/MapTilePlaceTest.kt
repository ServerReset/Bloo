package com.bloo.bluelink.ui

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** A map point's place from the car: tile pixels, with the x axis taking the short way round the 180-degree line. */
class MapTilePlaceTest {
    private val px = 256f

    @Test fun `a point nearby is placed directly`() {
        val o = tilePlace(lat = 0.0, lon = 0.0, zoom = 1, xTileF = 1.0, yTileF = 1.0, tilePx = px)
        assertTrue(abs(o.x) < 0.01f, "x ${o.x}")
        assertTrue(abs(o.y) < 0.01f, "y ${o.y}")
    }

    @Test fun `a point across the date line is the short way round, not the long one`() {
        // Zoom 1 has two tiles per axis. The car sits at column 0.1; lon 179 is nearly column 2.
        // tileX(179, 1) = 1.9944 -> dx = 1.8944, wrapped to -0.1056 (just west of the car).
        val o = tilePlace(lat = 0.0, lon = 179.0, zoom = 1, xTileF = 0.1, yTileF = 1.0, tilePx = px)
        assertTrue(abs(o.x - (-0.1056f * px)) < 0.05f, "x ${o.x}")
    }

    @Test fun `the same wrap from the other side`() {
        // The car at column 1.9; lon -179 is nearly column 0 -> dx = -1.8944, wrapped to 0.1056.
        val o = tilePlace(lat = 0.0, lon = -179.0, zoom = 1, xTileF = 1.9, yTileF = 1.0, tilePx = px)
        assertTrue(abs(o.x - 0.1056f * px) < 0.05f, "x ${o.x}")
    }

    @Test fun `north is up, so a point north of the car has a negative y`() {
        val o = tilePlace(lat = 45.0, lon = 0.0, zoom = 4, xTileF = 8.0, yTileF = 8.0, tilePx = px)
        assertTrue(o.y < 0f, "y ${o.y}")
    }
}
