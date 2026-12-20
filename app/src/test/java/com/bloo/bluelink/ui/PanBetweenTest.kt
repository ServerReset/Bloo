package com.bloo.bluelink.ui

import com.bloo.bluelink.data.GeoLocation
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * [panBetween]: the glide pan that centres the map on a target point. The tile projection under
 * it ([com.bloo.bluelink.data.MapTiles]) is pinned in shared; what is pinned here is this
 * layer's composition — signs, tile size, and the short way round the date line.
 */
class PanBetweenTest {

    private fun at(lat: Double, lon: Double) = GeoLocation(latitude = lat, longitude = lon)

    @Test fun samePointDoesNotPan() {
        val (tx, ty) = panBetween(at(37.4, -122.1), at(37.4, -122.1), zoom = 10)
        assertTrue(abs(tx) < 0.01f && abs(ty) < 0.01f, "expected no pan, was $tx,$ty")
    }

    @Test fun eastPansNegativeByOneDegreeOfTiles() {
        // At zoom 10 the world is 1024 tiles wide: 1 degree of longitude is 1024/360 tiles,
        // times 256 px, and the pan to centre an eastern point is negative x.
        val (tx, ty) = panBetween(at(0.0, 0.0), at(0.0, 1.0), zoom = 10)
        assertTrue(abs(tx - (-728.18f)) < 0.05f, "tx was $tx")
        assertTrue(abs(ty) < 0.01f, "ty was $ty")
    }

    @Test fun northPansPositiveAndSouthPansNegative() {
        val north = panBetween(at(0.0, 0.0), at(1.0, 0.0), zoom = 10)
        val south = panBetween(at(0.0, 0.0), at(-1.0, 0.0), zoom = 10)
        assertTrue(north.second > 700f, "northward pan was ${north.second}")
        assertTrue(south.second < -700f, "southward pan was ${south.second}")
        assertTrue(abs(north.first) < 0.01f && abs(south.first) < 0.01f)
    }

    @Test fun acrossTheDateLineTakesTheShortWayEast() {
        val (tx, _) = panBetween(at(0.0, 179.5), at(0.0, -179.5), zoom = 10)
        assertTrue(abs(tx - (-728.18f)) < 0.05f, "tx was $tx")
    }
}
