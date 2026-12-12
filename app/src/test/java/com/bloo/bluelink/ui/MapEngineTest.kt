package com.bloo.bluelink.ui

import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The rebuilt map engine: what a camera covers, where tiles land, and pinches that keep the place under the fingers. */
class MapEngineTest {

    /** Where a point [wx]/[wy] tile px from the anchor is drawn, from the middle of the map: the one rule tiles and markers share. */
    private fun screen(s: CarMapState, wx: Float, wy: Float) = ((wx + s.panX) * s.scale) to ((wy + s.panY) * s.scale)

    @Test
    fun `a pinch keeps the place between the fingers where it was`() {
        val s = CarMapState()
        val about = 120f to -80f
        // The map point currently under the fingers.
        val wx = about.first / s.scale - s.panX
        val wy = about.second / s.scale - s.panY
        s.pinch(1.3f, about.first, about.second)
        val (x, y) = screen(s, wx, wy)
        assertTrue(abs(x - about.first) < 0.01f && abs(y - about.second) < 0.01f, "moved to $x,$y")
    }

    @Test
    fun `crossing a zoom step draws the same picture`() {
        val s = CarMapState()
        s.pan(40f, -25f)
        val z0 = s.zoom
        val about = -60f to 30f
        val wx = about.first / s.scale - s.panX
        val wy = about.second / s.scale - s.panY
        s.pinch(2.4f, about.first, about.second) // past one octave
        assertEquals(z0 + 1, s.zoom)
        // At the new level the same map point is twice as many tile pixels from the anchor.
        val (x, y) = screen(s, wx * 2, wy * 2)
        assertTrue(abs(x - about.first) < 0.05f && abs(y - about.second) < 0.05f, "moved to $x,$y")
        assertTrue(s.scale in 0.5f..2f)
    }

    @Test
    fun `the scale stops at the ends of the zoom range`() {
        val s = CarMapState()
        repeat(40) { s.pinch(1.5f) }
        assertEquals(CarMapMaxZoom, s.zoom)
        assertTrue(s.scale <= 2f)
        repeat(80) { s.pinch(0.6f) }
        assertEquals(CarMapMinZoom, s.zoom)
        assertTrue(s.scale >= 0.5f)
    }

    @Test
    fun `nonsense pinch ratios change nothing`() {
        val s = CarMapState()
        s.pinch(Float.NaN, 10f, 10f)
        s.pinch(0f, 10f, 10f)
        s.pinch(-2f, 10f, 10f)
        assertEquals(CarMapDefaultZoom, s.zoom)
        assertEquals(1f, s.scale)
        assertEquals(0f, s.panX)
    }

    @Test
    fun `the camera covers the box and no more than a tile beyond`() {
        // Anchor in the middle of tile (100, 200) at zoom 10, no pan, 1x: a 600x300 box spans 600/256 tiles across.
        val cam = MapCamera(10, 100.5, 200.5, 0f, 0f, 1f)
        val tiles = cam.tileList(IntSize(600, 300))
        val xs = tiles.map { it.first }.toSet()
        val ys = tiles.map { it.second }.toSet()
        assertEquals((99..101).toSet(), xs)
        assertEquals((199..201).toSet(), ys)
        // The anchor's tile is drawn so its middle is the middle of the box.
        assertEquals(300.0 - 128.0, cam.tileLeft(100, 600), 1e-6)
        assertEquals(150.0 - 128.0, cam.tileTop(200, 300), 1e-6)
    }

    @Test
    fun `a pinched-out camera asks for more tiles, a pinched-in one for fewer`() {
        val size = IntSize(800, 800)
        val wide = MapCamera(12, 500.0, 500.0, 0f, 0f, 0.5f).tileList(size).size
        val normal = MapCamera(12, 500.0, 500.0, 0f, 0f, 1f).tileList(size).size
        val close = MapCamera(12, 500.0, 500.0, 0f, 0f, 2f).tileList(size).size
        assertTrue(wide > normal && normal > close, "$wide $normal $close")
    }

    @Test
    fun `rows past the poles are never asked for, and columns may run past the date line`() {
        val cam = MapCamera(3, 0.2, 0.2, 0f, 0f, 1f) // the top-left corner of the world at zoom 3
        val tiles = cam.tileList(IntSize(1024, 1024))
        assertTrue(tiles.all { it.second in 0 until 8 })
        assertTrue(tiles.any { it.first < 0 }, "the window west of x=0 wraps to the far side")
    }

    @Test
    fun `a phone nearby zooms the map out just enough to show it too`() {
        val s = CarMapState()
        // About 3 km north of the car: not on screen at the default zoom.
        s.fitBothLocations(43.6426, -79.3871, 43.6700, -79.3871, 1080f, 2000f)
        assertTrue(s.zoom < CarMapDefaultZoom, "stayed at ${s.zoom}")
        assertTrue(s.zoom >= 9, "zoomed out too far, to ${s.zoom}")
    }

    @Test
    fun `a phone in another country leaves the map on the car`() {
        val s = CarMapState()
        // Toronto car, phone in Los Angeles: no zoom shows both usefully, so the view stays put.
        s.fitBothLocations(43.6426, -79.3871, 34.0522, -118.2437, 1080f, 2000f)
        assertEquals(CarMapDefaultZoom, s.zoom)
    }
}

/** The tile list the production draw path no longer allocates; kept here so the engine tests stay readable. */
private fun MapCamera.tileList(size: IntSize): List<Pair<Int, Int>> = buildList {
    forEachTile(size) { x, y -> add(x to y) }
}
