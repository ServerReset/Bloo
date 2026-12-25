package com.bloo.bluelink.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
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
import com.bloo.bluelink.data.bigValueOrNull
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.staleLabel
import com.bloo.bluelink.ioScope
import kotlinx.coroutines.cancel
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
 * A reading kept left-to-right inside RTL text. Digits are weak and the percent sign is neutral, so
 * in an RTL locale "72%" was laid out as "%72"; an isolate keeps the run in its own order while the
 * words around it stay RTL. Applied where the text is drawn, not in the formatters (whose output is
 * asserted as plain text). Pure, so it is unit-tested.
 */
internal fun ltrReading(text: String): String = if (text.any { it.isDigit() }) "\u2066$text\u2069" else text

/** Everything the main tile says about a car before it is drawn: the value, the line under it, the ring and its tone. */
internal data class Glance(
    val value: String,
    /** The line under the value; a stale reading's age replaces the state line. */
    val detail: String,
    /** Whether [detail] is the stale age (drawn as a footnote in the warning tone). */
    val stale: Boolean,
    /** The ring's fill, or null when the car reports no charge. */
    val ring: Float?,
    /** What the ring says aloud; empty when there is no ring. */
    val ringDescription: String,
    /** The tone the value and ring take: stale wins over the charge level. */
    val color: Int,
)

/**
 * The glance for [car] at [now], all decided before anything is drawn: the value, the detail line, the ring and
 * the tone. Pure, so the combinations (stale while charging, no battery at all) are testable.
 */
internal fun glanceOf(car: VehicleSnapshot, metric: Boolean, now: Long = System.currentTimeMillis(), strings: WearStrings = WearStringsEn): Glance {
    val stale = car.staleLabel(now)
    val value = glanceValue(car, metric)
    val state = car.localizedCarStateLine(strings).split(" · ").filter { it.isNotBlank() }
    // The one number that matters next: minutes to the limit while charging, else the range (in the watch's unit).
    val chargeMins = car.chargeMinutes
    val next = when {
        car.charging == true && chargeMins != null -> strings.chargeLeftTpl.replace("%1\$s", com.bloo.bluelink.data.fmtMinutes(chargeMins))
        else -> car.rangeLabel(metric) ?: state.getOrNull(1)
    }
    return Glance(
        value = value,
        detail = stale ?: glanceDetail(value, state.firstOrNull(), next),
        stale = stale != null,
        ring = car.percent?.let { ringProgress(it, car.chargeLimitPct) },
        ringDescription = car.percent?.let { ringDescription(it, car.chargeLimitPct) }.orEmpty(),
        color = if (stale != null) STALE else BlooColors.levelColor(car.percent, car.charging == true, INK),
    )
}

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
internal fun ringDescription(percent: Int, limit: Int?, strings: WearStrings = WearStringsEn): String =
    strings.chargePercentTpl.replace("%1\$s", percent.toString()) + (limit?.takeIf { it in 1..100 }?.let { strings.percentLimitTpl.replace("%1\$s", it.toString()) } ?: "")

/**
 * The watch's Tile, drawn with the Material 3 tile layouts ([primaryLayout]): the car's charge as
 * the edge progress indicator, the value and state in the middle, and the first control the face
 * holds as the bottom edge button. A tile button can only be an Action, so it launches the app with
 * the action in its extras and the app runs it as a face tap does.
 */
class BlooTileService : TileService() {
    private val scope = ioScope()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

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
                    mainSlot = { carGlance(car) },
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
    private fun MaterialScope.carGlance(car: VehicleSnapshot): LayoutElement {
        val glance = glanceOf(car, WearPresets.metricDistance, strings = wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language))
        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            // 24sp fits a percentage; a word ("Unlocked") would be cut off, so it is smaller.
            .addContent(
                text(
                    LayoutString(ltrReading(glance.value)),
                    typography = if (glance.value.length > 4) Typography.TITLE_LARGE else Typography.NUMERAL_EXTRA_LARGE,
                    color = LayoutColor(glance.color),
                    maxLines = 1,
                ),
            )
            .apply {
                if (glance.detail.isNotBlank()) {
                    // A stale age is a footnote in the warning tone; the car's state is a line of its own.
                    if (glance.stale) {
                        addContent(text(LayoutString(ltrReading(glance.detail)), typography = Typography.LABEL_SMALL, color = LayoutColor(STALE), maxLines = 1))
                    } else {
                        addContent(text(LayoutString(ltrReading(glance.detail)), typography = Typography.BODY_MEDIUM, maxLines = 1))
                    }
                }
            }
            .build()
        return LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .apply {
                glance.ring?.let { fill ->
                    addContent(
                        circularProgressIndicator(
                            staticProgress = fill,
                            // From the top, as the face's ring fills.
                            startAngleDegrees = -90f,
                            strokeWidth = CircularProgressIndicatorDefaults.LARGE_STROKE_WIDTH,
                            colors = filledProgressIndicatorColors().copy(indicatorColor = LayoutColor(glance.color)),
                            modifier = LayoutModifier.contentDescription(glance.ringDescription),
                        ),
                    )
                }
                addContent(column)
            }
            .build()
    }

    /** The first control the face's quarters hold, as the tile's one bottom action. */
    private fun primaryAction(car: VehicleSnapshot): TileAction? {
        // The presets a quarter may start live in prefs the app fills; the tile can run without the app having opened.
        WearPresets.ensureLoaded(applicationContext)
        val slots = WearTileActions.forSlots(car, WearFacePrefs.load(applicationContext), wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language))
        return slots.withIndex().firstOrNull { it.value != null }?.let { TileAction(it.value!!, it.index) }
    }

    /** One control, and which quarter it came from (so two quarters holding the same control stay distinct). */
    private class TileAction(val action: WearTileAction, val slot: Int)

    private companion object {
        const val RESOURCES_VERSION = "4"
    }
}

/** The ink the level colour falls back to when the car has no battery reading. */
private const val INK = 0xFFE6E1E5.toInt()

/** What an old reading is drawn in (the app's error tone). */
private const val STALE = 0xFFFF6B6B.toInt()
