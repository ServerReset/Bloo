package com.bloo.bluelink.wear

import android.annotation.SuppressLint

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.degrees
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.bloo.bluelink.data.staleLabel
import com.bloo.bluelink.data.carStateLine
import com.bloo.bluelink.data.BlooColors
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import com.bloo.bluelink.data.updatedLabel
import com.bloo.bluelink.ioScope
import com.bloo.bluelink.data.DeviceStatus
import com.google.common.util.concurrent.ListenableFuture
import com.bloo.bluelink.suspendRunCatching

/**
 * The watch's Tile: the car's charge as a protolayout ring (Arc + ArcLine) like the app's hero, plus up to three
 * actions. A tile button can only be an Action, so each launches the app with the action in its extras and the app
 * runs it as a face tap does. Has a content description so the glance is one spoken sentence.
 */
class BlooTileService : TileService() {
    private val scope = ioScope()

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        answerTile(scope, "BlooTile", fallback = { tileOf(layoutFor(null)) }) { buildTile(requestParams) }

    private suspend fun buildTile(requestParams: RequestBuilders.TileRequest): TileBuilders.Tile {
        val car = loadTileCar(this)
        // Quarters are sized from the display so they stay equal squares. Always answer the request: an unset completer
        // leaves the tile spinning for good, so a failure draws the plain "open Bloo" layout.
        val layout = suspendRunCatching { layoutFor(car, requestParams.tileSide(REFERENCE_SIDE)) }.getOrElse { layoutFor(null) }
        return tileOf(layout)
    }

    /** About once a minute while it is on screen, stretched by the power policy. */
    private fun tileOf(layout: LayoutElement): TileBuilders.Tile =
        tileWithLayout(RESOURCES_VERSION, runCatching { 60_000L * DeviceStatus.policy(applicationContext).pollIntervalMultiplier }.getOrDefault(60_000L), layout)

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { completer ->
            val resources = ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION)
            // The face's glyphs, as drawables the tile can draw (a tile cannot use the app's Compose icons).
            GLYPHS.forEach { (name, res) ->
                resources.addIdToImageMapping(
                    name,
                    ResourceBuilders.ImageResource.Builder()
                        .setAndroidResourceByResId(ResourceBuilders.AndroidImageResourceByResId.Builder().setResourceId(res).build())
                        .build(),
                )
            }
            completer.set(resources.build())
            "BlooTileResources"
        }

    private fun layoutFor(car: VehicleSnapshot?, side: Float = REFERENCE_SIDE): LayoutElement {
        // The whole tile opens the app; the quarters and hub are inner clickables, and the system routes the innermost hit.
        val open = tileModifiers(clickableId = "open", onClick = tileLaunch(null))
        if (car != null) return faceLayout(car, open, side)

        // No car: say why.
        val line = "Add a car in Bloo on your phone"
        return tileBox(
            tileColumn(
                tileText("Bloo", 22f, INK, bold = true),
                tileText(line, 13f, NAME),
                width = expand(),
                modifiers = tileModifiers(description = "Bloo. $line."),
            ),
            modifiers = open,
        )
    }

    /**
     * The tile as the app's face: charge ring round the edge, the four chosen controls as quarters, the value in a
     * hub, and the car's name. A quarter runs its control through the app; the hub opens the app.
     */
    private fun faceLayout(car: VehicleSnapshot, open: ModifiersBuilders.Modifiers, side: Float): LayoutElement {
        // The presets a quarter may start live in prefs the app fills; the tile can run without the app having opened.
        WearPresets.ensureLoaded(applicationContext)
        val slots = WearTileActions.forSlots(car, WearFacePrefs.load(applicationContext))
        // Sized from the display's side: ring inset at the edge, name band on top, quarters square in what is left.
        val scale = side / REFERENCE_SIDE
        val inset = RING_INSET * scale
        val gap = TILE_GAP * scale
        // No name row any more: the name curves along the bottom of the ring, so the grid takes the height the row used to.
        val grid = side - 2 * inset - BOTTOM_ROOM * scale
        val q = (grid - gap) / 2f
        val gridColumn = tileColumn(
            tileRow(
                quarter(0, slots[0], q, scale), tileSpace(width = gap), quarter(1, slots[1], q, scale),
                width = dp(grid), height = dp(q),
            ),
            tileSpace(height = gap),
            tileRow(
                quarter(2, slots[2], q, scale), tileSpace(width = gap), quarter(3, slots[3], q, scale),
                width = dp(grid), height = dp(q),
            ),
            width = dp(grid),
            height = dp(grid),
        )
        // The hub is the face's own: the same radius the quarters meet at.
        val hubSize = side * (2f * HubRadius / REFERENCE_SIDE)
        // The hub's place: down to the middle of the grid, and across the middle of the display.
        val hubPlace = tileColumn(
            tileSpace(height = inset + grid / 2f - hubSize / 2f),
            tileRow(tileSpace(width = side / 2f - hubSize / 2f), hub(car, hubSize), width = expand(), height = wrap()),
            width = expand(),
            height = expand(),
        )
        // The grid of quarters, with the hub where they meet; the name is drawn along the bottom of the ring instead.
        val face = tileColumn(
            tileSpace(height = inset),
            tileBox(gridColumn, width = expand(), height = dp(grid)),
            width = expand(),
            height = expand(),
        )
        return tileBox(
            *listOfNotNull(
                if (car.percent != null) edgeRing(car, side, scale) else null,
                face,
                hubPlace,
                arcName(car.name),
            ).toTypedArray(),
            modifiers = open,
        )
    }

    /**
     * One quarter, as a disc quarter: the outer corner rounded by the quarter's width, the inner (hub) corner a soft
     * curve. [index]: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right. An unsupported control is an inert quarter.
     */
    private fun quarter(index: Int, action: WearTileAction?, size: Float, scale: Float): LayoutElement {
        // The outer corner is as round as the quarter is wide (a quarter disc); the inner one, at the hub, a soft curve.
        val outer = size
        val inner = 18f * scale
        val flat = 4f * scale
        val corner = when (index) {
            0 -> tileCorners(outer, flat, inner, flat)
            1 -> tileCorners(flat, outer, flat, inner)
            2 -> tileCorners(flat, inner, flat, outer)
            else -> tileCorners(inner, flat, outer, flat)
        }
        // The face's fills: the quiet surface for an empty quarter, the accent for a lit one, the raised surface for the rest.
        val fill = when {
            action == null -> SURFACE
            action.active -> ACTIVE
            else -> SURFACE_HIGH
        }
        val ink = if (action?.active == true) ACTIVE_INK else INK
        if (action == null) return tileBox(width = dp(size), height = dp(size), modifiers = tileModifiers(background = fill, corner = corner))
        // The glyph over its word, as on the face (where the word runs along the outer edge): white on the lit fill.
        val content = buildList {
            if (action.glyph in GLYPHS) {
                add(tileImage(action.glyph, 26f, ink))
                add(tileSpace(height = 2f))
            }
            add(tileText(action.label, 11f, ink, bold = true))
        }
        // The content sits in the middle of the square, but a top quarter's label then runs up against the hub and a bottom quarter's
        // hugs the ring. Extra space on the hub's side of the content moves it (by half that space) away from the hub: a lot for the top
        // quarters, a little for the bottom ones, which have the curve of the display to keep clear of.
        val column = if (index < 2) tileColumn(*content.toTypedArray(), tileSpace(height = 12f * scale))
        else tileColumn(tileSpace(height = 6f * scale), *content.toTypedArray())
        return tileBox(
            column,
            width = dp(size),
            height = dp(size),
            modifiers = tileModifiers(
                background = fill, corner = corner,
                clickableId = "act_$index", onClick = tileLaunch(action.key, index), description = action.label,
            ),
        )
    }

    /** The value where the quarters meet. Its own clickable: it sits over the quarters, so a tap on it opens the app. */
    private fun hub(car: VehicleSnapshot, size: Float): LayoutElement {
        val stale = car.staleLabel()
        // An old reading says so (in red, as the face does) instead of passing as current -- the value itself too, since a
        // fresh-looking green "80%" over a red caption still reads as current. Otherwise: the car's state, and the one number
        // that matters next -- minutes to the limit while charging, else the range -- so the glance answers "how is it, how far,
        // how long" without opening anything.
        val state = car.carStateLine().split(" · ").filter { it.isNotBlank() }
        val lines = if (stale != null) listOf(tileText(stale, 10f, STALE, bold = true))
        else buildList {
            state.take(1).forEach { add(tileText(it, 10f, INK)) }
            val next = when {
                car.charging == true && car.chargeMinutes != null -> "${car.chargeMinutes} min"
                car.rangeMi != null -> "${car.rangeMi} mi"
                else -> state.getOrNull(1)
            }
            next?.let { add(tileText(it, 10f, INK)) }
        }
        val valueColor = when {
            stale != null -> STALE
            car.percent != null -> tint(car)
            else -> INK
        }
        return tileBox(
            tileColumn(
                // 24sp fits a percentage; a word ("Unlocked") would be cut off in the hub, so it is smaller.
                tileText(car.bigValue(), if (car.bigValue().length > 4) 16f else 28f, valueColor, bold = true),
                *lines.toTypedArray(),
            ),
            width = dp(size),
            height = dp(size),
            modifiers = tileModifiers(
                background = BLACK, corner = tileCorner(size / 2),
                clickableId = HUB_ID, onClick = tileLaunch(null),
                description = "Open Bloo. ${car.name}, ${car.bigValue()}" +
                    (car.chargeMinutes?.takeIf { car.charging == true }?.let { ", $it minutes to charge" } ?: car.rangeMi?.let { ", $it miles of range" } ?: "") +
                    (car.updatedLabel()?.let { ", updated $it" } ?: ""),
            ),
        )
    }

    private fun tint(car: VehicleSnapshot): Int =
        BlooColors.levelColor(car.percent, car.charging == true, INK)

    /**
     * The car's charge as the face draws it: a thin edge track, the charge from the top, and a limit mark. No battery, no ring.
     */
    private fun edgeRing(car: VehicleSnapshot, side: Float, scale: Float): LayoutElement {
        val pct = (car.percent ?: 0).coerceIn(0, 100)
        val stroke = RingStroke.value * scale
        val limit = car.chargeLimitPct?.takeIf { it in 1..99 }
        val arcs = buildList {
            add(ringArc(0f, 360f, RING_TRACK, stroke, round = false))
            if (pct > 0) add(ringArc(0f, 360f * pct / 100f, if (car.staleLabel() != null) NAME else tint(car), stroke, round = true))
            limit?.let { add(ringArc(360f * it / 100f - LIMIT_MARK_DEG / 2f, LIMIT_MARK_DEG, RING_MARK, stroke, round = false)) }
        }
        // Inset by half the stroke, so the whole ring sits inside the display's edge, as on the face.
        return tileBox(
            *arcs.toTypedArray(),
            width = dp(side - stroke),
            height = dp(side - stroke),
        )
    }

    /**
     * The car's name curved along the bottom of the ring, reading left to right, just inside the charge edge. It is drawn over the whole face,
     * so it takes no room of its own.
     */
    // The arc-direction constants are public but @RestrictTo'd in protolayout 1.2.1: there is no
    // other way to say which way an arc sweeps.
    @SuppressLint("RestrictedApi")
    private fun arcName(name: String): LayoutElement =
        LayoutElementBuilders.Arc.Builder()
            .setAnchorAngle(degrees(180f))
            .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_CENTER)
            .setArcDirection(LayoutElementBuilders.ARC_DIRECTION_COUNTER_CLOCKWISE)
            .addContent(
                LayoutElementBuilders.ArcText.Builder()
                    .setText(name)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(sp(12f))
                            .setColor(argb(NAME))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .build(),
                    )
                    .build(),
            )
            .build()

    /** One arc of the ring, from [startDeg] (0 at the top, clockwise) over [sweepDeg]. */
    @SuppressLint("RestrictedApi")
    private fun ringArc(startDeg: Float, sweepDeg: Float, color: Int, thickness: Float, round: Boolean): LayoutElementBuilders.Arc =
        LayoutElementBuilders.Arc.Builder()
            .setAnchorAngle(degrees(startDeg))
            .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
            .setArcDirection(LayoutElementBuilders.ARC_DIRECTION_CLOCKWISE)
            .addContent(
                LayoutElementBuilders.ArcLine.Builder()
                    .setLength(degrees(sweepDeg))
                    .setThickness(dp(thickness))
                    .setColor(argb(color))
                    .setStrokeCap(if (round) LayoutElementBuilders.STROKE_CAP_ROUND else LayoutElementBuilders.STROKE_CAP_BUTT)
                    .build(),
            )
            .build()

    private companion object {
        const val RESOURCES_VERSION = "3"
        /** The face's own colours: its surfaces (the watch's surface container and the raised one above it), its ink and its name's tone. */
        const val SURFACE = 0xFF1C1C22.toInt()
        const val SURFACE_HIGH = 0xFF2B2930.toInt()
        const val INK = 0xFFE6E1E5.toInt()
        const val NAME = 0xFFCAC4D0.toInt()
        const val RING_MARK = 0xFFE6E1E5.toInt()
        /** The limit mark's width, in degrees of the ring. */
        const val LIMIT_MARK_DEG = 2.5f
        /** The face's lit ink: the accent's own on-colour, once the phone has sent it. */
        val ACTIVE_INK: Int get() = WearAccent.accent.value?.onPrimary ?: 0xFFFFFFFF.toInt()
        val GLYPHS = mapOf(
            "lock" to R.drawable.tile_lock, "unlock" to R.drawable.tile_unlock, "climate" to R.drawable.tile_climate,
            "bolt" to R.drawable.tile_bolt, "flash" to R.drawable.tile_flash, "refresh" to R.drawable.tile_refresh,
            "close" to R.drawable.tile_close, "horn" to R.drawable.tile_horn,
        )
        const val BLACK = 0xFF000000.toInt()
        /** The ring's inset from the display's edge, and the gaps between quarters, matching the face (dp at 227dp). */
        const val RING_INSET = 13f
        /** The face's track: its ink at 16%. */
        const val RING_TRACK = 0x29E6E1E5
        const val TILE_GAP = 6f
        /** The band at the bottom the car's name sits in, in dp at 227dp; the quarters keep clear of it. */
        /** Extra room kept below the grid: it sits lower than the ring's centre (the name takes the top), so without this its bottom quarters touch the ring. */
        const val BOTTOM_ROOM = 6f
        /** The size the tile was drawn for (dp); every size scales by the display's real one over this. */
        val REFERENCE_SIDE = ReferenceFace.value
        /** The hub's share of the display: larger than the face's, so the value reads at a glance. */
        const val STALE = 0xFFFF6B6B.toInt()
        const val HUB_ID = "refresh"
        /** The colour of what is on or in motion (see [WearAccent.active]). */
        val ACTIVE: Int get() = WearAccent.active
    }
}
