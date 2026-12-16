package com.bloo.bluelink.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.material3.CircularProgressIndicatorDefaults
import androidx.wear.protolayout.material3.CircularProgressIndicatorDefaults.filledProgressIndicatorColors
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.circularProgressIndicator
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.material3.textEdgeButton
import androidx.wear.protolayout.modifiers.LayoutModifier
import androidx.wear.protolayout.modifiers.contentDescription
import androidx.wear.protolayout.types.LayoutColor
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.bloo.bluelink.data.BlooColors
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.bigValue
import com.bloo.bluelink.data.bigValueOrNull
import com.bloo.bluelink.data.carStateLine
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.staleLabel
import com.bloo.bluelink.ioScope
import com.bloo.bluelink.suspendRunCatching
import com.google.common.util.concurrent.ListenableFuture

/**
 * The line under the value: the car's state and the next number, without repeating the value itself -- a car with
 * no battery shows its lock state as the value, so the line must not say it again.
 */
internal fun glanceDetail(value: String, state: String?, next: String?): String =
    listOfNotNull(state, next).filter { it.isNotBlank() && it != value }.distinct().joinToString(" · ")

/**
 * The tile's big value: charge, else lock, else the range -- a dash only when the car has said nothing at all.
 * [metric] converts the range, as the rest of the watch shows it.
 */
internal fun glanceValue(car: VehicleSnapshot, metric: Boolean): String =
    car.bigValueOrNull() ?: car.rangeLabel(metric) ?: "-"

/**
 * The edge ring's fill: progress toward the charge limit when the car has one (a full ring is at the limit, and
 * past it overflows), else toward 100%. The M3 indicator has no limit mark, so the limit is the ring's scale.
 */
internal fun ringProgress(percent: Int?, limit: Int?): Float {
    if (percent == null) return 0f
    val target = limit?.takeIf { it in 1..100 } ?: 100
    return percent.coerceIn(0, 100).toFloat() / target
}

/** What the ring says aloud: the charge, and the limit it is measured against when there is one. */
internal fun ringDescription(percent: Int, limit: Int?): String =
    "Charge $percent percent" + (limit?.takeIf { it in 1..100 }?.let { ", $it percent limit" } ?: "")

/**
 * The watch's Tile, drawn with the Material 3 tile layouts ([primaryLayout]): the car's charge as
 * the edge progress indicator, the value and state in the middle, and the first control the face
 * holds as the bottom edge button. A tile button can only be an Action, so it launches the app with
 * the action in its extras and the app runs it as a face tap does.
 */
class BlooTileService : TileService() {
    private val scope = ioScope()

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        answerTile(scope, "BlooTile", fallback = { tileOf(layoutFor(null, requestParams.deviceConfiguration)) }) {
            val car = loadTileCar(this)
            // Always answer the request: an unset completer leaves the tile spinning for good, so a
            // failure draws the plain "open Bloo" layout.
            val layout = suspendRunCatching { layoutFor(car, requestParams.deviceConfiguration) }
                .getOrElse { layoutFor(null, requestParams.deviceConfiguration) }
            tileOf(layout)
        }

    /** About once a minute while it is on screen, stretched by the power policy. */
    private fun tileOf(layout: LayoutElement): TileBuilders.Tile =
        tileWithLayout(RESOURCES_VERSION, runCatching { 60_000L * DeviceStatus.policy(applicationContext).pollIntervalMultiplier }.getOrDefault(60_000L), layout)

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { completer ->
            // Every image is inline (the app's own drawables), so the tile maps no resources: only
            // the version that tells the system when what it cached is stale.
            completer.set(ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build())
            "BlooTileResources"
        }

    /** The tile's layout: the M3 primary layout, with the car's glance in it (or why there is none). */
    private fun layoutFor(car: VehicleSnapshot?, device: DeviceParameters): LayoutElement =
        materialScope(context = this, deviceConfiguration = device) {
            val open = clickable("open", tileLaunch(null))
            if (car == null) {
                val line = "Add a car in Bloo on your phone"
                primaryLayout(
                    titleSlot = { text(LayoutString("Bloo"), typography = Typography.TITLE_SMALL) },
                    mainSlot = { centered(text(LayoutString(line), typography = Typography.BODY_MEDIUM, maxLines = 2)) },
                    onClick = open,
                )
            } else {
                // The preset list feeds the bottom action and the watch's unit feeds the range: read both once.
                WearPresets.ensureLoaded(applicationContext)
                val stale = car.staleLabel()
                val action = primaryAction(car)
                // The bottom slot is one main action: the first control the face's quarters hold.
                val bottom: (MaterialScope.() -> LayoutElement)? = action?.let { a ->
                    {
                        textEdgeButton(
                            onClick = clickable("act_${a.slot}", tileLaunch(a.action.key, a.slot)),
                        ) { text(LayoutString(a.action.label)) }
                    }
                }
                primaryLayout(
                    titleSlot = { text(LayoutString(car.name), typography = Typography.TITLE_SMALL, maxLines = 1) },
                    mainSlot = { carGlance(car, stale) },
                    bottomSlot = bottom,
                    onClick = open,
                )
            }
        }

    /**
     * The car at a glance: the charge as the edge progress indicator, the one value under it, and
     * what the car is doing -- or, when the reading is old, that it is, in the same tone as the
     * value and the ring.
     */
    private fun MaterialScope.carGlance(car: VehicleSnapshot, stale: String?): LayoutElement {
        val metric = WearPresets.metricDistance
        val pct = (car.percent ?: 0).coerceIn(0, 100)
        val level = if (stale != null) STALE else BlooColors.levelColor(car.percent, car.charging == true, INK)
        val state = car.carStateLine().split(" · ").filter { it.isNotBlank() }
        // The one number that matters next: minutes to the limit while charging, else the range (in the watch's unit).
        val next = when {
            car.charging == true && car.chargeMinutes != null -> "${car.chargeMinutes} min left"
            else -> car.rangeLabel(metric) ?: state.getOrNull(1)
        }
        val value = glanceValue(car, metric)
        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            // 24sp fits a percentage; a word ("Unlocked") would be cut off, so it is smaller.
            .addContent(
                text(
                    LayoutString(value),
                    typography = if (value.length > 4) Typography.TITLE_LARGE else Typography.NUMERAL_EXTRA_LARGE,
                    color = LayoutColor(level),
                    maxLines = 1,
                ),
            )
            .apply {
                if (stale != null) {
                    addContent(text(LayoutString(stale), typography = Typography.LABEL_SMALL, color = LayoutColor(STALE), maxLines = 1))
                } else {
                    // One line, not two: the value takes most of the slot, and a second line under it was
                    // clipped at the ring's edge (seen on the emulator).
                    val detail = glanceDetail(value, state.firstOrNull(), next)
                    if (detail.isNotBlank()) addContent(text(LayoutString(detail), typography = Typography.BODY_MEDIUM, maxLines = 1))
                }
            }
            .build()
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .apply {
                if (car.percent != null) addContent(
                    circularProgressIndicator(
                        staticProgress = ringProgress(car.percent, car.chargeLimitPct),
                        // From the top, as the face's ring fills.
                        startAngleDegrees = -90f,
                        strokeWidth = CircularProgressIndicatorDefaults.LARGE_STROKE_WIDTH,
                        colors = filledProgressIndicatorColors().copy(indicatorColor = LayoutColor(level)),
                        modifier = LayoutModifier.contentDescription(ringDescription(pct, car.chargeLimitPct)),
                    ),
                )
                addContent(column)
            }
            .build()
    }

    /** The first control the face's quarters hold, as the tile's one bottom action. */
    private fun primaryAction(car: VehicleSnapshot): TileAction? {
        // The presets a quarter may start live in prefs the app fills; the tile can run without the app having opened.
        WearPresets.ensureLoaded(applicationContext)
        val slots = WearTileActions.forSlots(car, WearFacePrefs.load(applicationContext))
        return slots.withIndex().firstOrNull { it.value != null }?.let { TileAction(it.value!!, it.index) }
    }

    /** One control, and which quarter it came from (so two quarters holding the same control stay distinct). */
    private class TileAction(val action: WearTileAction, val slot: Int)

    private companion object {
        const val RESOURCES_VERSION = "4"
        /** The ink the level colour falls back to when the car has no battery reading. */
        const val INK = 0xFFE6E1E5.toInt()
        /** What an old reading is drawn in (the app's error tone). */
        const val STALE = 0xFFFF6B6B.toInt()
    }
}
