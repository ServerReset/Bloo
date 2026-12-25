package com.bloo.bluelink.wear

import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.material3.ButtonDefaults.filledButtonColors
import androidx.wear.protolayout.material3.ButtonDefaults.filledTonalButtonColors
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.compactButton
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.modifiers.LayoutModifier
import androidx.wear.protolayout.modifiers.contentDescription
import androidx.wear.protolayout.types.LayoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.bloo.bluelink.data.ClimatePreset
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.ioScope
import kotlinx.coroutines.cancel
import com.google.common.util.concurrent.ListenableFuture

/** One row on the climate tile: what it says, the control key the app runs when it is pressed, and whether it is lit. */
internal data class ClimateTileRow(val key: String, val title: String, val subtitle: String?, val active: Boolean)

/**
 * The climate tile's rows: a single "Stop climate" while it runs, else smart climate then the phone's presets as many
 * as fit. Keys are the face's control keys, so a press runs exactly what a face press would.
 */
internal object WearClimateTileRows {
    // Two, not three: each M3 compact button carries its 8dp accessibility margins, a 52dp pitch, so a third row
    // starts past the main slot (seen on the watch emulator, clipped away entirely).
    const val MAX_ROWS = 2

    fun rows(car: VehicleSnapshot, presets: List<ClimatePreset>, detail: (ClimateRequest) -> String, strings: WearStrings = WearStringsEn): List<ClimateTileRow> {
        // An old reading cannot say the climate still runs (a timed session ends by itself), so it offers the starts.
        if (car.climateOn == true && !car.isStale()) return listOf(ClimateTileRow("climate_off", strings.stopClimateWord, strings.runningWord, active = true))
        val rows = mutableListOf(
            ClimateTileRow(WearFaceControls.CLIMATE_SMART_KEY, strings.smartClimateWord, strings.matchesWeather, active = false),
        )
        presets.take(MAX_ROWS - 1).forEach {
            rows += ClimateTileRow(WearFaceControls.PRESET_PREFIX + it.id, it.name, detail(it.request).ifBlank { null }, active = false)
        }
        return rows
    }
}

/**
 * A second tile for starting the car's climate, drawn with the Material 3 tile layouts ([primaryLayout]) like the main
 * tile. A tile press can only launch the app, so each row launches it with its control key and the app runs it as the
 * face does.
 */
class BlooClimateTileService : TileService() {
    private val scope = ioScope()

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        answerTile(scope, "BlooClimateTile", fallback = { tileOf(layoutFor(null, requestParams.deviceConfiguration)) }) {
            tileOf(layoutFor(loadTileCar(this), requestParams.deviceConfiguration))
        }

    private fun tileOf(layout: LayoutElement): TileBuilders.Tile = tileWithLayout(RESOURCES_VERSION, FRESHNESS_MS, layout)

    // The rows are text on buttons; the tile uses no images, so its resources are empty.
    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<ResourceBuilders.Resources> =
        CallbackToFutureAdapter.getFuture { completer ->
            completer.set(ResourceBuilders.Resources.Builder().setVersion(RESOURCES_VERSION).build())
            "BlooClimateTileResources"
        }

    /** The tile's layout: the M3 primary layout, with the climate rows as its buttons. */
    private fun layoutFor(car: VehicleSnapshot?, device: DeviceParameters): LayoutElement =
        materialScope(context = this, deviceConfiguration = device) {
            val open = clickable("open", tileLaunch(null))
            if (car == null) {
                primaryLayout(
                    titleSlot = { text(LayoutString("Bloo"), typography = Typography.TITLE_SMALL) },
                    mainSlot = {
                        centered(
                            text(
                                LayoutString(wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language).addCarOnPhoneShort),
                                typography = Typography.BODY_MEDIUM,
                                maxLines = 2,
                            ),
                        )
                    },
                    onClick = open,
                )
            } else {
                WearPresets.ensureLoaded(applicationContext)
                val rows = WearClimateTileRows.rows(car, WearPresets.presets.value[car.vin].orEmpty(), WearPresets::detail, wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language))
                primaryLayout(
                    titleSlot = { text(LayoutString(wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language).groupClimate), typography = Typography.TITLE_SMALL) },
                    mainSlot = { climateRows(rows, car) },
                    onClick = open,
                )
            }
        }

    /** Each row as a Material 3 compact button, the running climate lit. */
    private fun MaterialScope.climateRows(rows: List<ClimateTileRow>, car: VehicleSnapshot): LayoutElement {
        val column = LayoutElementBuilders.Column.Builder()
            .setWidth(expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        rows.forEachIndexed { index, row ->
            if (index > 0) column.addContent(tileSpace(height = 4f))
            // One line: a compact button is 32dp tall, so the subtitle joins the title rather than sitting under it.
            val label = listOfNotNull(row.title, row.subtitle).joinToString(" · ")
            column.addContent(
                compactButton(
                    onClick = clickable("climate_$index", tileLaunch(row.key)),
                    width = expand(),
                    colors = if (row.active) filledButtonColors() else filledTonalButtonColors(),
                    modifier = LayoutModifier.contentDescription(listOfNotNull(row.title, row.subtitle, car.name).joinToString(". ")),
                    labelContent = { text(LayoutString(label), typography = Typography.LABEL_LARGE, maxLines = 1) },
                ),
            )
        }
        return column.build()
    }

    private companion object {
        const val RESOURCES_VERSION = "2"
        const val FRESHNESS_MS = 120_000L
    }
}
