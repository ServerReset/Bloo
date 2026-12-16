package com.bloo.bluelink.wear

import androidx.wear.protolayout.LayoutElementBuilders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** The builders every watch tile is written with: what each one really puts in the layout. */
class WearTileDslTest {
    private fun LayoutElementBuilders.LayoutElement.asText() = this as LayoutElementBuilders.Text

    @Test fun `text keeps its words, size, colour and one line`() {
        val t = tileText("72%", 18f, 0xFF00FF00.toInt()).asText()
        assertEquals("72%", t.text!!.value)
        assertEquals(18f, t.fontStyle!!.size!!.value, 0.01f)
        assertEquals(0xFF00FF00.toInt(), t.fontStyle!!.color!!.argb)
        assertEquals(1, t.maxLines!!.value)
    }

    @Test fun `bold text carries the bold weight`() {
        val bold = tileText("x", 12f, 0, bold = true).asText()
        val plain = tileText("x", 12f, 0).asText()
        assertEquals(LayoutElementBuilders.FONT_WEIGHT_BOLD, bold.fontStyle!!.weight!!.value)
        assertNull(plain.fontStyle!!.weight) // unset: the renderer's normal weight
    }

    @Test fun `rows and columns keep their children in order`() {
        val a = tileText("a", 10f, 0)
        val b = tileText("b", 10f, 0)
        val row = tileRow(a, b) as LayoutElementBuilders.Row
        assertEquals(listOf("a", "b"), row.contents.map { it.asText().text!!.value })
        val column = tileColumn(a, b) as LayoutElementBuilders.Column
        assertEquals(listOf("a", "b"), column.contents.map { it.asText().text!!.value })
    }

    @Test fun `a box stacks its children centred`() {
        val box = tileBox(tileText("a", 10f, 0), tileText("b", 10f, 0)) as LayoutElementBuilders.Box
        assertEquals(2, box.contents.size)
        assertEquals(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER, box.horizontalAlignment!!.value)
        assertEquals(LayoutElementBuilders.VERTICAL_ALIGN_CENTER, box.verticalAlignment!!.value)
    }

    @Test fun `each corner gets its own radius`() {
        val c = tileCorners(topLeft = 1f, topRight = 2f, bottomRight = 3f, bottomLeft = 4f)
        assertEquals(1f, c.topLeftRadius.x.value)
        assertEquals(2f, c.topRightRadius.x.value)
        assertEquals(3f, c.bottomRightRadius.x.value)
        assertEquals(4f, c.bottomLeftRadius.x.value)
    }

    @Test fun `modifiers carry nothing that was not asked for`() {
        val bare = tileModifiers()
        assertNull(bare.background)
        assertNull(bare.border)
        assertNull(bare.clickable)
        assertNull(bare.semantics)
        assertNull(bare.padding)
    }

    @Test fun `a background keeps its colour and corner`() {
        val m = tileModifiers(background = 0xFF112233.toInt(), corner = tileCorners(4f, 4f, 4f, 4f))
        assertEquals(0xFF112233.toInt(), m.background!!.color!!.argb)
        assertEquals(4f, m.background!!.corner!!.topLeftRadius.x.value)
    }

    @Test fun `a click needs both an id and an action`() {
        assertNull(tileModifiers(clickableId = "x").clickable)
    }

    @Test fun `a description and padding land on the modifiers`() {
        val m = tileModifiers(description = "Charge", padding = 8f)
        assertEquals("Charge", m.semantics!!.contentDescription!!.value)
        assertEquals(8f, m.padding!!.start!!.value, 0.01f)
    }

    @Test fun `a tile carries its resources version, freshness and layout`() {        val tile = tileWithLayout("res-7", freshnessMs = 15_000, layout = tileText("hello", 12f, 0))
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
        val box = centered(tileText("x", 10f, 0)) as LayoutElementBuilders.Box
        assertEquals(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER, box.horizontalAlignment!!.value)
        assertEquals(LayoutElementBuilders.VERTICAL_ALIGN_CENTER, box.verticalAlignment!!.value)
        assertEquals(1, box.contents.size)
    }
}
