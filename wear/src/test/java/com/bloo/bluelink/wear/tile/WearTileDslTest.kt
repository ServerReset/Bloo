package com.bloo.bluelink.wear

import androidx.wear.protolayout.LayoutElementBuilders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The tile plumbing every watch tile answers with: what each one really puts in the layout. */
class WearTileDslTest {
    @Test fun `a tile carries its resources version, freshness and layout`() {        val tile = tileWithLayout("res-7", freshnessMs = 15_000, layout = LayoutElementBuilders.Text.Builder().setText("hello").build())
        assertEquals("res-7", tile.resourcesVersion)
        assertEquals(15_000, tile.freshnessIntervalMillis)
        val entry = tile.tileTimeline!!.timelineEntries.first()
        val text = (entry.layout!!.root as LayoutElementBuilders.Text).text!!.value
        assertEquals("hello", text)
    }

    @Test fun `a good build answers the tile`() {
        val scope = CoroutineScope(Dispatchers.Default)
        val tile = androidx.wear.tiles.TileBuilders.Tile.Builder().setResourcesVersion("built").build()
        val f = answerTile(scope, "good", fallback = { androidx.wear.tiles.TileBuilders.Tile.Builder().build() }) {
            kotlinx.coroutines.delay(1)
            tile
        }
        assertEquals("built", f.get(5, TimeUnit.SECONDS).resourcesVersion)
    }

    @Test fun `a failing build still answers -- with the fallback`() {
        val scope = CoroutineScope(Dispatchers.Default)
        val fallback = androidx.wear.tiles.TileBuilders.Tile.Builder().setResourcesVersion("fallback").build()
        val f = answerTile(scope, "bad", fallback = { fallback }) { throw IllegalStateException("boom") }
        // An unanswered tile spins for good, so the fallback must arrive.
        assertEquals("fallback", f.get(5, TimeUnit.SECONDS).resourcesVersion)
    }

    @Test fun `a fallback that fails too still answers`() {
        val scope = CoroutineScope(Dispatchers.Default)
        val f = answerTile(scope, "worse", fallback = { throw IllegalStateException("fallback too") }) {
            throw IllegalStateException("boom")
        }
        // Both failed: an empty tile must still arrive, never an unset completer (which would time out here).
        assertNotNull(f.get(5, TimeUnit.SECONDS))
    }

    @Test fun `the tile side is the smaller screen dimension, or the fallback`() {
        fun request(w: Int, h: Int) = androidx.wear.tiles.RequestBuilders.TileRequest.Builder()
            .setDeviceConfiguration(
                androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters.Builder()
                    .setScreenWidthDp(w)
                    .setScreenHeightDp(h)
                    .build(),
            )
            .build()
        assertEquals(180f, request(320, 180).tileSide(fallback = 100f))
        assertEquals(100f, request(0, 0).tileSide(fallback = 100f))
    }

    @Test fun `a click carries its id and action`() {
        // Both M3 tiles build every tappable element through this.
        val action = androidx.wear.protolayout.ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                androidx.wear.protolayout.ActionBuilders.AndroidActivity.Builder()
                    .setPackageName("com.example").setClassName("Main").build(),
            )
            .build()
        val c = clickable("open", action)
        assertEquals("open", c.id)
        // The action types have no equals (and the builder round-trips through its proto), so compare what they say.
        assertEquals(action.toString(), c.onClick.toString())
    }

    @Test fun `centred content fills its slot and sits in the middle`() {
        val box = centered(tileSpace(10f, 10f)) as LayoutElementBuilders.Box
        assertEquals(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER, box.horizontalAlignment!!.value)
        assertEquals(LayoutElementBuilders.VERTICAL_ALIGN_CENTER, box.verticalAlignment!!.value)
        assertEquals(1, box.contents.size)
    }
}
