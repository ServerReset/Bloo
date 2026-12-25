package com.bloo.bluelink.ui

import androidx.compose.ui.unit.IntSize
import com.bloo.bluelink.data.MapTiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How many tiles a map asks for: a card's own, the whole window's only for the one card that warms it. */
class MapWantedTilesTest {
    private val zoom = 15
    private val camera = MapCamera(zoom, MapTiles.tileX(-122.42, zoom), MapTiles.tileY(37.77, zoom), 0f, 0f, 1f)

    /** A phone, a foldable, a tablet and a large window, in pixels, with a card as each lays it out. */
    private val windows = listOf(
        IntSize(1080, 2400) to IntSize(1000, 500),
        IntSize(2208, 1840) to IntSize(1000, 500),
        IntSize(2560, 1600) to IntSize(800, 400),
        IntSize(3840, 2160) to IntSize(900, 450),
    )

    @Test
    fun aCardWantsFarFewerTilesThanTheWindow() {
        for ((window, card) in windows) {
            val before = camera.wantedTiles(card, pad = 0, growTo = window).size
            val after = camera.wantedTiles(card, pad = 0, growTo = null).size
            println("window $window card $card: $before -> $after tiles")
            assertTrue("$window: $after of $before", after * 2 <= before)
        }
    }

    @Test
    fun cardsAndOneWarmedWindowFitTheCache() {
        for ((window, card) in windows) {
            val warmed = camera.wantedTiles(card, pad = 0, growTo = window).size
            val others = 3 * camera.wantedTiles(card, pad = 0, growTo = null).size
            assertTrue("$window: ${warmed + others}", warmed + others <= MaxCachedTiles)
        }
    }

    @Test
    fun tilesInViewComeFirst() {
        val (window, card) = windows.first()
        val visible = camera.wantedTiles(card, pad = 0, growTo = null).toList()
        assertEquals(visible, camera.wantedTiles(card, pad = 0, growTo = window).take(visible.size))
    }

    @Test
    fun aPanThatUncoversATileChangesTheRange() {
        // Half a tile of pan can uncover a new column while the middle stays on the same tile.
        val box = IntSize(1000, 500)
        val ranges = (0..MapTiles.TILE_PX step 8).map { camera.copy(panX = it.toFloat()).tileRange(box) }
        assertTrue(ranges.distinct().size > 1)
    }

    @Test
    fun aKeyGivesBackItsTile() {
        val key = tileKey(19, 524_287, 300_000)
        assertEquals(524_287, tileKeyX(key))
        assertEquals(300_000, tileKeyY(key))
    }
}
